package com.ks.jaiplayer.update

import com.ks.jaiplayer.desktop.DesktopInstaller
import com.ks.jaiplayer.desktop.updatePublicKeys
import com.ks.utility.appupdate.UpdateSignature
import java.io.File
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SignedInstallTest {
    private val keys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
    private val installer = DesktopInstaller(beforeQuit = {})

    private fun sign(bytes: ByteArray): String = Base64.getEncoder().encodeToString(
        Signature.getInstance("Ed25519").apply { initSign(keys.private); update(bytes) }.sign(),
    )

    /** Signed by a key the app does not carry: refused before anything is opened. */
    @Test fun aForeignSignatureIsRefused() {
        val file = File.createTempFile("ks-jaiplayer", ".dmg").apply { deleteOnExit() }
        val sums = "${"0".repeat(64)}  ${file.name}\n".toByteArray()
        assertFailsWith<UpdateRefused> { installer.open(file, SignedSums(sums, sign(sums))) }
    }

    @Test fun theAppsKeysAreReadableEd25519Keys() {
        assertEquals(2, updatePublicKeys.size)
        val sums = byteArrayOf(1)
        // Each key decodes; a signature by another key is not theirs.
        val factory = java.security.KeyFactory.getInstance("Ed25519")
        updatePublicKeys.forEach { factory.generatePublic(java.security.spec.X509EncodedKeySpec(Base64.getDecoder().decode(it))) }
        assertEquals(UpdateSignature.Check.INVALID, UpdateSignature.check(sums, sign(sums), updatePublicKeys))
    }

    /** The release workflow signs for the keys the app carries. */
    @Test fun theReleaseWorkflowNamesTheSameKeys() {
        val workflow = File("../.github/workflows/release.yml").readText()
        assertTrue("update-public-keys: \"${updatePublicKeys.joinToString(" ")}\"" in workflow)
    }
}
