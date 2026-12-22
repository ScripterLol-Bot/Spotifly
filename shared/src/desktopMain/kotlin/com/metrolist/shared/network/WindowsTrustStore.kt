package com.metrolist.shared.network

import com.metrolist.shared.utils.Logger
import com.metrolist.shared.utils.OsUtil
import java.net.Socket
import java.security.KeyStore
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509ExtendedTrustManager
import javax.net.ssl.X509TrustManager

object WindowsTrustStore {
    private const val TAG = "TrustStore"

    val trustManager: X509TrustManager? by lazy { if (OsUtil.isWindows) loadWithWindowsRoots() else null }

    fun installAsDefault() {
        val manager = trustManager ?: return
        SSLContext.setDefault(SSLContext.getInstance("TLS").apply { init(null, arrayOf(manager), null) })
    }

    private fun loadWithWindowsRoots(): X509TrustManager? {
        if (System.getProperty("javax.net.ssl.trustStore") != null || System.getProperty("javax.net.ssl.trustStoreType") != null) {
            Logger.i(TAG, "javax.net.ssl.trustStore is set, not adding the Windows root store")
            return null
        }
        return runCatching {
            val windowsRoots = KeyStore.getInstance("Windows-ROOT").apply { load(null, null) }
            val manager = CompositeTrustManager(listOf(defaultTrustManager(null), defaultTrustManager(windowsRoots)))
            Logger.i(TAG, "Trusting ${windowsRoots.size()} Windows root certificates in addition to the JDK roots")
            manager
        }.onFailure { Logger.w(TAG, "Windows root store unavailable, using the JDK roots only", it) }
            .getOrNull()
    }

    private fun defaultTrustManager(keyStore: KeyStore?): X509ExtendedTrustManager =
        TrustManagerFactory
            .getInstance(TrustManagerFactory.getDefaultAlgorithm())
            .apply { init(keyStore) }
            .trustManagers
            .filterIsInstance<X509ExtendedTrustManager>()
            .first()
}

private class CompositeTrustManager(
    private val delegates: List<X509ExtendedTrustManager>,
) : X509ExtendedTrustManager() {
    override fun checkServerTrusted(
        chain: Array<X509Certificate>,
        authType: String,
    ) = firstTrusting { it.checkServerTrusted(chain, authType) }

    override fun checkServerTrusted(
        chain: Array<X509Certificate>,
        authType: String,
        socket: Socket?,
    ) = firstTrusting { it.checkServerTrusted(chain, authType, socket) }

    override fun checkServerTrusted(
        chain: Array<X509Certificate>,
        authType: String,
        engine: SSLEngine?,
    ) = firstTrusting { it.checkServerTrusted(chain, authType, engine) }

    override fun checkClientTrusted(
        chain: Array<X509Certificate>,
        authType: String,
    ) = firstTrusting { it.checkClientTrusted(chain, authType) }

    override fun checkClientTrusted(
        chain: Array<X509Certificate>,
        authType: String,
        socket: Socket?,
    ) = firstTrusting { it.checkClientTrusted(chain, authType, socket) }

    override fun checkClientTrusted(
        chain: Array<X509Certificate>,
        authType: String,
        engine: SSLEngine?,
    ) = firstTrusting { it.checkClientTrusted(chain, authType, engine) }

    override fun getAcceptedIssuers(): Array<X509Certificate> = delegates.flatMap { it.acceptedIssuers.asList() }.distinct().toTypedArray()

    private inline fun firstTrusting(check: (X509ExtendedTrustManager) -> Unit) {
        var failure: CertificateException? = null
        for (delegate in delegates) {
            try {
                check(delegate)
                return
            } catch (error: CertificateException) {
                if (failure == null) failure = error else failure.addSuppressed(error)
            }
        }
        throw checkNotNull(failure)
    }
}
