package com.example

import com.example.data.local.entity.CapturedMessageEntity
import com.example.data.local.entity.SenderEntity
import com.example.export.LogExporter
import com.example.model.ExportFormat
import com.example.model.SupportedApp
import com.example.service.SenderMatcher
import com.example.util.DateTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubahCatcherUnitTest {

    @Test
    fun `supported apps match only official package identifiers`() {
        assertEquals(SupportedApp.WHATSAPP, SupportedApp.fromPackageName("com.whatsapp"))
        assertEquals(SupportedApp.MESSENGER, SupportedApp.fromPackageName("com.facebook.orca"))
        assertEquals(SupportedApp.INSTAGRAM, SupportedApp.fromPackageName("com.instagram.android"))
        assertNull(SupportedApp.fromPackageName("com.whatsapp.w4b"))
        assertNull(SupportedApp.fromPackageName("com.android.mms"))
        assertNull(SupportedApp.fromPackageName(null))
    }

    @Test
    fun `sender matcher handles case insensitivity, @ prefix, exact, and flexible boundary matching`() {
        val waFlex = SenderEntity(
            packageName = SupportedApp.WHATSAPP.packageName,
            senderName = "Subah",
            normalizedName = "subah",
            isEnabled = true,
            exactMatch = false
        )
        assertTrue(SenderMatcher.matches("Subah Saraf", waFlex))
        assertTrue(SenderMatcher.matches("SUBAH", waFlex))
        assertTrue(SenderMatcher.matches("@subah_saraf", waFlex))
        assertFalse(SenderMatcher.matches("Subahbar", waFlex))

        val partialRule = SenderEntity(
            packageName = SupportedApp.WHATSAPP.packageName,
            senderName = "ra",
            normalizedName = "ra",
            isEnabled = true,
            exactMatch = false
        )
        assertFalse(SenderMatcher.matches("Rahim Traders", partialRule))

        val disabledRule = waFlex.copy(isEnabled = false)
        assertFalse(SenderMatcher.matches("Subah Saraf", disabledRule))

        val igExact = SenderEntity(
            packageName = SupportedApp.INSTAGRAM.packageName,
            senderName = "@business_account",
            normalizedName = "business_account",
            isEnabled = true,
            exactMatch = true
        )
        assertTrue(SenderMatcher.matches("business_account", igExact))
        assertTrue(SenderMatcher.matches("@Business_Account", igExact))
        assertFalse(SenderMatcher.matches("business_account_2", igExact))
    }

    @Test
    fun `csv and txt exporters include application, group, sender, message, date, and time`() {
        val ts = 1765540000000L
        val messages = listOf(
            CapturedMessageEntity(
                id = 1L,
                packageName = SupportedApp.WHATSAPP.packageName,
                applicationName = SupportedApp.WHATSAPP.displayName,
                senderId = 10L,
                senderName = "Subah Saraf",
                matchedRuleName = "Subah Saraf",
                conversationId = 100L,
                conversationName = "Gold Trading Group",
                messageContent = "Price \"quoted\", updated today",
                originalTimestamp = ts,
                captureTimestamp = ts + 500,
                notificationIdentifier = "k1",
                dedupeHash = "hash1"
            ),
            CapturedMessageEntity(
                id = 2L,
                packageName = SupportedApp.INSTAGRAM.packageName,
                applicationName = SupportedApp.INSTAGRAM.displayName,
                senderId = 20L,
                senderName = "@business_account",
                matchedRuleName = "@business_account",
                conversationId = 200L,
                conversationName = "Direct · @business_account",
                messageContent = "Order confirmed",
                originalTimestamp = ts + 60_000L,
                captureTimestamp = ts + 60_500L,
                notificationIdentifier = "k2",
                dedupeHash = "hash2"
            )
        )

        val csv = LogExporter.formatContent(messages, ExportFormat.CSV)
        assertTrue(csv.contains("Application,Group/Conversation,Sender,Message,Date,Time"))
        assertTrue(csv.contains("WhatsApp,Gold Trading Group,Subah Saraf,\"Price \"\"quoted\"\", updated today\""))
        assertTrue(csv.contains("Instagram,Direct · @business_account,@business_account,Order confirmed"))

        val txt = LogExporter.formatContent(messages, ExportFormat.TXT)
        assertTrue(txt.contains("WhatsApp"))
        assertTrue(txt.contains("Gold Trading Group"))
        assertTrue(txt.contains("Subah Saraf"))
        assertTrue(txt.contains("Order confirmed"))
        val expectedDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(ts))
        val expectedTime = java.text.SimpleDateFormat("hh:mm:ss a", java.util.Locale.getDefault()).format(java.util.Date(ts))
        assertTrue(txt.contains(expectedDate))
        assertTrue(txt.contains(expectedTime))
    }
}
