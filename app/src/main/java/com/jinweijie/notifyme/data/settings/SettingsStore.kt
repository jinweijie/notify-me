package com.jinweijie.notifyme.data.settings

import android.content.Context
import com.jinweijie.notifyme.data.crypto.AndroidKeystoreSecretCipher
import com.jinweijie.notifyme.data.crypto.ChannelSecretTransformer
import com.jinweijie.notifyme.data.crypto.SecretCipher
import com.jinweijie.notifyme.domain.model.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class SettingsStore(
    private val file: File,
    private val cipher: SecretCipher,
) {
    constructor(context: Context) : this(
        file = File(context.filesDir, "notifyme-settings.json"),
        cipher = AndroidKeystoreSecretCipher(),
    )

    private val lock = Any()
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    private val _settings = MutableStateFlow(loadInternal())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun current(): AppSettings = _settings.value

    fun update(transform: (AppSettings) -> AppSettings): AppSettings {
        synchronized(lock) {
            val next = transform(_settings.value)
            saveInternal(next)
            _settings.value = next
            return next
        }
    }

    fun replace(newSettings: AppSettings): AppSettings {
        synchronized(lock) {
            saveInternal(newSettings)
            _settings.value = newSettings
            return newSettings
        }
    }

    fun hasPersistedFile(): Boolean = file.exists()

    private fun loadInternal(): AppSettings {
        if (!file.exists()) return AppSettings()
        return runCatching {
            val stored = json.decodeFromString<AppSettings>(file.readText())
            ChannelSecretTransformer.transformSettings(stored) { cipher.decrypt(it) }
        }.getOrDefault(AppSettings())
    }

    private fun saveInternal(settings: AppSettings) {
        val encrypted = ChannelSecretTransformer.transformSettings(settings) { cipher.encrypt(it) }
        val encoded = json.encodeToString(encrypted)
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(encoded)
        if (!tmp.renameTo(file)) {
            file.writeText(encoded)
            tmp.delete()
        }
    }
}
