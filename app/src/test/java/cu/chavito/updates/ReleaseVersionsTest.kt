package cu.chavito.updates

import org.junit.Assert.*
import org.junit.Test

class ReleaseVersionsTest {
    @Test fun comparesNumericVersionsAndPrereleases() {
        assertTrue(ReleaseVersions.compare("v0.1.10", "0.1.9")!! > 0)
        assertTrue(ReleaseVersions.compare("v1.0.0", "1.0.0-rc.2")!! > 0)
        assertTrue(ReleaseVersions.compare("v1.0.0-rc.10", "1.0.0-rc.2")!! > 0)
        assertEquals(0, ReleaseVersions.compare("v0.1.5", "0.1.5"))
    }
    @Test fun doesNotGuessTheVersionOfLocalBuilds() {
        assertNull(ReleaseVersions.compare("v0.1.5", "prueba-local"))
        assertFalse(ReleaseVersions.valid("v1.0.0/../../other"))
        assertFalse(ReleaseVersions.valid("v1.0.0-"))
    }
}
