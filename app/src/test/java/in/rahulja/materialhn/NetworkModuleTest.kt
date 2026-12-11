package `in`.rahulja.materialhn

import `in`.rahulja.materialhn.data.HackerNewsClient
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows

@RunWith(RobolectricTestRunner::class)
class NetworkModuleTest {

    private val interceptor = NetworkModule.CacheOverrideNetworkInterceptor()

    private fun createChain(
        url: String,
        requestHeaders: Map<String, String> = emptyMap(),
        statusCode: Int = 200
    ): Interceptor.Chain {
        val requestBuilder = Request.Builder().url(url)
        requestHeaders.forEach { (k, v) -> requestBuilder.header(k, v) }
        val request = requestBuilder.build()

        return object : Interceptor.Chain {
            override fun request(): Request = request

            override fun proceed(request: Request): Response {
                return Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(statusCode)
                    .message(if (statusCode == 200) "OK" else "Error")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }

            override val followRedirects: Boolean get() = false
            override val followSslRedirects: Boolean get() = false
            override val dns: okhttp3.Dns get() = okhttp3.Dns.SYSTEM
            override val socketFactory: javax.net.SocketFactory get() = javax.net.SocketFactory.getDefault()
            override val retryOnConnectionFailure: Boolean get() = true
            override val authenticator: okhttp3.Authenticator get() = okhttp3.Authenticator.NONE
            override val cookieJar: okhttp3.CookieJar get() = okhttp3.CookieJar.NO_COOKIES
            override val cache: okhttp3.Cache? get() = null
            override val proxy: java.net.Proxy? get() = null
            override val proxySelector: java.net.ProxySelector get() = java.net.ProxySelector.getDefault()
            override val proxyAuthenticator: okhttp3.Authenticator get() = okhttp3.Authenticator.NONE
            override val sslSocketFactoryOrNull: javax.net.ssl.SSLSocketFactory? get() = null
            override val x509TrustManagerOrNull: javax.net.ssl.X509TrustManager? get() = null
            override val hostnameVerifier: javax.net.ssl.HostnameVerifier get() = javax.net.ssl.HttpsURLConnection.getDefaultHostnameVerifier()
            override val certificatePinner: okhttp3.CertificatePinner get() = okhttp3.CertificatePinner.DEFAULT
            override val connectionPool: okhttp3.ConnectionPool get() = okhttp3.ConnectionPool()
            override val eventListener: okhttp3.EventListener get() = okhttp3.EventListener.NONE
            override fun connection(): okhttp3.Connection? = null
            override fun call(): okhttp3.Call = throw UnsupportedOperationException()
            override fun connectTimeoutMillis(): Int = 10000
            override fun withConnectTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit): Interceptor.Chain = this
            override fun readTimeoutMillis(): Int = 10000
            override fun withReadTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit): Interceptor.Chain = this
            override fun writeTimeoutMillis(): Int = 10000
            override fun withWriteTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit): Interceptor.Chain = this
            override fun withDns(dns: okhttp3.Dns): Interceptor.Chain = this
            override fun withSocketFactory(socketFactory: javax.net.SocketFactory): Interceptor.Chain = this
            override fun withRetryOnConnectionFailure(retryOnConnectionFailure: Boolean): Interceptor.Chain = this
            override fun withAuthenticator(authenticator: okhttp3.Authenticator): Interceptor.Chain = this
            override fun withCookieJar(cookieJar: okhttp3.CookieJar): Interceptor.Chain = this
            override fun withCache(cache: okhttp3.Cache?): Interceptor.Chain = this
            override fun withProxy(proxy: java.net.Proxy?): Interceptor.Chain = this
            override fun withProxySelector(proxySelector: java.net.ProxySelector): Interceptor.Chain = this
            override fun withProxyAuthenticator(proxyAuthenticator: okhttp3.Authenticator): Interceptor.Chain = this
            override fun withSslSocketFactory(sslSocketFactory: javax.net.ssl.SSLSocketFactory?, x509TrustManager: javax.net.ssl.X509TrustManager?): Interceptor.Chain = this
            override fun withHostnameVerifier(hostnameVerifier: javax.net.ssl.HostnameVerifier): Interceptor.Chain = this
            override fun withCertificatePinner(certificatePinner: okhttp3.CertificatePinner): Interceptor.Chain = this
            override fun withConnectionPool(connectionPool: okhttp3.ConnectionPool): Interceptor.Chain = this

        }
    }

    @Test
    fun testFeedEndpoint_shortCacheHeader() {
        val chain = createChain("https://${HackerNewsClient.HOST}/v0/topstories.json")
        val response = interceptor.intercept(chain)
        assertEquals("max-age=60", response.header("Cache-Control"))
    }

    @Test
    fun testItemEndpoint_longCacheHeader() {
        val chain = createChain("https://${HackerNewsClient.HOST}/v0/item/12345.json")
        val response = interceptor.intercept(chain)
        assertEquals("max-age=1800", response.header("Cache-Control"))
    }

    @Test
    fun testUserEndpoint_mediumCacheHeader() {
        val chain = createChain("https://${HackerNewsClient.HOST}/v0/user/someone.json")
        val response = interceptor.intercept(chain)
        assertEquals("max-age=300", response.header("Cache-Control"))
    }

    @Test
    fun testExplicitNoCache_preserved() {
        val chain = createChain(
            "https://${HackerNewsClient.HOST}/v0/topstories.json",
            mapOf("Cache-Control" to "no-cache")
        )
        val response = interceptor.intercept(chain)
        assertNull(response.header("Cache-Control"))
    }

    @Test
    fun testExternalHost_notOverridden() {
        val chain = createChain("https://example.com/api")
        val response = interceptor.intercept(chain)
        assertNull(response.header("Cache-Control"))
    }

    @Test
    fun testHttpError_notOverridden() {
        val chain = createChain("https://${HackerNewsClient.HOST}/v0/item/12345.json", statusCode = 500)
        val response = interceptor.intercept(chain)
        assertNull(response.header("Cache-Control"))
    }

    // ---- ConnectionAwareInterceptor: forced-cache 504 retry ----

    private class TrackingBody : ResponseBody() {
        var closed = false
        override fun contentType() = "application/json".toMediaType()
        override fun contentLength(): Long = 2
        override fun source(): BufferedSource = Buffer().writeUtf8("{}")
        override fun close() {
            closed = true
        }
    }

    private fun connectionInterceptor(connected: Boolean): NetworkModule.ConnectionAwareInterceptor {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val shadow = Shadows.shadowOf(cm)
        shadow.setDefaultNetworkActive(connected)
        if (connected) {
            val activeNetwork = cm.activeNetwork
            if (activeNetwork != null) {
                val caps = NetworkCapabilities()
                Shadows.shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                shadow.setNetworkCapabilities(activeNetwork, caps)
            }
        }
        return NetworkModule.ConnectionAwareInterceptor(context)
    }

    private fun trackedResponse(request: Request, code: Int, body: TrackingBody): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code == 200) "OK" else "Error")
            .body(body)
            .build()

    private fun mockChain(request: Request, vararg responses: Response): Interceptor.Chain {
        val chain = mock(Interceptor.Chain::class.java)
        `when`(chain.request()).thenReturn(request)
        val iterator = responses.iterator()
        // any() returns null from Java; elvis dummy keeps Kotlin null-check happy, matcher still registers.
        `when`(chain.proceed(org.mockito.ArgumentMatchers.any(Request::class.java) ?: request))
            .thenAnswer { iterator.next() }
        return chain
    }

    private fun hnRequest(): Request =
        Request.Builder().url("https://${HackerNewsClient.HOST}/v0/topstories.json").build()

    @Test
    fun testForceCache504_retriesWithOriginalRequest() {
        val interceptor = connectionInterceptor(connected = false)
        val request = hnRequest()
        val firstBody = TrackingBody()
        val first = trackedResponse(request, 504, firstBody)
        val retry = trackedResponse(request, 200, TrackingBody())
        val chain = mockChain(request, first, retry)

        val result = interceptor.intercept(chain)

        assertSame(retry, result)
        assertEquals(200, result.code)
        assertTrue(firstBody.closed)
        val captor = ArgumentCaptor.forClass(Request::class.java)
        verify(chain, times(2)).proceed(captor.capture() ?: request)
        assertTrue(captor.allValues[0].cacheControl.onlyIfCached)
        assertSame(request, captor.allValues[1])
        assertFalse(captor.allValues[1].cacheControl.onlyIfCached)
    }

    @Test
    fun testForceCache200_noRetry() {
        val interceptor = connectionInterceptor(connected = false)
        val request = hnRequest()
        val body = TrackingBody()
        val cached = trackedResponse(request, 200, body)
        val chain = mockChain(request, cached)

        val result = interceptor.intercept(chain)

        assertSame(cached, result)
        assertFalse(body.closed)
        val captor = ArgumentCaptor.forClass(Request::class.java)
        verify(chain, times(1)).proceed(captor.capture() ?: request)
        assertTrue(captor.allValues[0].cacheControl.onlyIfCached)
    }

    @Test
    fun testConnected_noForceCache_singleProceedOriginal() {
        val interceptor = connectionInterceptor(connected = true)
        val request = hnRequest()
        val ok = trackedResponse(request, 200, TrackingBody())
        val chain = mockChain(request, ok)

        val result = interceptor.intercept(chain)

        assertSame(ok, result)
        val captor = ArgumentCaptor.forClass(Request::class.java)
        verify(chain, times(1)).proceed(captor.capture() ?: request)
        assertSame(request, captor.allValues[0])
        assertFalse(captor.allValues[0].cacheControl.onlyIfCached)
    }
}
