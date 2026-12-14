package org.avmedia.gshockGoogleSync.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GithubUpdaterTest {
    @Test
    fun comparesDottedVersions() {
        assertTrue(GithubUpdater.isNewer("v42.9.41", "42.9.40"))
        assertTrue(GithubUpdater.isNewer("42.10.0", "42.9.40"))
        assertFalse(GithubUpdater.isNewer("v42.9.40", "42.9.40"))
        assertFalse(GithubUpdater.isNewer("42.9.39", "42.9.40"))
    }
}
