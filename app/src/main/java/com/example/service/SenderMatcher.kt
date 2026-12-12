package com.example.service

import com.example.data.local.entity.SenderEntity

object SenderMatcher {

    fun normalizeName(raw: String): String {
        return raw.trim()
            .replace(Regex("\\s+"), " ")
            .lowercase()
    }

    fun stripAtPrefix(raw: String): String {
        val normalized = normalizeName(raw)
        return if (normalized.startsWith("@")) normalized.drop(1).trim() else normalized
    }

    fun matches(candidateSender: String, configuredSender: SenderEntity): Boolean {
        if (!configuredSender.isEnabled) return false
        val candidateClean = stripAtPrefix(candidateSender)
        val ruleClean = stripAtPrefix(configuredSender.senderName)
        if (candidateClean.isBlank() || ruleClean.isBlank()) return false

        // Exact match (case-insensitive, @-prefix tolerant)
        if (candidateClean == ruleClean) {
            return true
        }
        if (configuredSender.exactMatch) {
            return false
        }

        // Flexible match: word/handle boundary match to prevent accidental partial matches
        // e.g. "ra" will NOT match "Rahim Traders", "Subah" WILL match "Subah Saraf" and "@subah_saraf"
        val escaped = Regex.escape(ruleClean)
        val boundaryRegex = Regex(
            pattern = "(?:^|[\\s@._\\-:,(/\\[\\]])$escaped(?:$|[\\s._\\-:,)/\\[\\]])",
            option = RegexOption.IGNORE_CASE
        )
        return boundaryRegex.containsMatchIn(candidateClean)
    }

    fun findBestMatch(
        candidateSender: String,
        configuredSenders: List<SenderEntity>
    ): SenderEntity? {
        // Prefer exact match first if multiple rules exist
        val enabled = configuredSenders.filter { it.isEnabled }
        val candidateClean = stripAtPrefix(candidateSender)
        val exactHit = enabled.firstOrNull { stripAtPrefix(it.senderName) == candidateClean }
        if (exactHit != null) return exactHit

        return enabled.firstOrNull { matches(candidateSender, it) }
    }
}
