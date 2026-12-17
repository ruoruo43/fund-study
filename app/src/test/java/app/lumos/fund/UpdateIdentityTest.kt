package app.lumos.fund

import android.content.pm.PackageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class UpdateIdentityTest {
    private val self = PackageIdentity("app.lumos.fund", setOf("one"), 10301L, "1.3.1")
    private val next = self.copy(versionCode = 10400L, versionName = "1.4.0")
    private val release = Release("v1.4.0", 10400, 1L, 500L, "a".repeat(64))

    @Suppress("DEPRECATION")
    @Test fun requestCertificateCollectionAndTheFullModernSignerSet() {
        assertNotEquals(0, ARCHIVE_SIGNING_FLAGS and PackageManager.GET_SIGNATURES)
        assertNotEquals(0, ARCHIVE_SIGNING_FLAGS and PackageManager.GET_SIGNING_CERTIFICATES)
    }

    @Test fun rejectPartialAndMissingSignerEvidenceEvenForManualUpdates() {
        listOf(emptySet(), setOf("other"), setOf("one", "other")).forEach { evidence ->
            assertThrows(UserError::class.java) { self.verifyUpgrade(next.copy(signers = evidence), null) }
            assertThrows(UserError::class.java) { self.copy(signers = evidence).verifyUpgrade(next, release) }
        }
        assertThrows(UserError::class.java) {
            self.copy(signers = emptySet()).verifyUpgrade(next.copy(signers = emptySet()), null)
        }
    }

    @Test fun requireSamePackageAndStrictlyNewerVersion() {
        listOf(self, self.copy(versionCode = 10300L), next.copy(packageName = "app.lumos.fund.atlas")).forEach {
            assertThrows(UserError::class.java) { self.verifyUpgrade(it, null) }
        }
        assertEquals("1.4.0", self.verifyUpgrade(next, null))
    }

    @Test fun stableAssetMustAgreeWithBothVersionFields() {
        assertEquals("1.4.0", self.verifyUpgrade(next, release))
        assertThrows(UserError::class.java) { self.verifyUpgrade(next.copy(versionName = "1.4.0-rc"), release) }
        assertThrows(UserError::class.java) { self.verifyUpgrade(next.copy(versionCode = 10401L), release) }
    }
}
