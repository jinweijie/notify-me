package com.jinweijie.notifyme.domain.filter

import com.jinweijie.notifyme.domain.model.AppSettings
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.ChannelConfig
import com.jinweijie.notifyme.domain.model.FilterAction
import com.jinweijie.notifyme.domain.model.FilterRule
import com.jinweijie.notifyme.domain.model.MatchMode
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

data class RuleEvaluationResult(
    val matchedChannels: List<ChannelConfig>,
    val blockedReason: String? = null,
    val trace: List<String> = emptyList(),
)

object RuleEngine {

    fun validateRegex(pattern: String): String? {
        if (pattern.isBlank()) return null
        return try {
            Pattern.compile(pattern)
            null
        } catch (e: PatternSyntaxException) {
            e.description ?: "Invalid regular expression"
        }
    }

    fun evaluate(event: CapturedEvent, settings: AppSettings): RuleEvaluationResult {
        val trace = mutableListOf<String>()
        if (!settings.masterEnabled) {
            return RuleEvaluationResult(
                matchedChannels = emptyList(),
                blockedReason = "Master forwarding is paused",
                trace = listOf("Master switch is OFF"),
            )
        }

        val enabledChannels = settings.channels.filter { it.enabled }
        if (enabledChannels.isEmpty()) {
            return RuleEvaluationResult(
                matchedChannels = emptyList(),
                blockedReason = "No enabled channels configured",
                trace = listOf("No enabled channels"),
            )
        }

        val enabledRules = settings.filterRules.filter { it.enabled }
        val globalRules = enabledRules.filter { it.targetChannelIds.isEmpty() }

        // Check global BLOCK rules first in order; ALLOW rules override subsequent BLOCK rules if matched earlier.
        for (rule in globalRules) {
            if (ruleMatches(rule, event)) {
                trace += "Global rule '${rule.name}' (${rule.action}) matched"
                when (rule.action) {
                    FilterAction.BLOCK -> {
                        return RuleEvaluationResult(
                            matchedChannels = emptyList(),
                            blockedReason = "Blocked by rule: ${rule.name}",
                            trace = trace,
                        )
                    }
                    FilterAction.ALLOW -> break
                }
            }
        }

        // If user created global ALLOW rules and NONE of them matched, block by default (allowlist mode).
        val globalAllowRules = globalRules.filter { it.action == FilterAction.ALLOW }
        if (globalAllowRules.isNotEmpty() && globalAllowRules.none { ruleMatches(it, event) }) {
            val reason = "Did not match any global ALLOW rule"
            trace += reason
            return RuleEvaluationResult(
                matchedChannels = emptyList(),
                blockedReason = reason,
                trace = trace,
            )
        }

        // Filter per channel (channel filter + channel-targeted rules)
        val matched = mutableListOf<ChannelConfig>()
        for (channel in enabledChannels) {
            if (event.type !in channel.filter.eventTypes) {
                trace += "${channel.name}: skipped (event type ${event.type} disabled)"
                continue
            }
            val simFilter = channel.filter.simSlotFilter
            if (simFilter != null && event.simSlot != null && event.simSlot != simFilter) {
                trace += "${channel.name}: skipped (SIM ${event.simSlot} != SIM $simFilter)"
                continue
            }

            val channelRules = enabledRules.filter { channel.id in it.targetChannelIds }
            var allowed = true
            for (rule in channelRules) {
                if (ruleMatches(rule, event)) {
                    trace += "${channel.name}: rule '${rule.name}' (${rule.action}) matched"
                    if (rule.action == FilterAction.BLOCK) {
                        allowed = false
                    }
                    break
                }
            }
            if (allowed) {
                val channelAllows = channelRules.filter { it.action == FilterAction.ALLOW }
                if (channelAllows.isNotEmpty() && channelAllows.none { ruleMatches(it, event) }) {
                    allowed = false
                    trace += "${channel.name}: skipped (no channel ALLOW rule matched)"
                }
            }
            if (allowed) {
                matched += channel
            }
        }

        val blockedReason = if (matched.isEmpty()) "Filtered out by channel rules" else null
        return RuleEvaluationResult(
            matchedChannels = matched,
            blockedReason = blockedReason,
            trace = trace,
        )
    }

    internal fun ruleMatches(rule: FilterRule, event: CapturedEvent): Boolean {
        if (event.type !in rule.eventTypes) return false
        if (rule.simSlotFilter != null && event.simSlot != null && event.simSlot != rule.simSlotFilter) {
            return false
        }
        val senderOk = if (rule.senderPattern.isBlank()) {
            true
        } else {
            textMatches(event.sender, rule.senderPattern, rule.matchMode, rule.ignoreCase) ||
                (!event.contactName.isNullOrBlank() &&
                    textMatches(event.contactName, rule.senderPattern, rule.matchMode, rule.ignoreCase))
        }
        if (!senderOk) return false

        val contentOk = if (rule.contentPattern.isBlank()) {
            true
        } else {
            textMatches(event.message, rule.contentPattern, rule.matchMode, rule.ignoreCase)
        }
        return contentOk
    }

    private fun textMatches(
        text: String,
        pattern: String,
        mode: MatchMode,
        ignoreCase: Boolean,
    ): Boolean = when (mode) {
        MatchMode.CONTAINS -> text.contains(pattern, ignoreCase = ignoreCase)
        MatchMode.EXACT -> text.equals(pattern, ignoreCase = ignoreCase)
        MatchMode.REGEX -> try {
            val flags = if (ignoreCase) Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE else 0
            Pattern.compile(pattern, flags).matcher(text).find()
        } catch (_: PatternSyntaxException) {
            false
        }
    }
}
