package com.example

import android.app.Notification
import android.content.Context
import android.os.Bundle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SubahDatabase
import com.example.data.local.entity.SenderEntity
import com.example.data.repository.SubahRepository
import com.example.export.LogExporter
import com.example.model.SupportedApp
import com.example.service.NotificationParser
import com.example.service.SenderMatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SubahCatcherRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: SubahDatabase
    private lateinit var repository: SubahRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, SubahDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = SubahRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `only official supported package names are recognized`() {
        assertEquals(SupportedApp.WHATSAPP, SupportedApp.fromPackageName("com.whatsapp"))
        assertEquals(SupportedApp.MESSENGER, SupportedApp.fromPackageName("com.facebook.orca"))
        assertEquals(SupportedApp.INSTAGRAM, SupportedApp.fromPackageName("com.instagram.android"))
        assertNull(SupportedApp.fromPackageName("com.google.android.gm"))
        assertNull(SupportedApp.fromPackageName("org.telegram.messenger"))
    }

    @Test
    fun `sender matcher supports exact, flexible, case-insensitive, and @ prefix without partial leakage`() {
        val flexibleRule = SenderEntity(
            packageName = SupportedApp.WHATSAPP.packageName,
            senderName = "Subah",
            normalizedName = "subah",
            isEnabled = true,
            exactMatch = false
        )
        assertTrue(SenderMatcher.matches("Subah Saraf", flexibleRule))
        assertTrue(SenderMatcher.matches("subah", flexibleRule))
        assertTrue(SenderMatcher.matches("@subah_saraf", flexibleRule))
        // Must not match inside another word
        assertFalse(SenderMatcher.matches("Subahbar", flexibleRule))

        val partialRule = SenderEntity(
            packageName = SupportedApp.WHATSAPP.packageName,
            senderName = "ra",
            normalizedName = "ra",
            isEnabled = true,
            exactMatch = false
        )
        assertFalse(SenderMatcher.matches("Rahim Traders", partialRule))

        val exactIgRule = SenderEntity(
            packageName = SupportedApp.INSTAGRAM.packageName,
            senderName = "@subah_saraf",
            normalizedName = "subah_saraf",
            isEnabled = true,
            exactMatch = true
        )
        assertTrue(SenderMatcher.matches("subah_saraf", exactIgRule))
        assertTrue(SenderMatcher.matches("@Subah_Saraf", exactIgRule))
        assertFalse(SenderMatcher.matches("subah_saraf_official", exactIgRule))
    }

    @Test
    fun `whatsapp, messenger, and instagram notifications save under isolated hierarchy and prevent duplicates`() = runTest {
        repository.addSender(SupportedApp.WHATSAPP, "Subah Saraf", exactMatch = false)
        repository.addSender(SupportedApp.MESSENGER, "Subah Saraf", exactMatch = false)
        repository.addSender(SupportedApp.INSTAGRAM, "@business_account", exactMatch = true)

        val ts1 = 1765540000000L
        val ts2 = 1765540060000L
        val ts3 = 1765540120000L

        // 1. WhatsApp MessagingStyle group notification
        val waMsgBundle = Bundle().apply {
            putCharSequence("sender", "Subah Saraf")
            putCharSequence("text", "Gold rate updated to 2450")
            putLong("time", ts1)
        }
        val waNotification = Notification.Builder(context, "test")
            .setContentTitle("Business Group: Subah Saraf")
            .setContentText("Gold rate updated to 2450")
            .setExtras(Bundle().apply {
                putCharSequence(Notification.EXTRA_CONVERSATION_TITLE, "Business Group")
                putBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, true)
                putParcelableArray(Notification.EXTRA_MESSAGES, arrayOf(waMsgBundle))
            })
            .build()

        val waParsed = NotificationParser.parseNotification(
            supportedApp = SupportedApp.WHATSAPP,
            notification = waNotification,
            postTime = ts1,
            notificationKey = "wa_key_1"
        )
        assertEquals(1, waParsed.size)
        val waResult = repository.ingestNotificationItems(waParsed, emitLiveEvents = false)
        assertEquals(1, waResult.capturedCount)

        // Re-post exact same WhatsApp notification -> must be deduplicated
        val waDupResult = repository.ingestNotificationItems(waParsed, emitLiveEvents = false)
        assertEquals(0, waDupResult.capturedCount)
        assertEquals(1, waDupResult.duplicateCount)

        // 2. Facebook Messenger notification with SAME group name ("Business Group")
        val msgNotification = Notification.Builder(context, "test")
            .setContentTitle("Business Group: Subah Saraf")
            .setContentText("Messenger invoice approved")
            .setWhen(ts2)
            .build()

        val msgParsed = NotificationParser.parseNotification(
            supportedApp = SupportedApp.MESSENGER,
            notification = msgNotification,
            postTime = ts2,
            notificationKey = "msg_key_1"
        )
        val msgResult = repository.ingestNotificationItems(msgParsed, emitLiveEvents = false)
        assertEquals(1, msgResult.capturedCount)

        // 3. Instagram notification without @ prefix matching configured @business_account
        val igNotification = Notification.Builder(context, "test")
            .setContentTitle("business_account")
            .setContentText("DM quote confirmed")
            .setWhen(ts3)
            .build()

        val igParsed = NotificationParser.parseNotification(
            supportedApp = SupportedApp.INSTAGRAM,
            notification = igNotification,
            postTime = ts3,
            notificationKey = "ig_key_1"
        )
        val igResult = repository.ingestNotificationItems(igParsed, emitLiveEvents = false)
        assertEquals(1, igResult.capturedCount)

        // 4. Unconfigured sender on WhatsApp must be ignored
        val unmatchedWa = Notification.Builder(context, "test")
            .setContentTitle("Random Stranger")
            .setContentText("Spam message")
            .setWhen(ts3 + 1000)
            .build()
        val unmatchedParsed = NotificationParser.parseNotification(
            supportedApp = SupportedApp.WHATSAPP,
            notification = unmatchedWa,
            postTime = ts3 + 1000
        )
        val unmatchedResult = repository.ingestNotificationItems(unmatchedParsed, emitLiveEvents = false)
        assertEquals(0, unmatchedResult.capturedCount)
        assertEquals(1, unmatchedResult.unmatchedCount)

        // Verify per-app isolation & conversation separation
        val waMessages = repository.observeMessagesForApp(SupportedApp.WHATSAPP).first()
        val messengerMessages = repository.observeMessagesForApp(SupportedApp.MESSENGER).first()
        val igMessages = repository.observeMessagesForApp(SupportedApp.INSTAGRAM).first()
        val allConversations = repository.observeAllConversations().first()

        assertEquals(1, waMessages.size)
        assertEquals("Business Group", waMessages.first().conversationName)
        assertEquals("Subah Saraf", waMessages.first().senderName)
        assertEquals(ts1, waMessages.first().originalTimestamp)

        assertEquals(1, messengerMessages.size)
        assertEquals("Business Group", messengerMessages.first().conversationName)
        assertEquals("Messenger invoice approved", messengerMessages.first().messageContent)

        assertEquals(1, igMessages.size)
        assertEquals("business_account", igMessages.first().senderName)

        // 3 distinct conversations (WhatsApp Business Group, Messenger Business Group, Instagram Direct)
        assertEquals(3, allConversations.size)
        assertFalse(waMessages.first().conversationId == messengerMessages.first().conversationId)

        // Verify CSV & TXT export content
        val allExport = repository.getExportMessages()
        val csv = LogExporter.formatAsCsv(allExport)
        val txt = LogExporter.formatAsTxt(allExport)
        assertTrue(csv.contains("WhatsApp"))
        assertTrue(csv.contains("Facebook Messenger"))
        assertTrue(csv.contains("Instagram"))
        assertTrue(csv.contains("Gold rate updated to 2450"))
        assertTrue(txt.contains("Business Group"))
        assertNotNull(allExport.firstOrNull())
    }
}
