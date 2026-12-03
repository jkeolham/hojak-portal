package com.ttolmany.hojak.portal

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class AppUpdater(private val activity: Activity) {

    companion object {
        private const val VERSION_URL = "https://jkeolham.github.io/hojak-portal/version.json"
    }

    data class RemoteVersion(
        val versionCode: Int,
        val versionName: String,
        val apkUrl: String,
        val releaseNotes: String
    )

    private val mainHandler = Handler(Looper.getMainLooper())

    fun checkForUpdates(
        silent: Boolean = false,
        onUpdateFound: ((RemoteVersion) -> Unit)? = null
    ) {
        if (!silent) {
            Toast.makeText(activity, "최신 버전 확인 중...", Toast.LENGTH_SHORT).show()
        }

        Thread {
            try {
                val url = URL("$VERSION_URL?t=${System.currentTimeMillis()}")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    requestMethod = "GET"
                    setRequestProperty("Cache-Control", "no-cache")
                }

                val code = conn.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    throw RuntimeException("HTTP $code")
                }

                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val json = JSONObject(body)
                val remote = RemoteVersion(
                    versionCode = json.getInt("versionCode"),
                    versionName = json.getString("versionName"),
                    apkUrl = json.getString("apkUrl"),
                    releaseNotes = json.optString("releaseNotes", "")
                )

                mainHandler.post {
                    if (activity.isFinishing || activity.isDestroyed) return@post

                    if (remote.versionCode > BuildConfig.VERSION_CODE) {
                        onUpdateFound?.invoke(remote)
                        showUpdateDialog(remote)
                    } else if (!silent) {
                        AlertDialog.Builder(activity)
                            .setTitle("최신 버전입니다")
                            .setMessage("현재 설치된 버전(v${BuildConfig.VERSION_NAME})이 최신 버전입니다.\n\n강제로 다시 다운로드하여 재설치할까요?")
                            .setPositiveButton("닫기", null)
                            .setNeutralButton("재설치") { _, _ ->
                                startUpdateFlow(remote)
                            }
                            .show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                mainHandler.post {
                    if (!silent && !activity.isFinishing && !activity.isDestroyed) {
                        Toast.makeText(
                            activity,
                            "업데이트 확인 실패: ${e.message ?: "네트워크 오류"}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }.start()
    }

    fun showUpdateDialog(remote: RemoteVersion) {
        if (activity.isFinishing || activity.isDestroyed) return

        val notes = if (remote.releaseNotes.isNotBlank()) "\n\n[변경 사항]\n${remote.releaseNotes}" else ""
        AlertDialog.Builder(activity)
            .setTitle("새 버전 업데이트 (v${remote.versionName})")
            .setMessage("현재 버전: v${BuildConfig.VERSION_NAME}\n최신 버전: v${remote.versionName}$notes")
            .setPositiveButton("지금 업데이트") { _, _ ->
                startUpdateFlow(remote)
            }
            .setNegativeButton("나중에", null)
            .show()
    }

    private fun startUpdateFlow(remote: RemoteVersion) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !activity.packageManager.canRequestPackageInstalls()
        ) {
            AlertDialog.Builder(activity)
                .setTitle("설치 권한 필요")
                .setMessage("앱 내에서 바로 업데이트를 설치하려면 '이 출처 허용(알 수 없는 앱 설치)' 권한을 한 번만 켜주셔야 합니다.")
                .setPositiveButton("설정으로 이동") { _, _ ->
                    val intent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${activity.packageName}")
                    )
                    activity.startActivity(intent)
                }
                .setNegativeButton("취소", null)
                .show()
            return
        }

        downloadAndInstall(remote)
    }

    private fun downloadAndInstall(remote: RemoteVersion) {
        val pad = (18 * activity.resources.displayMetrics.density).toInt()
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        val statusText = TextView(activity).apply {
            text = "v${remote.versionName} 다운로드 준비 중..."
            textSize = 13f
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val progressBar = ProgressBar(
            activity,
            null,
            android.R.attr.progressBarStyleHorizontal
        ).apply {
            isIndeterminate = false
            max = 100
            progress = 0
            setPadding(0, pad / 2, 0, 0)
        }
        layout.addView(statusText)
        layout.addView(progressBar)

        val dialog = AlertDialog.Builder(activity)
            .setTitle("호작 앱 업데이트")
            .setView(layout)
            .setCancelable(false)
            .create()
        dialog.show()

        Thread {
            try {
                val updateDir = File(activity.cacheDir, "update").apply { mkdirs() }
                val apkFile = File(updateDir, "Hojak-update.apk")
                if (apkFile.exists()) apkFile.delete()

                var currentUrl = remote.apkUrl
                var conn: HttpURLConnection
                var redirects = 0
                while (true) {
                    conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15000
                        readTimeout = 30000
                        instanceFollowRedirects = true
                    }
                    val code = conn.responseCode
                    if (code in 300..399 && redirects < 5) {
                        val loc = conn.getHeaderField("Location") ?: break
                        conn.disconnect()
                        currentUrl = loc
                        redirects++
                    } else {
                        break
                    }
                }

                if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                    throw RuntimeException("다운로드 오류 (HTTP ${conn.responseCode})")
                }

                val totalBytes = conn.contentLengthLong
                conn.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buffer = ByteArray(8192)
                        var downloaded = 0L
                        var read: Int
                        var lastPct = -1
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0) {
                                val pct = ((downloaded * 100) / totalBytes).toInt()
                                if (pct != lastPct) {
                                    lastPct = pct
                                    val mbDone = String.format("%.1f", downloaded / (1024f * 1024f))
                                    val mbTotal = String.format("%.1f", totalBytes / (1024f * 1024f))
                                    mainHandler.post {
                                        progressBar.progress = pct
                                        statusText.text = "$pct% ($mbDone / $mbTotal MB)"
                                    }
                                }
                            }
                        }
                    }
                }
                conn.disconnect()

                mainHandler.post {
                    if (dialog.isShowing) dialog.dismiss()
                    installApk(apkFile)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                mainHandler.post {
                    if (dialog.isShowing) dialog.dismiss()
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        Toast.makeText(
                            activity,
                            "업데이트 다운로드 실패: ${e.message ?: "오류"}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }.start()
    }

    private fun installApk(apkFile: File) {
        try {
            val uri = FileProvider.getUriForFile(
                activity,
                "${activity.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(
                activity,
                "설치 화면 실행 실패: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
