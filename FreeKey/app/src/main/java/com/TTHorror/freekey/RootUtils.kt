package com.TTHorror.freekey

import java.io.DataOutputStream
import java.io.IOException

object RootUtils {

    fun isRootAvailable(): Boolean {
        return try {
            val process = Runtime.getRuntime().exec("su")
            val os = DataOutputStream(process.outputStream)
            os.writeBytes("exit\n")
            os.flush()
            val exitCode = process.waitFor()
            exitCode == 0
        } catch (e: Exception) {
            false
        }
    }

    fun executeCommand(command: String): String {
        var output = ""
        try {
            val process = Runtime.getRuntime().exec("su")
            val os = DataOutputStream(process.outputStream)
            os.writeBytes("$command\n")
            os.writeBytes("exit\n")
            os.flush()
            
            val inputStream = process.inputStream
            val reader = inputStream.bufferedReader()
            output = reader.readText()
            
            process.waitFor()
        } catch (e: IOException) {
            e.printStackTrace()
        } catch (e: InterruptedException) {
            e.printStackTrace()
        }
        return output
    }
    
    fun mountSystemRW(): Boolean {
        executeCommand("mount -o rw,remount /system")
        return true
    }

    fun mountSystemRO(): Boolean {
        executeCommand("mount -o ro,remount /system")
        return true
    }

    fun writeFile(path: String, content: String): Boolean {
        return try {
            val process = Runtime.getRuntime().exec("su")
            val os = DataOutputStream(process.outputStream)
            // Use cat with heredoc to write multi-line content
            os.writeBytes("cat << 'EOF_FREEKEY' > $path\n")
            os.writeBytes(content)
            os.writeBytes("\nEOF_FREEKEY\n")
            os.writeBytes("exit\n")
            os.flush()
            process.waitFor() == 0
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
