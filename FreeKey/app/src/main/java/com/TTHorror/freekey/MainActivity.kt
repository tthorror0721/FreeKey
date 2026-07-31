package com.TTHorror.freekey

import android.os.Bundle
import android.view.KeyEvent
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog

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

        detectButton.setOnClickListener {
            statusText.text = "请按下要检测的按键..."
            detectButton.isEnabled = false
            rootDetectButton.isEnabled = false
        }

        rootDetectButton.setOnClickListener {
            statusText.text = "深度检测中... 请按下任意实体按键"
            detectButton.isEnabled = false
            rootDetectButton.isEnabled = false
            
            RootKeyDetector.startDetection(object : RootKeyDetector.OnKeyDetectedListener {
                override fun onKeyDetected(scanCode: Int) {
                    runOnUiThread {
                        lastScanCode = scanCode
                        statusText.text = "深度检测到按键:\nScanCode: $lastScanCode\n(此方式无法检测 KeyCode 名)"
                        detectButton.isEnabled = true
                        rootDetectButton.isEnabled = true
                    }
                }
            })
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
        
        checkRoot()
    }

    private fun checkRoot() {
        Thread {
            val available = RootUtils.isRootAvailable()
            runOnUiThread {
                if (!available) {
                    statusText.text = "错误: 未获取 Root 权限"
                    AlertDialog.Builder(this)
                        .setTitle("权限请求")
                        .setMessage("未检测到 Root 权限。本软件需要 Root 权限来修改系统按键映射文件，请在权限管理软件（如 Magisk/SuperSU）中授予权限后重试。")
                        .setPositiveButton("确定", null)
                        .setCancelable(false)
                        .show()
                } else {
                    // Root available, we could show a dialog, but maybe a small status update is enough.
                    // To follow the user's request strictly:
                    AlertDialog.Builder(this)
                        .setTitle("环境检查")
                        .setMessage("Root 权限已就绪，您可以开始修改按键了。")
                        .setPositiveButton("开启探索", null)
                        .show()
                }
            }
        }.start()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (!detectButton.isEnabled && event != null) {
            lastKeyCode = keyCode
            lastScanCode = event.scanCode
            val keyName = KeyEvent.keyCodeToString(keyCode)
            statusText.text = "检测到按键:\nName: $keyName\nKeyCode: $keyCode\nScanCode: $lastScanCode"
            detectButton.isEnabled = true
            rootDetectButton.isEnabled = true
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun showRemapDialog() {
        val keyMappings = listOf(
            "HOME" to "主页 (Home)",
            "BACK" to "返回 (Back)",
            "APP_SWITCH" to "多任务 (Recents)",
            "MENU" to "菜单 (Menu)",
            "POWER" to "电源 (Power)",
            "VOLUME_UP" to "音量 +",
            "VOLUME_DOWN" to "音量 -",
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
                
                // 增加确认步骤
                AlertDialog.Builder(this)
                    .setTitle("确认修改")
                    .setMessage("您确定要将按键扫描码 $lastScanCode 映射为：\n【${selectedMapping.second}】吗？\n\n此操作需要修改系统分区文件。")
                    .setPositiveButton("确定") { _, _ ->
                        remapKey(lastScanCode, selectedMapping.first, selectedMapping.second)
                    }
                    .setNegativeButton("返回", null)
                    .show()
            }
            .setNegativeButton("取消", null)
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
    }
}
