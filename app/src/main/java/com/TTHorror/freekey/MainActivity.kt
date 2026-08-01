package com.TTHorror.freekey

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import java.util.Comparator

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var detectButton: Button
    private lateinit var rootDetectButton: Button
    private lateinit var remapButton: Button
    private var lastKeyCode: Int = -1
    private var lastScanCode: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        detectButton = findViewById(R.id.detectButton)
        rootDetectButton = findViewById(R.id.rootDetectButton)
        remapButton = findViewById(R.id.remapButton)

        // Title with version
        findViewById<TextView>(R.id.titleText).text = "FreeKey 按键助手 v1.3"

        detectButton.setOnClickListener {
            startStandardDetection()
        }

        rootDetectButton.setOnClickListener {
            startDeepDetection()
        }

        remapButton.setOnClickListener {
            if (lastScanCode != -1) {
                showRemapDialog()
            } else {
                AlertDialog.Builder(this)
                    .setTitle("操作提示")
                    .setMessage("请先通过“普通检测”或“深度检测”识别您想要修改的物理按键。")
                    .setPositiveButton("我知道了", null)
                    .show()
            }
        }
        
        checkRootAndEnableAccessibility()
    }

    private fun checkRootAndEnableAccessibility() {
        Thread {
            val available = RootUtils.isRootAvailable()
            if (available) {
                // Auto enable accessibility service via Root
                val serviceName = "${packageName}/com.TTHorror.freekey.KeyInterceptorService"
                RootUtils.executeCommand("settings put secure enabled_accessibility_services $serviceName")
                RootUtils.executeCommand("settings put secure accessibility_enabled 1")
                
                runOnUiThread {
                    AlertDialog.Builder(this)
                        .setTitle("环境检查")
                        .setMessage("Root 权限已就绪，拦截服务已自动启用。\n您可以开始修改按键了。")
                        .setPositiveButton("开启探索", null)
                        .show()
                }
            } else {
                runOnUiThread {
                    statusText.text = "错误: 未获取 Root 权限"
                    AlertDialog.Builder(this)
                        .setTitle("权限请求")
                        .setMessage("未检测到 Root 权限。本软件需要 Root 权限来修改系统按键映射文件及自动启用拦截服务。")
                        .setPositiveButton("确定", null)
                        .setCancelable(false)
                        .show()
                }
            }
        }.start()
    }

    private fun startStandardDetection() {
        statusText.text = "普通检测中... 按下按键将被拦截并识别"
        detectButton.isEnabled = false
        rootDetectButton.isEnabled = false
        
        // 1. 停止后台监控服务，防止触发已设置的快捷启动
        stopKeyMonitorService()
        
        // 2. 固定应用，防止系统级按键触发（如 HOME/BACK）
        try {
            startLockTask()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        KeyInterceptorService.isDetecting = true
        KeyInterceptorService.onKeyIntercepted = { keyCode, scanCode ->
            runOnUiThread {
                lastKeyCode = keyCode
                lastScanCode = scanCode
                val keyName = KeyEvent.keyCodeToString(keyCode)
                statusText.text = "检测到按键 (已拦截原效果):\nName: $keyName\nKeyCode: $keyCode\nScanCode: $lastScanCode"
                
                stopDetectionAndRestore()
            }
        }
    }

    private fun startDeepDetection() {
        statusText.text = "深度检测中 (Root)... 请按下任意实体按键"
        detectButton.isEnabled = false
        rootDetectButton.isEnabled = false
        
        stopKeyMonitorService()
        
        // 开启全局拦截标志位
        KeyInterceptorService.isDetecting = true
        
        try {
            startLockTask()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        RootKeyDetector.startDetection(object : RootKeyDetector.OnKeyDetectedListener {
            override fun onKeyDetected(scanCode: Int) {
                runOnUiThread {
                    lastScanCode = scanCode
                    statusText.text = "深度检测到按键:\nScanCode: $lastScanCode\n(深度模式通过底层监听，已尝试抑制干扰)"
                    
                    stopDetectionAndRestore()
                }
            }
        })
    }

    private fun stopDetectionAndRestore() {
        KeyInterceptorService.isDetecting = false
        
        // 延迟解除固定屏幕和恢复服务，给系统事件流一点缓冲时间
        // 防止解除的一瞬间，系统仍然响应了按键的残留效果
        statusText.postDelayed({
            try {
                stopLockTask()
            } catch (e: Exception) {
                e.printStackTrace()
            }
            
            // 重新恢复后台监控服务（如果之前已启用）
            val prefs = getSharedPreferences("mappings", Context.MODE_PRIVATE)
            if (prefs.getInt("launch_app_scancode", -1) != -1) {
                startKeyMonitorService()
            }
            
            detectButton.isEnabled = true
            rootDetectButton.isEnabled = true
        }, 500) // 延迟 500ms
    }

    private fun stopKeyMonitorService() {
        val intent = Intent(this, KeyMonitorService::class.java)
        stopService(intent)
    }

    private fun startKeyMonitorService() {
        val intent = Intent(this, KeyMonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (KeyInterceptorService.isDetecting) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                lastKeyCode = event.keyCode
                lastScanCode = event.scanCode
                val keyName = KeyEvent.keyCodeToString(lastKeyCode)
                statusText.text = "检测到按键 (已拦截):\nName: $keyName\nKeyCode: $lastKeyCode\nScanCode: $lastScanCode"
                
                stopDetectionAndRestore()
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun showRemapDialog() {
        val keyMappings = mutableListOf(
            "HOME" to "主页 (Home)",
            "BACK" to "返回 (Back)",
            "APP_SWITCH" to "多任务 (Recents)",
            "MENU" to "菜单 (Menu)",
            "POWER" to "电源 (Power)",
            "VOLUME_UP" to "音量 +",
            "VOLUME_DOWN" to "音量 -",
            "LAUNCH_SPECIFIED_APP" to "🚀 特殊：启动指定应用 (后台拦截)",
            "MUTE" to "静音",
            "CAMERA" to "相机",
            "SEARCH" to "搜索",
            "VOICE_ASSIST" to "语音助手",
            "DPAD_UP" to "方向键-上",
            "DPAD_DOWN" to "方向键-下",
            "DPAD_LEFT" to "方向键-左",
            "DPAD_RIGHT" to "方向键-右",
            "DPAD_CENTER" to "确认/中心 (OK)",
            "0" to "数字 0",
            "1" to "数字 1",
            "2" to "数字 2",
            "3" to "数字 3",
            "4" to "数字 4",
            "5" to "数字 5",
            "6" to "数字 6",
            "7" to "数字 7",
            "8" to "数字 8",
            "9" to "数字 9",
            "MEDIA_PLAY_PAUSE" to "播放/暂停",
            "MEDIA_NEXT" to "下一曲",
            "MEDIA_PREVIOUS" to "上一曲",
            "MEDIA_STOP" to "停止播放",
            "BRIGHTNESS_UP" to "亮度 +",
            "BRIGHTNESS_DOWN" to "亮度 -",
            "SLEEP" to "休眠",
            "WAKEUP" to "唤醒"
        )

        val displayNames = keyMappings.map { it.second }.toTypedArray()
        
        AlertDialog.Builder(this)
            .setTitle("选择映射功能 (ScanCode: $lastScanCode)")
            .setItems(displayNames) { _, which ->
                val selectedMapping = keyMappings[which]
                
                if (selectedMapping.first == "LAUNCH_SPECIFIED_APP") {
                    showAppSelectionDialog(lastScanCode)
                } else {
                    AlertDialog.Builder(this)
                        .setTitle("确认修改")
                        .setMessage("您确定要将按键扫描码 $lastScanCode 映射为：\n【${selectedMapping.second}】吗？")
                        .setPositiveButton("确定") { _, _ ->
                            remapKey(lastScanCode, selectedMapping.first, selectedMapping.second)
                        }
                        .setNegativeButton("返回", null)
                        .show()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showAppSelectionDialog(scanCode: Int) {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN, null)
        intent.addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = pm.queryIntentActivities(intent, 0)
        
        resolveInfos.sortWith(Comparator { a, b ->
            a.loadLabel(pm).toString().compareTo(b.loadLabel(pm).toString(), ignoreCase = true)
        })

        val appNames = resolveInfos.map { it.loadLabel(pm).toString() }.toTypedArray()
        val packageNames = resolveInfos.map { it.activityInfo.packageName }

        AlertDialog.Builder(this)
            .setTitle("选择要启动的应用")
            .setItems(appNames) { _, which ->
                val selectedPackage = packageNames[which]
                val selectedAppName = appNames[which]
                
                AlertDialog.Builder(this)
                    .setTitle("确认启动项")
                    .setMessage("确定要按下扫描码 $scanCode 时启动：\n【$selectedAppName】吗？")
                    .setPositiveButton("确定") { _, _ ->
                        setupLaunchApp(scanCode, selectedPackage, selectedAppName)
                    }
                    .setNegativeButton("返回", null)
                    .show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun setupLaunchApp(scanCode: Int, packageName: String, appName: String) {
        val prefs = getSharedPreferences("mappings", Context.MODE_PRIVATE)
        prefs.edit().apply {
            putInt("launch_app_scancode", scanCode)
            putString("launch_app_package", packageName)
            putString("launch_app_name", appName)
        }.apply()
        
        val serviceIntent = Intent(this, KeyMonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        
        AlertDialog.Builder(this)
            .setTitle("🚀 快捷启动设置成功")
            .setMessage("已将扫描码 $scanCode 绑定至：\n【$appName】\n\n此功能即时生效，无需重启！")
            .setPositiveButton("太棒了", null)
            .show()
    }

    private fun remapKey(scanCode: Int, targetKey: String, targetName: String) {
        Thread {
            val success = KeyLayoutManager.remapKey(scanCode, targetKey)
            runOnUiThread {
                if (success) {
                    AlertDialog.Builder(this)
                        .setTitle("🎉 修改成功")
                        .setMessage("按键扫描码 $scanCode 已成功映射为：\n【$targetName】\n\n提示：修改已保存到系统配置文件。由于系统限制，您需要重启手机才能看到效果。")
                        .setPositiveButton("现在重启 (推荐)") { _, _ ->
                            RootUtils.executeCommand("reboot")
                        }
                        .setNegativeButton("稍后手动重启", null)
                        .setCancelable(false)
                        .show()
                } else {
                    AlertDialog.Builder(this)
                        .setTitle("修改失败")
                        .setMessage("无法完成映射操作。可能的原因：\n1. 未授予完整的 Root 权限\n2. 系统分区无法挂载为读写模式\n3. 找不到该按键对应的配置文件")
                        .setPositiveButton("确定", null)
                        .show()
                }
            }
        }.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        RootKeyDetector.stopDetection()
        KeyInterceptorService.isDetecting = false
    }
}
