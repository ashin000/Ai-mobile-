package dev.aura.assistant

import org.json.JSONObject
import java.net.URL
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

internal fun validPairing(code: String): Boolean {
    val parts = code.trim().split('|')
    if (parts.size != 3 || !parts[1].matches(Regex("[a-f0-9]{64}")) ||
        !parts[2].matches(Regex("[a-f0-9]{48}"))) return false
    val octets = parts[0].split('.')
    return octets.size == 4 && octets.all {
        it.matches(Regex("0|[1-9][0-9]{0,2}")) && it.toInt() <= 255
    }
}

// Trust only the exact session certificate copied from the PC. Keep HTTPS hostname checks.
private class SessionTrust(private val fingerprint: String) : X509TrustManager {
    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {
        throw CertificateException("No client certificates")
    }
    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
        val leaf = chain.firstOrNull() ?: throw CertificateException("Missing certificate")
        leaf.checkValidity()
        val digest = MessageDigest.getInstance("SHA-256").digest(leaf.encoded)
        if (digest.joinToString("") { "%02x".format(it) } != fingerprint)
            throw CertificateException("PC certificate changed")
    }
}

internal fun askPC(keys: DeviceKeys, text: String, language: ReplyLanguage): Answer {
    val code = keys.readPairing() ?: throw ProviderError("Pair your PC in API keys.")
    require(validPairing(code))
    val (host, fingerprint, token) = code.split('|')
    val tls = SSLContext.getInstance("TLS").apply {
        init(null, arrayOf<javax.net.ssl.TrustManager>(SessionTrust(fingerprint)), null)
    }
    val connection = URL("https://$host:8743/ask").openConnection() as HttpsURLConnection
    try {
        connection.apply {
            sslSocketFactory = tls.socketFactory
            connectTimeout = 7000
            readTimeout = 85000
            instanceFollowRedirects = false
            useCaches = false
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "application/json")
        }
        val payload = JSONObject().put("text", text).put("language", language.name)
        connection.outputStream.use { it.write(payload.toString().toByteArray()) }
        if (connection.responseCode != 200) throw ProviderError("PC request failed. Check pairing and the PC terminal.")
        val reply = JSONObject(connection.inputStream.bufferedReader().use { it.readText() }).getString("answer")
        return Answer(reply, reply)
    } catch (e: java.io.IOException) {
        throw ProviderError("Check Wi-Fi and the companion. Pair again after restarting the PC service.")
    } finally {
        connection.disconnect()
    }
}
