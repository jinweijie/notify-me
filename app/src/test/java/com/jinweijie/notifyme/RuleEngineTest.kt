package com.jinweijie.notifyme

import com.jinweijie.notifyme.domain.filter.RuleEngine
import com.jinweijie.notifyme.domain.model.AppSettings
import com.jinweijie.notifyme.domain.model.BarkChannel
import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.ChannelFilter
import com.jinweijie.notifyme.domain.model.EventType
import com.jinweijie.notifyme.domain.model.FilterAction
import com.jinweijie.notifyme.domain.model.FilterRule
import com.jinweijie.notifyme.domain.model.MatchMode
import com.jinweijie.notifyme.domain.model.TelegramChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEngineTest {

    private val ch1 = BarkChannel(id = "ch1", name = "Bark SIM1", filter = ChannelFilter(simSlotFilter = 1))
    private val ch2 = TelegramChannel(
        id = "ch2",
        name = "TG Calls",
        filter = ChannelFilter(eventTypes = setOf(EventType.INCOMING_CALL, EventType.MISSED_CALL)),
    )

    @Test
    fun masterOffBlocksEverything() {
        val settings = AppSettings(masterEnabled = false, channels = listOf(ch1))
        val event = CapturedEvent(type = EventType.SMS, sender = "10086", message = "Hello", simSlot = 1)
        val result = RuleEngine.evaluate(event, settings)
        assertTrue(result.matchedChannels.isEmpty())
        assertNotNull(result.blockedReason)
    }

    @Test
    fun channelSimAndEventFiltersRouteCorrectly() {
        val settings = AppSettings(channels = listOf(ch1, ch2))

        val smsSim1 = CapturedEvent(type = EventType.SMS, sender = "10086", message = "Hi", simSlot = 1)
        assertEquals(listOf("ch1"), RuleEngine.evaluate(smsSim1, settings).matchedChannels.map { it.id })

        val smsSim2 = CapturedEvent(type = EventType.SMS, sender = "10086", message = "Hi", simSlot = 2)
        assertTrue(RuleEngine.evaluate(smsSim2, settings).matchedChannels.isEmpty())

        val missedSim2 = CapturedEvent(type = EventType.MISSED_CALL, sender = "555", message = "555", simSlot = 2)
        assertEquals(listOf("ch2"), RuleEngine.evaluate(missedSim2, settings).matchedChannels.map { it.id })
    }

    @Test
    fun globalBlockRuleSuppressesSpam() {
        val blockAds = FilterRule(
            name = "Block Ads",
            action = FilterAction.BLOCK,
            contentPattern = "退订|unsubscribe",
            matchMode = MatchMode.REGEX,
        )
        val settings = AppSettings(channels = listOf(ch1), filterRules = listOf(blockAds))

        val spam = CapturedEvent(type = EventType.SMS, sender = "10690", message = "Big sale! Reply 退订 to opt out", simSlot = 1)
        val resSpam = RuleEngine.evaluate(spam, settings)
        assertTrue(resSpam.matchedChannels.isEmpty())
        assertTrue(resSpam.blockedReason!!.contains("Block Ads"))

        val otp = CapturedEvent(type = EventType.SMS, sender = "Bank", message = "Code: 123456", simSlot = 1)
        val resOtp = RuleEngine.evaluate(otp, settings)
        assertEquals(1, resOtp.matchedChannels.size)
        assertNull(resOtp.blockedReason)
    }

    @Test
    fun globalAllowRuleActsAsAllowlist() {
        val allowOtp = FilterRule(
            name = "Only OTP",
            action = FilterAction.ALLOW,
            contentPattern = "\\b\\d{6}\\b",
            matchMode = MatchMode.REGEX,
        )
        val settings = AppSettings(channels = listOf(ch1), filterRules = listOf(allowOtp))

        val otp = CapturedEvent(type = EventType.SMS, sender = "Bank", message = "Your code is 654321", simSlot = 1)
        assertEquals(1, RuleEngine.evaluate(otp, settings).matchedChannels.size)

        val casual = CapturedEvent(type = EventType.SMS, sender = "Friend", message = "Want coffee?", simSlot = 1)
        assertTrue(RuleEngine.evaluate(casual, settings).matchedChannels.isEmpty())
    }

    @Test
    fun invalidRegexNeverCrashes() {
        val broken = FilterRule(
            name = "Bad Regex",
            action = FilterAction.BLOCK,
            contentPattern = "[unclosed(",
            matchMode = MatchMode.REGEX,
        )
        assertNotNull(RuleEngine.validateRegex("[unclosed("))
        assertNull(RuleEngine.validateRegex("\\d{4,6}"))

        val settings = AppSettings(channels = listOf(ch1), filterRules = listOf(broken))
        val event = CapturedEvent(type = EventType.SMS, sender = "123", message = "Hello", simSlot = 1)
        assertEquals(1, RuleEngine.evaluate(event, settings).matchedChannels.size)
    }
}
