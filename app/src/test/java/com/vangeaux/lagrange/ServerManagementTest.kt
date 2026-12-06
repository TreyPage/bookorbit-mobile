package com.vangeaux.lagrange
import org.junit.Assert.*
import org.junit.Test

class ServerManagementTest {
    @Test fun acceptsConfiguredHttpAndHttps() {
        assertEquals("https://books.example.org/", managementServerUrl(" https://books.example.org/ "))
        assertEquals("http://192.168.1.10:8080/", managementServerUrl("http://192.168.1.10:8080"))
    }

    @Test fun rejectsCredentialsAndNonWebSchemes() {
        listOf("file:///tmp/index.html", "https://user:pass@example.org", "https://books.example.org/?token=abc",
            "https://books.example.org/#fragment", "javascript:alert(1)", "").forEach {
            assertNull(managementServerUrl(it))
        }
    }

    @Test fun navigationRequiresSameOrigin() {
        val server = "https://books.example.org"
        assertTrue(managementNavigationAllowed("$server/library", server))
        assertTrue(managementNavigationAllowed("https://books.example.org:443/login", server))
        assertFalse(managementNavigationAllowed("http://books.example.org/login", server))
        assertFalse(managementNavigationAllowed("https://books.example.org:8443/login", server))
        assertFalse(managementNavigationAllowed("https://books.example.org.evil.test", server))
        assertFalse(managementNavigationAllowed("https://user@books.example.org/login", server))
    }
}
