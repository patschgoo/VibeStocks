package com.vibestocks.app.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** A published version on the GitHub Releases page. */
data class AppRelease(val name: String, val code: Long, val apkUrl: String)

/**
 * Finds new versions on the GitHub Releases page and installs them from inside the app.
 *
 * The APK goes straight to Android's PackageInstaller with "no user action needed". On Android 12+
 * Android then updates without asking, as long as this app did the previous install of itself
 * (so the first update after switching from the browser still asks once). Older phones get one
 * confirm tap. Every release must be signed with the same key, or Android refuses the update.
 */
class AppUpdate(private val context: Context) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /** This build's number: CI sets versionCode to its run number, the same N as in tag v0.1.N. */
    val currentCode: Long = PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(context.packageName, 0))
    val currentName: String = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"

    /** The latest release, or null if it has no APK. */
    suspend fun latest(): AppRelease? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(LATEST_URL).header("Accept", "application/vnd.github+json").build()
        val body = http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code} from GitHub")
            r.body?.string() ?: throw IOException("Empty answer from GitHub")
        }
        val root = Json.parseToJsonElement(body).jsonObject
        val tag = root["tag_name"]?.jsonPrimitive?.contentOrNull ?: return@withContext null
        val code = tag.substringAfterLast('.').toLongOrNull() ?: return@withContext null
        val apk = root["assets"]?.jsonArray?.map { it.jsonObject }?.firstOrNull {
            it["name"]?.jsonPrimitive?.contentOrNull?.endsWith(".apk") == true
        }?.get("browser_download_url")?.jsonPrimitive?.contentOrNull ?: return@withContext null
        AppRelease(tag.removePrefix("v"), code, apk)
    }

    /** Android asks once whether this app may install apps; false means the settings page was opened. */
    fun ensureInstallAllowed(): Boolean {
        if (context.packageManager.canRequestPackageInstalls()) return true
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return false
    }

    /** Downloads the APK of [release] into the cache. */
    suspend fun download(release: AppRelease): File = withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, "update.apk")
        http.newCall(Request.Builder().url(release.apkUrl).build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code} while downloading")
            val body = r.body ?: throw IOException("Empty download")
            file.outputStream().use { out -> body.byteStream().use { it.copyTo(out) } }
        }
        file
    }

    /** Hands [apk] to Android's PackageInstaller; the result arrives in [UpdateReceiver]. */
    suspend fun install(apk: File) = withContext(Dispatchers.IO) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("update.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                // Mutable, so Android can add the install result to it.
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val status = PendingIntent.getBroadcast(
                    context, id,
                    Intent(context, UpdateReceiver::class.java).setAction("${context.packageName}.UPDATE_STATUS"),
                    flags,
                )
                session.commit(status.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }

    companion object {
        private const val LATEST_URL = "https://api.github.com/repos/patschgoo/VibeStocks/releases/latest"

        /** Why the last install failed, for the update card; null when there is nothing to say. */
        val failure = MutableStateFlow<String?>(null)
    }
}

/** Receives the PackageInstaller result. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // First update after switching, or Android < 12: show Android's confirm box.
                @Suppress("DEPRECATION")
                val confirm = (
                    if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                    ) ?: return
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    context.startActivity(confirm)
                } catch (e: Exception) {
                    AppUpdate.failure.value = "Android didn't show the install screen. Open the app and try again."
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // Android restarts the app; it says "Updated to …" when it opens.
            else -> AppUpdate.failure.value =
                intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "The update could not be installed."
        }
    }
}
