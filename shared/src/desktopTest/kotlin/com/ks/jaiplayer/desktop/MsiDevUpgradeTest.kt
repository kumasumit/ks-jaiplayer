package com.ks.jaiplayer.desktop

import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains

/**
 * JP-019: a DEV .msi over an older build of the same version stopped with error 1638. scripts/msi-dev-upgrade.ps1 sets
 * the same-version flag (256) on the upgrade rows; Windows only, so here the wiring is checked, DEV builds only.
 */
class MsiDevUpgradeTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "scripts/msi-dev-upgrade.ps1").exists() }

    // issue: JP-019
    @Test
    fun theScriptSetsTheSameVersionFlagOnTheUpgradeRowsAndTheDevMsiRunsItOnly() {
        val script = File(root, "scripts/msi-dev-upgrade.ps1").readText()
        assertContains(script, "-bor 256")
        assertContains(script, "-Check")
        val gradle = File(root, "desktop/windows/build.gradle.kts").readText()
        assertContains(gradle, "scripts/msi-dev-upgrade.ps1")
        assertContains(gradle, "onlyIf { isDev && ")
    }
}
