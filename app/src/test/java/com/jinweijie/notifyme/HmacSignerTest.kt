package com.jinweijie.notifyme

import com.jinweijie.notifyme.domain.crypto.HmacSigner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class HmacSignerTest {

    @Test
    fun feishuSignatureMatchesSpec() {
        val ts = 1700000000L
        val secret = "my_feishu_secret"
        val actual = HmacSigner.signFeishu(ts, secret)

        // Independent computation per Feishu docs: HmacSHA256(key = "$ts\n$secret", data = "")
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec("$ts\n$secret".toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        val expected = Base64.getEncoder().encodeToString(mac.doFinal(ByteArray(0)))

        assertEquals(expected, actual)
        assertNotEquals(actual, HmacSigner.signFeishu(ts + 1, secret))
    }

    @Test
    fun dingTalkSignatureMatchesSpecAndIsUrlEncoded() {
        val ts = 1700000000123L
        val secret = "SECtestsecretkey123456"
        val actual = HmacSigner.signDingTalk(ts, secret)

        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        val rawB64 = Base64.getEncoder().encodeToString(
            mac.doFinal("$ts\n$secret".toByteArray(StandardCharsets.UTF_8))
        )

        assertEquals(rawB64, URLDecoder.decode(actual, StandardCharsets.UTF_8.name()))
        assertTrue(!actual.contains('+') && !actual.contains('/'))
    }
}
