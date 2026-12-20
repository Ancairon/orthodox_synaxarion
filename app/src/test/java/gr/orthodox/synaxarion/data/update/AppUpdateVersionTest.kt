package gr.orthodox.synaxarion.data.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateVersionTest {

    @Test
    fun `a later part makes a version newer`() {
        assertTrue(isNewer("1.0.1", "1.0.0"))
        assertTrue(isNewer("1.1.0", "1.0.9"))
        assertTrue(isNewer("2.0.0", "1.99.99"))
    }

    @Test
    fun `parts compare as numbers, not text`() {
        assertTrue(isNewer("1.10.0", "1.9.0"))
    }

    @Test
    fun `the same or an older version is not newer`() {
        assertFalse(isNewer("1.0.0", "1.0.0"))
        assertFalse(isNewer("0.9.0", "1.0.0"))
    }

    @Test
    fun `tags not shaped X_Y_Z are never newer`() {
        assertFalse(isNewer("1.1", "1.0.0"))
        assertFalse(isNewer("1.1.0-beta", "1.0.0"))
        assertFalse(isNewer("latest", "1.0.0"))
    }
}
