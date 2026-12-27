package za.co.safeblocker.shield

/**
 * Decides whether the Settings / installer screen now on top is one that could
 * switch Safe Blocker off, so the overlay should ask for the partner PIN first.
 *
 * Pure text matching (no Android types) so it can be unit-tested: the service
 * passes the foreground package, Safe Blocker's own app label, and the visible
 * on-screen text. Screens and wording vary by OEM, so this stays heuristic and
 * errs toward guarding when Safe Blocker's name sits next to a risky action.
 */
object SettingsTargets {

    private val SETTINGS = setOf(
        "com.android.settings",
        "com.samsung.android.settings",
    )
    private val INSTALLERS = setOf(
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.miui.packageinstaller",
    )

    // human reason -> words that identify it (any one, case-insensitive, substring)
    private val ACTIONS = linkedMapOf(
        "uninstall Safe Blocker" to listOf("uninstall", "remove app"),
        "remove Safe Blocker's device-admin protection" to
            listOf("deactivate", "device admin", "device administrator"),
        "clear Safe Blocker's data" to listOf("clear storage", "clear data", "clear & reset"),
        "force stop Safe Blocker" to listOf("force stop", "force close"),
        "disable Safe Blocker" to listOf("disable", "turn off"),
    )

    /**
     * A short reason ("stop Safe Blocker being uninstalled") when ``texts`` show a
     * screen acting on Safe Blocker, otherwise null. ``appLabel`` is Safe Blocker's
     * launcher label; ``pkg`` is the foreground package.
     */
    fun guardedReason(pkg: String, appLabel: String, texts: Collection<String>): String? {
        val launcher = pkg.contains("launcher")
        val relevant = launcher || pkg in SETTINGS || pkg in INSTALLERS || pkg.endsWith(".settings") ||
            pkg.contains("packageinstaller") || pkg.contains("appdetail")
        if (!relevant) return null
        val haystack = texts.map { it.lowercase() }
        val label = appLabel.lowercase()
        // the screen must be about Safe Blocker itself, not some other app
        val mentionsUs = haystack.any { it.contains(label) } || pkg in INSTALLERS
        if (launcher) {
            // home-screen uninstall box, drawn by the launcher itself on many phones
            val asks = haystack.any { it.contains("uninstall") && it.contains(label) } ||
                (haystack.size < 15 && mentionsUs && haystack.any { it.contains("uninstall") })
            return if (asks) "uninstall Safe Blocker" else null
        }
        if (!mentionsUs) return null
        for ((reason, words) in ACTIONS) {
            if (haystack.any { h -> words.any { h.contains(it) } }) return reason
        }
        return null
    }
}
