package com.ks.jaiplayer.desktop

import com.ks.jaiplayer.settings.SettingsStore
import com.ks.jaiplayer.update.GitHubUpdater
import com.ks.jaiplayer.update.OpenedOn
import com.ks.jaiplayer.update.SignedSums
import com.ks.jaiplayer.update.UpdateInstaller
import com.ks.jaiplayer.update.UpdateRefused
import com.ks.utility.appupdate.UpdatePlatform
import com.ks.utility.appupdate.DesktopInstaller.Trust
import java.io.File
import com.ks.utility.appupdate.DesktopInstaller as Installer

/** The running version: the packaged app and `run` pass it as -Djaiplayer.version (from the git tag). */
fun desktopAppVersion(): String = System.getProperty("jaiplayer.version")?.takeIf { it.isNotBlank() } ?: "0.0.0"

/**
 * The public halves of the suite's update key (Ed25519): the one in use and a spare. A Mac or
 * Windows release is signed with the private one; the release workflow is given the same two
 * (`update-public-keys` in `.github/workflows/release.yml`).
 */
val updatePublicKeys = listOf(
    "MCowBQYDK2VwAyEA6mIx9vHeHPRrm15yIMKhVJW+t8bbUAa0FVx5/gkKxRQ=",
    "MCowBQYDK2VwAyEAtrGyXoLmofDh0lzNt4J4FGHUqG8mdovcIqk6W1UnWwA=",
)

/**
 * Where updates are downloaded, and ks-utility's desktop installer (`com.ks.utility.appupdate.
 * DesktopInstaller`), which first checks the release's signature. On macOS a signed update
 * replaces the app and opens it again; where it cannot, and for an unsigned release, the dmg is
 * opened and the app quits 6 s later so Finder can replace it. Windows starts the installer and
 * quits.
 */
class DesktopInstaller(
    beforeQuit: () -> Unit,
    private val trust: Trust = Trust(updatePublicKeys, "com.ks.jaiplayer", desktopAppVersion()),
    private val installer: Installer = Installer(DesktopVariant.appName, beforeQuit),
) : UpdateInstaller {
    override fun downloadDir(): File = File(DesktopVariant.cacheDir(), "update")

    override val checksSignature: Boolean get() = true

    override fun open(file: File, signed: SignedSums?): OpenedOn {
        if (signed == null) return opened(installer.open(file))
        return try {
            when (val result = installer.install(file, signed.sums, signed.signature, trust)) {
                Installer.Installation.Installing -> OpenedOn.MacInstalling
                is Installer.Installation.Handed -> opened(result.how)
            }
        } catch (e: Installer.RefusedException) {
            throw UpdateRefused(e)
        }
    }

    private fun opened(how: Installer.Opened) = when (how) {
        Installer.Opened.MAC -> OpenedOn.Mac
        Installer.Opened.WINDOWS -> OpenedOn.Windows
    }
}

fun desktopUpdater(settings: SettingsStore, beforeQuit: () -> Unit): GitHubUpdater? {
    // A DEV build never offers production files (KS-Suite "DEV and PROD side by side").
    if (DesktopVariant.isDev) return null
    val platform = UpdatePlatform.current() ?: return null
    return GitHubUpdater(GitHubUpdater.REPO, desktopAppVersion(), platform, settings, DesktopInstaller(beforeQuit)).also { it.start() }
}
