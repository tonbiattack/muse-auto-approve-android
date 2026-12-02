package com.tonbiattack.museautoapprove.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostsTest {

    @Test
    fun clean_removes_invisible_characters_and_collapses_whitespace() {
        assertEquals("Hello world", Hosts.clean("\u200eHello\u2066   world \u200f"))
    }

    @Test
    fun normalize_accepts_urls_hosts_and_wildcards() {
        assertEquals("example.com", Hosts.normalize("HTTPS://Example.COM/path?q=1"))
        assertEquals("muse.ai", Hosts.normalize("*.muse.ai"))
        assertEquals("github.com", Hosts.normalize("  github.com.  "))
        // TLD を持たないローカル名は意図的に受け付けない。
        assertEquals("", Hosts.normalize("localhost"))
    }

    @Test
    fun normalize_rejects_values_without_a_public_host() {
        assertEquals("", Hosts.normalize("not a host"))
        assertEquals("", Hosts.normalize("example.c"))
        assertEquals("", Hosts.normalize(""))
        assertEquals("", Hosts.normalize(null))
        assertEquals("", Hosts.normalize("http://"))
    }

    @Test
    fun bare_strips_www_prefix() {
        assertEquals("example.com", Hosts.bare("WWW.Example.com"))
        assertEquals("example.com", Hosts.bare(" example.com "))
    }

    @Test
    fun matches_respects_subdomain_flag() {
        assertTrue(Hosts.matches("github.com", true, "api.github.com"))
        assertFalse(Hosts.matches("github.com", false, "api.github.com"))
        assertTrue(Hosts.matches("www.github.com", false, "github.com"))
        assertTrue(Hosts.matches("github.com", true, "github.com"))
        assertFalse(Hosts.matches("github.com", true, "github.com.evil.net"))
        assertFalse(Hosts.matches("", true, "github.com"))
        assertFalse(Hosts.matches("github.com", true, ""))
    }
}
