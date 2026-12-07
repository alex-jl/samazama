package dev.alexjl.samazama.api

import android.webkit.CookieManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.IOException
import java.util.concurrent.TimeUnit

const val BOOKMETER_BASE_URL = "https://bookmeter.com"
const val BOOKMETER_LOGIN_URL = "$BOOKMETER_BASE_URL/login"

/**
 * Non-phone user agent so that we get the full information, rather than stripped-down for mobile.
 */
private const val USER_AGENT = "Samazama/1.0"

/** Only shown to logged-in users; everyone else is redirected to the login page. */
const val BOOKMETER_HOME_URL = "$BOOKMETER_BASE_URL/home"
private const val LOGOUT_URL = "$BOOKMETER_BASE_URL/logout"
private const val ERROR_BODY_LIMIT = 500

class NotLoggedInException(url: String) : IOException("GET $url needs a logged-in session")

class BookmeterHttpException(val code: Int, message: String) : IOException(message)

private val REJECTED_TOKEN_CODES = setOf(401, 403, 422)

@Volatile
private var cachedCsrfToken: String? = null

internal fun rememberCsrfToken(html: String) {
    parseCsrfToken(html)?.let { cachedCsrfToken = it }
}

/**
 * Runs [block] with the token from a page already loaded this session, so that it doesn't need
 * a page load of its own. If the server rejects that token, [block] runs again with a fresh one,
 * so it must be safe to repeat.
 */
internal suspend fun withCsrfToken(block: suspend (String) -> Unit) {
    val cached = cachedCsrfToken
    if (cached != null) {
        try {
            return block(cached)
        } catch (e: BookmeterHttpException) {
            if (e.code !in REJECTED_TOKEN_CODES) throw e
        }
    }
    val home = fetchBookmeterPage(BOOKMETER_HOME_URL, requiresLogin = true)
    val token = parseCsrfToken(home)
        ?: throw IOException("GET $BOOKMETER_HOME_URL returned a page without a CSRF token")
    cachedCsrfToken = token
    block(token)
}

/** The login page's web view stores the session cookie, so requests borrow it from there. */
private object WebViewCookieJar : CookieJar {
    override fun loadForRequest(url: HttpUrl): List<Cookie> =
        CookieManager.getInstance().getCookie(url.toString())
            ?.split(";")
            ?.mapNotNull { Cookie.parse(url, it.trim()) }
            .orEmpty()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        CookieManager.getInstance().apply {
            cookies.forEach { setCookie(url.toString(), it.toString()) }
            flush()
        }
    }
}

private val client = OkHttpClient.Builder()
    .cookieJar(WebViewCookieJar)
    .connectTimeout(10, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .addInterceptor { chain ->
        chain.proceed(
            chain.request().newBuilder()
                .header("User-Agent", USER_AGENT)
                .header("Accept-Language", "ja")
                .build()
        )
    }
    .build()

private val noRedirectClient = client.newBuilder().followRedirects(false).build()

suspend fun fetchBookmeterPage(
    url: String,
    requiresLogin: Boolean = false
): String = withContext(Dispatchers.IO) {
    // Pages that need a login answer anonymous requests with a redirect to the login page.
    val caller = if (requiresLogin) noRedirectClient else client
    caller.newCall(Request.Builder().url(url).build()).execute().use { response ->
        if (requiresLogin && response.isRedirect) {
            throw NotLoggedInException(url)
        }
        if (response.code != 200) {
            throw BookmeterHttpException(response.code, "GET $url failed with HTTP ${response.code}")
        }
        response.body?.string().orEmpty()
    }
}

suspend fun isLoggedInToBookmeter(): Boolean = withContext(Dispatchers.IO) {
    noRedirectClient.newCall(Request.Builder().url(BOOKMETER_HOME_URL).build()).execute()
        .use { it.code == 200 }
}

suspend fun logOutOfBookmeter() {
    val page = try {
        fetchBookmeterPage(BOOKMETER_HOME_URL, requiresLogin = true)
    } catch (_: NotLoggedInException) {
        clearSessionCookies()
        return
    }
    val token = parseCsrfToken(page)
        ?: throw IOException("GET $BOOKMETER_HOME_URL returned a page without a CSRF token")
    postBookmeterForm(
        url = LOGOUT_URL,
        fields = listOf("_method" to "delete"),
        csrfToken = token,
        referer = BOOKMETER_HOME_URL,
        acceptedCodes = 200..399
    )
    clearSessionCookies()
}

fun parseCsrfToken(html: String): String? =
    Jsoup.parse(html).selectFirst("meta[name=csrf-token]")?.attr("content")
        ?.takeIf { it.isNotEmpty() }

/**
 * Redirects aren't followed, so a caller that expects one includes 3xx in [acceptedCodes]. [ajax]
 * sends the request the way the web site's own scripts do, asking for JSON back.
 */
internal suspend fun postBookmeterForm(
    url: String,
    fields: List<Pair<String, String>>,
    csrfToken: String,
    referer: String,
    ajax: Boolean = false,
    acceptedCodes: IntRange = 200..299
): Unit = withContext(Dispatchers.IO) {
    val body = FormBody.Builder().apply {
        (fields + ("authenticity_token" to csrfToken)).forEach { (name, value) -> add(name, value) }
    }.build()
    val request = Request.Builder()
        .url(url)
        .post(body)
        .header("Origin", BOOKMETER_BASE_URL)
        .header("Referer", referer)
        .apply {
            if (ajax) {
                header("Accept", "application/json, text/javascript, */*; q=0.01")
                header("X-Requested-With", "XMLHttpRequest")
            }
        }
        .build()
    noRedirectClient.newCall(request).execute().use { response ->
        if (response.code !in acceptedCodes) {
            val text = response.body?.string()
                ?.let { if (it.trimStart().startsWith("<")) Jsoup.parse(it).text() else it }
                ?.take(ERROR_BODY_LIMIT)
            throw BookmeterHttpException(
                response.code,
                "POST $url failed with HTTP ${response.code}" + text?.let { ": $it" }.orEmpty()
            )
        }
    }
}

private fun clearSessionCookies() {
    cachedCsrfToken = null
    CookieManager.getInstance().apply {
        removeAllCookies(null)
        flush()
    }
}
