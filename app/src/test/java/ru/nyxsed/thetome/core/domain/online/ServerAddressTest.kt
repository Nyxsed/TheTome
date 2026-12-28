package ru.nyxsed.thetome.core.domain.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerAddressTest {

    @Test
    fun `address is trimmed and gets https without a scheme`() {
        assertEquals("https://tome.example.com", ServerAddress.normalize("  tome.example.com/ "))
        assertEquals("http://10.0.2.2:8080", ServerAddress.normalize("http://10.0.2.2:8080/"))
    }

    @Test
    fun `plain http is refused when only https is allowed`() {
        assertNull(ServerAddress.normalize("http://10.0.2.2:8080", allowHttp = false))
        assertEquals("https://tome.example.com", ServerAddress.normalize("tome.example.com", allowHttp = false))
    }

    @Test
    fun `things that are not a server address are refused`() {
        listOf(
            "", "   ", "https://", "ftp://example.com", "https://exa mple.com",
            "https://example.com?x=1", "https://user@example.com", "https://example.com:99999",
        ).forEach { assertNull(it, ServerAddress.normalize(it)) }
    }
}
