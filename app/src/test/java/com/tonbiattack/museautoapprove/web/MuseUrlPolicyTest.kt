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
    fun isExternalHttp_detects_only_http_schemes() {
        assertTrue(MuseUrlPolicy.isExternalHttp("https://example.com/"))
        assertTrue(MuseUrlPolicy.isExternalHttp("http://example.com/"))
        assertFalse(MuseUrlPolicy.isExternalHttp("mailto:a@example.com"))
        assertFalse(MuseUrlPolicy.isExternalHttp("javascript:alert(1)"))
        assertFalse(MuseUrlPolicy.isExternalHttp(null))
    }
}
