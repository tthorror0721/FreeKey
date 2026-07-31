package com.TTHorror.freekey

import java.io.DataOutputStream
import java.util.Scanner

object RootKeyDetector {

    interface OnKeyDetectedListener {
        fun onKeyDetected(scanCode: Int)
    }

    private var process: Process? = null

    fun startDetection(listener: OnKeyDetectedListener) {
        Thread {
            try {
                process = Runtime.getRuntime().exec("su")
                val os = DataOutputStream(process!!.outputStream)
                // getevent -q: quiet mode
                // -l: use names (we might prefer hex for scan codes)
                // -c 1: read one event (not always available on all Android versions)
                // Let's use getevent and parse it
                os.writeBytes("getevent\n")
                os.flush()

                val scanner = Scanner(process!!.inputStream)
                while (scanner.hasNextLine()) {
                    val line = scanner.nextLine()
                    // Format: /dev/input/eventX: type code value
                    // Example: /dev/input/event2: 0001 0074 00000001
                    val parts = line.split(Regex("\\s+"))
                    if (parts.size >= 4) {
                        val type = parts[1]
                        val code = parts[2]
                        val value = parts[3]
                        
                        if (type == "0001" && value == "00000001") { // EV_KEY and Key Down
                            val scanCode = code.toInt(16)
                            listener.onKeyDetected(scanCode)
                            // Keep detecting or stop? Let's stop after one.
                            stopDetection()
                            break
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    fun stopDetection() {
        process?.destroy()
        process = null
    }
}
