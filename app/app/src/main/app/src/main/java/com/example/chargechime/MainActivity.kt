package com.example.chargechime

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var status: TextView
    private val prefs by lazy { getSharedPreferences(ChargingService.PREFS, MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        val title = TextView(this).apply {
            text = "充电提示音（叠加播放，不替换系统音）"
            textSize = 18f
        }
        status = TextView(this).apply { textSize = 14f }

        val btnCharge = Button(this).apply {
            text = "选择插电音频"
            setOnClickListener { pickAudio(REQ_CHARGE) }
        }
        val btnUnplug = Button(this).apply {
            text = "选择拔电音频"
            setOnClickListener { pickAudio(REQ_UNPLUG) }
        }
        val btnStart = Button(this).apply {
            text = "开始监听"
            setOnClickListener { startService() }
        }
        val btnStop = Button(this).apply {
            text = "停止监听"
            setOnClickListener {
                stopService(Intent(this@MainActivity, ChargingService::class.java))
                Toast.makeText(this@MainActivity, "已停止", Toast.LENGTH_SHORT).show()
            }
        }
        val btnAppInfo = Button(this).apply {
            text = "打开本应用设置（设省电策略/自启动）"
            setOnClickListener {
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }

        root.addView(title)
        root.addView(status)
        root.addView(btnCharge)
        root.addView(btnUnplug)
        root.addView(btnStart)
        root.addView(btnStop)
        root.addView(btnAppInfo)
        setContentView(root)
        updateStatus()

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
        }
    }

    private fun pickAudio(req: Int) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(i, req)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {}
        val key = when (requestCode) {
            REQ_CHARGE -> ChargingService.KEY_CHARGE
            REQ_UNPLUG -> ChargingService.KEY_UNPLUG
            else -> return
        }
        prefs.edit().putString(key, uri.toString()).apply()
        updateStatus()
        Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show()
    }

    private fun startService() {
        val i = Intent(this, ChargingService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        Toast.makeText(this, "已开始监听，建议按页面提示设置省电策略", Toast.LENGTH_LONG).show()
    }

    private fun updateStatus() {
        val c = prefs.getString(ChargingService.KEY_CHARGE, null)
        val u = prefs.getString(ChargingService.KEY_UNPLUG, null)
        status.text = buildString {
            append("插电音频："); append(if (c == null) "未选择" else "已选择")
            append("\n拔电音频："); append(if (u == null) "未选择" else "已选择")
            append("\n\n红米 K70：设置 → 应用 → 本应用 → 省电策略 → 无限制；最近任务里锁定本应用。")
        }
    }

    companion object {
        private const val REQ_CHARGE = 1001
        private const val REQ_UNPLUG = 1002
        private const val REQ_NOTIF = 1003
    }
}
