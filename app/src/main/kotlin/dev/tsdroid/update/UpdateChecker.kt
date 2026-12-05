package dev.tsdroid.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val tagName: String,
    val versionName: String,
    val changelog: String,
    val downloadUrl: String,
    val apkSize: Long,
)

data class CheckResult(
    val update: UpdateInfo?,
    val error: String?,
)

object UpdateChecker {
    private const val TAG = "UpdateChecker"
    // Releases of this fork are signed with its own key, so updates must come from here: an APK
    // from another fork would not install over this one.
    private const val REPO = "vUnkname/TS6-Droid-FA"
    private const val API_URL = "https://api.github.com/repos/$REPO/releases/latest"

    suspend fun checkForUpdate(currentVersionName: String): CheckResult = withContext(Dispatchers.IO) {
        try {
            val url = URL(API_URL)
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 10000
            conn.readTimeout = 10000
            conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
            conn.setRequestProperty("User-Agent", "TS6-Droid/2.0")

            if (conn.responseCode != 200) {
                conn.disconnect()
                return@withContext CheckResult(null, "Server responded with ${conn.responseCode}")
            }

            val json = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val obj = JSONObject(json)
            val tagName = obj.optString("tag_name", "")
            val versionName = tagName.removePrefix("v").removeSuffix("-Han")
            val body = obj.optString("body", "")

            // Compare versions properly — strip -Han suffix first
            if (!isNewerVersion(currentVersionName, versionName)) {
                return@withContext CheckResult(null, null) // no update, no error
            }

            val assets = obj.getJSONArray("assets")
            val downloadUrl: String
            val apkSize: Long
            // A release carries one APK per ABI plus a universal APK (and a checksum file):
            // take the one built for this device.
            val apkAssets = (0 until assets.length())
                .map { assets.getJSONObject(it) }
                .filter { it.optString("name", "").endsWith(".apk", ignoreCase = true) }
            val chosenName = pickApkAsset(apkAssets.map { it.optString("name", "") }, Build.SUPPORTED_ABIS.toList())
            val apkAsset = apkAssets.firstOrNull { it.optString("name", "") == chosenName }
            if (apkAsset != null) {
                downloadUrl = apkAsset.optString("browser_download_url", "")
                apkSize = apkAsset.optLong("size", 0L)
            } else {
                // No APK uploaded yet — provide fallback to releases page
                downloadUrl = "https://github.com/$REPO/releases/tag/$tagName"
                apkSize = 0L
            }

            CheckResult(
                UpdateInfo(
                    tagName = tagName,
                    versionName = versionName,
                    changelog = body,
                    downloadUrl = downloadUrl,
                    apkSize = apkSize,
                ),
                error = null,
            )
        } catch (e: Exception) {
            Log.e(TAG, "Update check failed", e)
            CheckResult(null, e.message ?: "Network request failed")
        }
    }

    /**
     * Picks the APK to download from a release's asset names: the one named `*-<abi>.apk` for the
     * device's most preferred ABI, else the universal APK, else the first APK (older releases
     * carried a single APK with no ABI in its name). Returns null when there is no APK.
     */
    internal fun pickApkAsset(names: List<String>, deviceAbis: List<String>): String? {
        val apks = names.filter { it.endsWith(".apk", ignoreCase = true) }
        for (abi in deviceAbis) {
            apks.firstOrNull { it.endsWith("-$abi.apk", ignoreCase = true) }?.let { return it }
        }
        return apks.firstOrNull { it.endsWith("-universal.apk", ignoreCase = true) } ?: apks.firstOrNull()
    }

    // internal so the unit tests can exercise the comparison directly
    internal fun isNewerVersion(current: String, latest: String): Boolean {
        val currentClean = current.removeSuffix("-Han")
        val latestClean = latest.removeSuffix("-Han")

        val currentParts = currentClean.split(".").mapNotNull { it.toIntOrNull() }
        val latestParts = latestClean.split(".").mapNotNull { it.toIntOrNull() }

        val maxLen = maxOf(currentParts.size, latestParts.size)
        for (i in 0 until maxLen) {
            val c = currentParts.getOrElse(i) { 0 }
            val l = latestParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        return false
    }

    fun openDownload(context: Context, url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open URL", e)
        }
    }
}