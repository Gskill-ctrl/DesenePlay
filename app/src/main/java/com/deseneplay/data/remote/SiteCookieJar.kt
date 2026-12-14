package com.deseneplay.data.remote

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * In-memory cookie store for the shared OkHttp client.
 *
 * deseneplay.com sets a session cookie on every response. Without a jar the app
 * sent every request as a brand-new visitor, so each page load asked the origin
 * to create (and later garbage-collect) a fresh server-side session. Keeping the
 * cookies for the lifetime of the process makes repeated fetches reuse one
 * session, exactly like a browser tab. Nothing is persisted to disk and no
 * account credentials are involved — the site is browsed anonymously.
 */
class SiteCookieJar : CookieJar {

    private val store = mutableMapOf<String, List<Cookie>>()

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val key = url.host
        val merged = store[key].orEmpty().associateBy { it.name }.toMutableMap()
        cookies.forEach { merged[it.name] = it }
        store[key] = merged.values.toList()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val cookies = store[url.host].orEmpty().filter { it.expiresAt > now }
        store[url.host] = cookies
        return cookies
    }
}
