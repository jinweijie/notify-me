package com.jinweijie.notifyme.data.settings

import com.jinweijie.notifyme.data.crypto.ChannelSecretTransformer
import com.jinweijie.notifyme.domain.model.AppSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ConfigBackupEnvelope(
    val format: String = FORMAT_ID,
    val schemaVersion: Int = AppSettings.CURRENT_SCHEMA_VERSION,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val secretsRedacted: Boolean = true,
    val settings: AppSettings,
) {
    companion object {
        const val FORMAT_ID = "notifyme-config-backup"
    }
}

data class ConfigImportResult(
    val settings: AppSettings,
    val secretsWereRedacted: Boolean,
    val channelCount: Int,
    val ruleCount: Int,
)

object ConfigBackupCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    fun exportJson(
        settings: AppSettings,
        includeSecrets: Boolean,
        exportedAtMs: Long = System.currentTimeMillis(),
    ): String {
        val payloadSettings = if (includeSecrets) {
            settings
        } else {
            ChannelSecretTransformer.transformSettings(settings) { "" }
        }
        val envelope = ConfigBackupEnvelope(
            schemaVersion = AppSettings.CURRENT_SCHEMA_VERSION,
            exportedAtMs = exportedAtMs,
            secretsRedacted = !includeSecrets,
            settings = payloadSettings,
        )
        return json.encodeToString(envelope)
    }

    fun importJson(rawJson: String): Result<ConfigImportResult> = runCatching {
        val envelope = json.decodeFromString<ConfigBackupEnvelope>(rawJson)
        require(envelope.format == ConfigBackupEnvelope.FORMAT_ID) {
            "Unrecognized backup format: ${envelope.format}"
        }
        require(envelope.schemaVersion in 1..AppSettings.CURRENT_SCHEMA_VERSION) {
            "Unsupported backup schema version: ${envelope.schemaVersion}"
        }
        ConfigImportResult(
            settings = envelope.settings.copy(schemaVersion = AppSettings.CURRENT_SCHEMA_VERSION),
            secretsWereRedacted = envelope.secretsRedacted,
            channelCount = envelope.settings.channels.size,
            ruleCount = envelope.settings.filterRules.size,
        )
    }
}
