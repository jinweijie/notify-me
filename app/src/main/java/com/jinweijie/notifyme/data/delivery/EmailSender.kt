package com.jinweijie.notifyme.data.delivery

import com.jinweijie.notifyme.domain.model.CapturedEvent
import com.jinweijie.notifyme.domain.model.EmailChannel
import com.jinweijie.notifyme.domain.model.SmtpSecurityMode
import com.jinweijie.notifyme.domain.template.RenderedMessage
import com.jinweijie.notifyme.domain.template.TemplateRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Properties
import javax.mail.AuthenticationFailedException
import javax.mail.Authenticator
import javax.mail.Message
import javax.mail.MessagingException
import javax.mail.PasswordAuthentication
import javax.mail.SendFailedException
import javax.mail.Session
import javax.mail.Transport
import javax.mail.internet.AddressException
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage

class EmailSender : DeliverySender<EmailChannel> {
    override suspend fun send(
        channel: EmailChannel,
        event: CapturedEvent,
        rendered: RenderedMessage,
    ): DeliveryResult = withContext(Dispatchers.IO) {
        val host = channel.smtpHost.trim()
        val port = channel.smtpPort
        val username = channel.username.trim()
        val password = channel.password
        val fromAddr = channel.fromAddress.trim().ifEmpty { username }
        val recipientsRaw = channel.recipients.trim()

        if (host.isEmpty() || port !in 1..65535 || recipientsRaw.isEmpty()) {
            return@withContext DeliveryResult(
                success = false,
                retryable = false,
                errorMessage = "SMTP host, valid port, and recipient(s) are required",
            )
        }
        if (fromAddr.isEmpty()) {
            return@withContext DeliveryResult(
                success = false,
                retryable = false,
                errorMessage = "Sender (From or Username) address is required",
            )
        }

        val props = Properties().apply {
            put("mail.smtp.host", host)
            put("mail.smtp.port", port.toString())
            put("mail.smtp.connectiontimeout", "15000")
            put("mail.smtp.timeout", "20000")
            put("mail.smtp.writetimeout", "20000")
            val useAuth = username.isNotEmpty() || password.isNotEmpty()
            put("mail.smtp.auth", useAuth.toString())

            when (channel.securityMode) {
                SmtpSecurityMode.SSL_TLS -> {
                    put("mail.smtp.ssl.enable", "true")
                    put("mail.smtp.ssl.checkserveridentity", "true")
                    put("mail.smtp.socketFactory.port", port.toString())
                    put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory")
                    put("mail.smtp.socketFactory.fallback", "false")
                }
                SmtpSecurityMode.STARTTLS -> {
                    put("mail.smtp.starttls.enable", "true")
                    put("mail.smtp.starttls.required", "true")
                    put("mail.smtp.ssl.checkserveridentity", "true")
                }
                SmtpSecurityMode.NONE -> {
                    put("mail.smtp.starttls.enable", "false")
                }
            }
        }

        val startNs = System.nanoTime()
        try {
            val authenticator = if (username.isNotEmpty() || password.isNotEmpty()) {
                object : Authenticator() {
                    override fun getPasswordAuthentication(): PasswordAuthentication =
                        PasswordAuthentication(username, password)
                }
            } else {
                null
            }

            val session = Session.getInstance(props, authenticator)
            val recipientAddresses = InternetAddress.parse(
                recipientsRaw.replace(';', ','),
                true,
            )
            val safeSubject = TemplateRenderer.sanitizeSingleLineHeader(rendered.subject)
                .ifBlank { "NotifyMe" }

            val mimeMessage = MimeMessage(session).apply {
                setFrom(InternetAddress(fromAddr))
                setRecipients(Message.RecipientType.TO, recipientAddresses)
                setSubject(safeSubject, "UTF-8")
                setText(rendered.content, "UTF-8")
            }

            Transport.send(mimeMessage)
            val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
            DeliveryResult(
                success = true,
                retryable = false,
                latencyMs = latencyMs,
                responseSnippet = "SMTP OK",
            )
        } catch (e: AuthenticationFailedException) {
            DeliveryResult(
                success = false,
                retryable = false,
                latencyMs = (System.nanoTime() - startNs) / 1_000_000L,
                errorMessage = "SMTP authentication failed: ${e.message ?: "check username/password"}",
            )
        } catch (e: AddressException) {
            DeliveryResult(
                success = false,
                retryable = false,
                latencyMs = (System.nanoTime() - startNs) / 1_000_000L,
                errorMessage = "Invalid email address: ${e.message}",
            )
        } catch (e: SendFailedException) {
            DeliveryResult(
                success = false,
                retryable = false,
                latencyMs = (System.nanoTime() - startNs) / 1_000_000L,
                errorMessage = "SMTP send rejected: ${e.message}",
            )
        } catch (e: MessagingException) {
            DeliveryResult(
                success = false,
                retryable = true,
                latencyMs = (System.nanoTime() - startNs) / 1_000_000L,
                errorMessage = "SMTP error: ${e.message ?: e.javaClass.simpleName}",
            )
        } catch (e: Exception) {
            DeliveryResult(
                success = false,
                retryable = true,
                latencyMs = (System.nanoTime() - startNs) / 1_000_000L,
                errorMessage = "Email error: ${e.message ?: e.javaClass.simpleName}",
            )
        }
    }
}
