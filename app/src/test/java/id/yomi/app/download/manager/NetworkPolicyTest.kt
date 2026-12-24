// app/src/test/java/id/yomi/app/download/manager/NetworkPolicyTest.kt
package id.yomi.app.download.manager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkPolicyTest {

    @Test fun `jenis jaringan dari kemampuan Android`() {
        assertEquals(NetworkKind.NONE, NetworkPolicy.kindOf(hasInternet = false, notMetered = true))
        assertEquals(NetworkKind.NONE, NetworkPolicy.kindOf(hasInternet = false, notMetered = false))
        assertEquals(NetworkKind.UNMETERED, NetworkPolicy.kindOf(hasInternet = true, notMetered = true))
        assertEquals(NetworkKind.METERED, NetworkPolicy.kindOf(hasInternet = true, notMetered = false))
    }

    @Test fun `tanpa Hanya Wi-Fi selalu boleh`() {
        for (kind in NetworkKind.values()) assertTrue("$kind", NetworkPolicy.allowed(false, kind))
    }

    @Test fun `dengan Hanya Wi-Fi hanya jaringan tidak berkuota`() {
        assertTrue(NetworkPolicy.allowed(true, NetworkKind.UNMETERED))
        assertFalse(NetworkPolicy.allowed(true, NetworkKind.METERED))
        assertFalse(NetworkPolicy.allowed(true, NetworkKind.NONE))
    }
}
