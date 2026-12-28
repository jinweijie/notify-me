package com.jinweijie.notifyme.data.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.jinweijie.notifyme.domain.model.AppSettings
import com.jinweijie.notifyme.domain.model.BarkChannel
import com.jinweijie.notifyme.domain.model.ChannelConfig
import com.jinweijie.notifyme.domain.model.DingTalkChannel
import com.jinweijie.notifyme.domain.model.DiscordChannel
import com.jinweijie.notifyme.domain.model.EmailChannel
import com.jinweijie.notifyme.domain.model.FeishuChannel
import com.jinweijie.notifyme.domain.model.GotifyChannel
import com.jinweijie.notifyme.domain.model.NtfyChannel
import com.jinweijie.notifyme.domain.model.PushoverChannel
import com.jinweijie.notifyme.domain.model.ServerChanChannel
import com.jinweijie.notifyme.domain.model.SlackChannel
import com.jinweijie.notifyme.domain.model.TelegramChannel
import com.jinweijie.notifyme.domain.model.WeComChannel
import com.jinweijie.notifyme.domain.model.WebhookChannel
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface SecretCipher {
    fun encrypt(plain: String): String
    fun decrypt(stored: String): String
}

object NoOpSecretCipher : SecretCipher {
    override fun encrypt(plain: String): String = plain
    override fun decrypt(stored: String): String = stored
}

class AndroidKeystoreSecretCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : SecretCipher {

    override fun encrypt(plain: String): String {
        if (plain.isEmpty() || plain.startsWith(PREFIX)) return plain
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plain.toByteArray(StandardCharsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val ctB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
            "$PREFIX$ivB64:$ctB64"
        }.getOrDefault(plain)
    }

    override fun decrypt(stored: String): String {
        if (stored.isEmpty() || !stored.startsWith(PREFIX)) return stored
        return runCatching {
            val body = stored.removePrefix(PREFIX)
            val parts = body.split(':', limit = 2)
            if (parts.size != 2) return ""
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), StandardCharsets.UTF_8)
        }.getOrDefault("")
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "notifyme_secrets_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val PREFIX = "enc:v1:"
    }
}

object ChannelSecretTransformer {
    fun transformSettings(
        settings: AppSettings,
        transform: (String) -> String,
    ): AppSettings = settings.copy(
        channels = settings.channels.map { transformChannel(it, transform) },
    )

    fun transformChannel(
        channel: ChannelConfig,
        transform: (String) -> String,
    ): ChannelConfig = when (channel) {
        is BarkChannel -> channel.copy(deviceKey = transform(channel.deviceKey))
        is EmailChannel -> channel.copy(password = transform(channel.password))
        is TelegramChannel -> channel.copy(botToken = transform(channel.botToken))
        is NtfyChannel -> channel.copy(
            token = transform(channel.token),
            password = transform(channel.password),
        )
        is GotifyChannel -> channel.copy(appToken = transform(channel.appToken))
        is PushoverChannel -> channel.copy(
            apiToken = transform(channel.apiToken),
            userKey = transform(channel.userKey),
        )
        is ServerChanChannel -> channel.copy(sendKey = transform(channel.sendKey))
        is DiscordChannel -> channel.copy(webhookUrl = transform(channel.webhookUrl))
        is SlackChannel -> channel.copy(webhookUrl = transform(channel.webhookUrl))
        is WeComChannel -> channel.copy(webhookUrlOrKey = transform(channel.webhookUrlOrKey))
        is FeishuChannel -> channel.copy(
            webhookUrl = transform(channel.webhookUrl),
            signingSecret = transform(channel.signingSecret),
        )
        is DingTalkChannel -> channel.copy(
            webhookUrl = transform(channel.webhookUrl),
            signingSecret = transform(channel.signingSecret),
        )
        is WebhookChannel -> channel.copy(
            headers = channel.headers.map { header ->
                if (header.isSecret) header.copy(value = transform(header.value)) else header
            },
        )
    }

    fun countPopulatedSecrets(settings: AppSettings): Int {
        var count = 0
        transformSettings(settings) { value ->
            if (value.isNotEmpty()) count++
            value
        }
        return count
    }
}
