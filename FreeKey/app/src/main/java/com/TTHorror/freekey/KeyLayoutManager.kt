package com.TTHorror.freekey

object KeyLayoutManager {

    private const val KEYLAYOUT_DIR = "/system/usr/keylayout/"

    fun getLayoutFiles(): List<String> {
        val output = RootUtils.executeCommand("ls $KEYLAYOUT_DIR")
        return output.lines().filter { it.endsWith(".kl") }
    }

    fun remapKey(scanCode: Int, newKeyCodeName: String): Boolean {
        val files = getLayoutFiles()
        var anySuccess = false
        
        if (RootUtils.mountSystemRW()) {
            for (fileName in files) {
                val filePath = KEYLAYOUT_DIR + fileName
                if (modifyFile(filePath, scanCode, newKeyCodeName)) {
                    anySuccess = true
                }
            }
            RootUtils.mountSystemRO()
        }
        
        return anySuccess
    }

    private fun modifyFile(path: String, scanCode: Int, newKeyCodeName: String): Boolean {
        val content = RootUtils.executeCommand("cat $path")
        val lines = content.lines().toMutableList()
        var modified = false
        
        for (i in lines.indices) {
            val line = lines[i].trim()
            // Match "key <scancode> <anything>"
            // Regular expression to be safe: ^key\s+<scancode>\s+.*
            if (line.matches(Regex("^key\\s+$scanCode\\s+.*"))) {
                // Keep flags if any (like WAKE)
                val parts = line.split(Regex("\\s+"))
                val flags = if (parts.size > 3) parts.subList(3, parts.size).joinToString(" ") else ""
                lines[i] = "key $scanCode $newKeyCodeName $flags".trim()
                modified = true
            }
        }
        
        if (modified) {
            return RootUtils.writeFile(path, lines.joinToString("\n"))
        }
        
        // If not found in this file, we don't necessarily want to add it to EVERY file.
        // Usually, Generic.kl is the place to add if not found elsewhere.
        if (path.endsWith("Generic.kl")) {
            lines.add("key $scanCode $newKeyCodeName")
            return RootUtils.writeFile(path, lines.joinToString("\n"))
        }
        
        return false
    }
}
