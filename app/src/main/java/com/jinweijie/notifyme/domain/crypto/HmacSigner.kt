package com.jinweijie.notifyme.domain.crypto

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object HmacSigner {
    /**
     * Feishu / Lark custom bot signature:
     * stringToSign = "$timestampSeconds\n$secret"
     * sign = Base64(HmacSHA256(key = stringToSign, data = ""))
     */
    fun signFeishu(timestampSeconds: Long, secret: String): String {
        val stringToSign = "$timestampSeconds\n$secret"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(stringToSign.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        val digest = mac.doFinal(ByteArray(0))
        return Base64.getEncoder().encodeToString(digest)
    }

    /**
     * DingTalk custom bot signature:
     * stringToSign = "$timestampMillis\n$secret"
     * sign = URLEncode(Base64(HmacSHA256(key = secret, data = stringToSign)))
     */
    fun signDingTalk(timestampMillis: Long, secret: String): String {
        val stringToSign = "$timestampMillis\n$secret"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        val digest = mac.doFinal(stringToSign.toByteArray(StandardCharsets.UTF_8))
        val base64 = Base64.getEncoder().encodeToString(digest)
        return URLEncoder.encode(base64, StandardCharsets.UTF_8.name())
    }
}
