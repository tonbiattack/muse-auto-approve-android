package com.tonbiattack.museautoapprove.web

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MuseUrlPolicyTest {

    @Test
    fun isTrusted_accepts_muse_over_https() {
        assertTrue(MuseUrlPolicy.isTrusted("https://muse.ai/"))
        assertTrue(MuseUrlPolicy.isTrusted("https://muse.ai/app/chat?x=1"))
        assertTrue(MuseUrlPolicy.isTrusted("https://app.muse.ai/"))
        assertTrue(MuseUrlPolicy.isTrusted("https://MUSE.AI/"))
    }

    @Test
    fun isTrusted_rejects_other_schemes_hosts_ports_and_userinfo() {
        assertFalse(MuseUrlPolicy.isTrusted(null))
        assertFalse(MuseUrlPolicy.isTrusted(""))
        assertFalse(MuseUrlPolicy.isTrusted("http://muse.ai/"))
        assertFalse(MuseUrlPolicy.isTrusted("javascript:alert(1)"))
        assertFalse(MuseUrlPolicy.isTrusted("intent://scan/#Intent;scheme=zxing;end"))
        assertFalse(MuseUrlPolicy.isTrusted("https://evil.com/"))
        assertFalse(MuseUrlPolicy.isTrusted("https://muse.ai.evil.com/"))
        assertFalse(MuseUrlPolicy.isTrusted("https://evil-muse.ai/"))
        assertFalse(MuseUrlPolicy.isTrusted("https://muse.ai:8443/"))
        assertFalse(MuseUrlPolicy.isTrusted("https://user@muse.ai/"))
    }

    @Test
    fun isLoginHost_accepts_meta_apple_and_google_auth_domains() {
        assertTrue(MuseUrlPolicy.isLoginHost("https://www.facebook.com/dialog/oauth?client_id=1"))
        assertTrue(MuseUrlPolicy.isLoginHost("https://m.facebook.com/login"))
        assertTrue(MuseUrlPolicy.isLoginHost("https://accountscenter.meta.com/"))
        assertTrue(MuseUrlPolicy.isLoginHost("https://appleid.apple.com/auth/authorize"))
        assertTrue(MuseUrlPolicy.isLoginHost("https://accounts.google.com/o/oauth2/v2/auth"))
    }

    @Test
    fun isLoginHost_rejects_lookalikes_and_insecure_urls() {
        assertFalse(MuseUrlPolicy.isLoginHost(null))
        assertFalse(MuseUrlPolicy.isLoginHost(""))
        assertFalse(MuseUrlPolicy.isLoginHost("http://www.facebook.com/"))
        assertFalse(MuseUrlPolicy.isLoginHost("https://facebook.com.evil.com/"))
        assertFalse(MuseUrlPolicy.isLoginHost("https://evilfacebook.com/"))
        assertFalse(MuseUrlPolicy.isLoginHost("https://www.facebook.com:8443/"))
        assertFalse(MuseUrlPolicy.isLoginHost("https://user@facebook.com/"))
        assertFalse(MuseUrlPolicy.isLoginHost("javascript:alert(1)"))
    }

    @Test
    fun login_hosts_are_never_trusted() {
        // ログイン中継のページで承認スクリプトやブリッジが動かないことの前提。
        assertFalse(MuseUrlPolicy.isTrusted("https://www.facebook.com/dialog/oauth"))
        assertFalse(MuseUrlPolicy.isTrusted("https://accountscenter.meta.com/"))
        assertFalse(MuseUrlPolicy.isTrusted("https://appleid.apple.com/"))
        assertFalse(MuseUrlPolicy.isTrusted("https://accounts.google.com/"))
    }

    @Test
    fun isExternalHttp_detects_only_http_schemes() {
        assertTrue(MuseUrlPolicy.isExternalHttp("https://example.com/"))
        assertTrue(MuseUrlPolicy.isExternalHttp("http://example.com/"))
        assertFalse(MuseUrlPolicy.isExternalHttp("mailto:a@example.com"))
        assertFalse(MuseUrlPolicy.isExternalHttp("javascript:alert(1)"))
        assertFalse(MuseUrlPolicy.isExternalHttp(null))
    }
}
