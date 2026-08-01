package com.TTHorror.freekey

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.io.DataOutputStream
import java.util.Scanner

class KeyMonitorService : Service() {

    private var process: Process? = null
    private var isRunning = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundService()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!isRunning) {
            startListening()
        }
        return START_STICKY
    }

    private fun startForegroundService() {
        val channelId = "KeyMonitorChannel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "按键后台监听",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("FreeKey 正在运行")
            .setContentText("后台按键监听已启用")
            .setSmallIcon(R.drawable.dangdang)
            .build()

        startForeground(1, notification)
    }

    private fun startListening() {
        isRunning = true
        Thread {
            try {
                val prefs = getSharedPreferences("mappings", Context.MODE_PRIVATE)
                process = Runtime.getRuntime().exec("su")
                val os = DataOutputStream(process!!.outputStream)
                os.writeBytes("getevent\n")
                os.flush()

                val scanner = Scanner(process!!.inputStream)
                while (isRunning && scanner.hasNextLine()) {
                    val line = scanner.nextLine()
                    val parts = line.split(Regex("\\s+"))
                    if (parts.size >= 4) {
                        val type = parts[1]
                        val code = parts[2]
                        val value = parts[3]

                        if (type == "0001" && value == "00000001") { // EV_KEY Down
                            // 检查是否正在处于检测按键模式，如果是，则不执行快捷启动，避免干扰检测
                            if (!KeyInterceptorService.isDetecting) {
                                val scanCode = code.toInt(16)
                                val targetScanCode = prefs.getInt("launch_app_scancode", -1)
                                
                                if (scanCode == targetScanCode) {
                                    launchApp()
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    private fun launchApp() {
        val prefs = getSharedPreferences("mappings", Context.MODE_PRIVATE)
        val packageName = prefs.getString("launch_app_package", "com.TTHorror.freekey")
        
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName!!)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(launchIntent)
        } else {
            // Fallback to self if package not found or no launch intent
            val intent = Intent(this, MainActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        process?.destroy()
    }
}
