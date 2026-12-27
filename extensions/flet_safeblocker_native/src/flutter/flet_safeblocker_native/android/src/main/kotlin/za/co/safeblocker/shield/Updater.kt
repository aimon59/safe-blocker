package za.co.safeblocker.shield

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest

/**
 * Self-update from a GitHub release, built so an update can never wipe data:
 * the APK is only handed to Android when it has the same package name, a
 * higher versionCode and the SAME signing certificate as the installed app,
 * i.e. when Android will update in place and keep every byte of app data.
 */
object Updater {
    private const val ACTION_RESULT = "za.co.safeblocker.shield.UPDATE_RESULT"

    fun apkFile(ctx: Context): File = File(File(ctx.cacheDir, "updates").apply { mkdirs() }, "update.apk")

    /** Follows GitHub's redirect to its asset host (https -> https). Returns bytes written. */
    /**
     * Android's DownloadManager does the fetching, so it carries on if the app is left or
     * closed. Calling again with the same URL picks the running download back up.
     */
    fun download(ctx: Context, url: String): Long {
        val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
        val prefs = ctx.getSharedPreferences("updater", Context.MODE_PRIVATE)
        val folder = ctx.getExternalFilesDir(null) ?: throw IllegalStateException("No storage for the download")
        val file = File(folder, "update-${url.hashCode()}.apk")

        fun status(id: Long): Int? =
            dm.query(android.app.DownloadManager.Query().setFilterById(id)).use { c ->
                if (!c.moveToFirst()) null
                else c.getInt(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_STATUS))
            }

        val saved = prefs.getLong("id", -1L)
        var id = if (prefs.getString("url", null) == url) saved else -1L
        val state = if (id == -1L) null else status(id)
        if (state == null || state == android.app.DownloadManager.STATUS_FAILED ||
            (state == android.app.DownloadManager.STATUS_SUCCESSFUL && !file.exists())
        ) {
            if (saved != -1L) dm.remove(saved)
            file.delete()
            val request = android.app.DownloadManager.Request(android.net.Uri.parse(url))
                .setTitle("Safe Blocker update")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(
                    android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                .setDestinationInExternalFilesDir(ctx, null, file.name)
            id = dm.enqueue(request)
            prefs.edit().putString("url", url).putLong("id", id).apply()
        }

        // the app's screen reads this file to show how far the download has got
        fun report() {
            val dir = Store.folder(ctx) ?: return
            dm.query(android.app.DownloadManager.Query().setFilterById(id)).use { c ->
                if (!c.moveToFirst()) return
                val done = c.getLong(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total = c.getLong(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                File(dir, "update_progress.txt").writeText("$done $total")
            }
        }

        while (true) {
            report()
            when (status(id)) {
                android.app.DownloadManager.STATUS_SUCCESSFUL -> break
                android.app.DownloadManager.STATUS_FAILED -> throw IllegalStateException("Download failed")
                null -> throw IllegalStateException("Download was cancelled")
                else -> Thread.sleep(1000)
            }
        }
        val target = apkFile(ctx)
        file.copyTo(target, overwrite = true)
        dm.remove(id) // frees the second copy
        return target.length()
    }

    /** Checks that make an in-place (data-preserving) update certain. */
    fun verify(ctx: Context, file: File): Map<String, Any?> {
        val pm = ctx.packageManager
        val installed = packageInfo(pm, ctx.packageName)
        val candidate = archiveInfo(pm, file)
            ?: return mapOf("ok" to false, "reason" to "The download isn't a valid Android app.")
        val installedCode = versionCode(installed)
        val candidateCode = versionCode(candidate)
        val installedSigners = signerDigests(installed)
        val candidateSigners = signerDigests(candidate)
        val reason = when {
            candidate.packageName != ctx.packageName ->
                "That file is a different app (${candidate.packageName})."
            candidateSigners.isEmpty() || candidateSigners != installedSigners ->
                "That file isn't signed with Safe Blocker's key. Android would make you uninstall first, " +
                    "which would erase your rules and partner settings - so it was not installed."
            candidateCode <= installedCode ->
                "That file isn't newer than the installed version."
            else -> null
        }
        return mapOf(
            "ok" to (reason == null),
            "reason" to reason,
            "version_name" to candidate.versionName,
            "version_code" to candidateCode,
            "installed_code" to installedCode,
        )
    }

    fun canInstall(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ctx.packageManager.canRequestPackageInstalls()

    /** Hands the verified APK to PackageInstaller; Android then asks the user to confirm. */
    fun install(ctx: Context, file: File) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            file.inputStream().use { input ->
                session.openWrite("safeblocker.apk", 0, file.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val intent = Intent(ctx, UpdateReceiver::class.java).setAction(ACTION_RESULT)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            session.commit(PendingIntent.getBroadcast(ctx, sessionId, intent, flags).intentSender)
        }
    }

    fun signerSha256(ctx: Context): List<String> =
        signerDigests(packageInfo(ctx.packageManager, ctx.packageName))

    // --- helpers -------------------------------------------------------------------

    @Suppress("DEPRECATION")
    private fun packageInfo(pm: PackageManager, name: String): PackageInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(name, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            pm.getPackageInfo(name, PackageManager.GET_SIGNATURES)
        }

    @Suppress("DEPRECATION")
    private fun archiveInfo(pm: PackageManager, file: File): PackageInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageArchiveInfo(file.path, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            pm.getPackageArchiveInfo(file.path, PackageManager.GET_SIGNATURES)
        }

    @Suppress("DEPRECATION")
    private fun versionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()

    @Suppress("DEPRECATION")
    private fun signerDigests(info: PackageInfo): List<String> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.let { s ->
                if (s.hasMultipleSigners()) s.apkContentsSigners else s.signingCertificateHistory
            }
        } else {
            info.signatures
        } ?: return emptyList()
        val sha = MessageDigest.getInstance("SHA-256")
        return sigs.map { sig -> sha.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) } }.sorted()
    }
}

/** PackageInstaller reports back here: show Android's confirm screen, log failures. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                confirm?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> Store.event(context, "update_installed")
            else -> Store.event(
                context,
                "update_failed",
                intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "status $status",
            )
        }
    }
}
