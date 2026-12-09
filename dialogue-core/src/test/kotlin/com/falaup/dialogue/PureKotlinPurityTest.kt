package com.falaup.dialogue

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PureKotlinPurityTest {

    @Test
    fun `dialogue-core main sources contain zero Android, network, org_json, AI, or system-clock dependencies`() {
        val srcDir = listOf(
            File("src/main/kotlin"),
            File("dialogue-core/src/main/kotlin")
        ).firstOrNull { it.isDirectory }
            ?: error("Could not locate dialogue-core/src/main/kotlin from ${File(".").absolutePath}")

        val forbidden = listOf(
            "import android.",
            "import androidx.",
            "import org.json.",
            "import retrofit",
            "import okhttp",
            "import com.google.firebase",
            "import java.net.",
            "System.currentTimeMillis",
            "System.nanoTime",
            "gemini",
            "openai"
        )

        val violations = ArrayList<String>()
        val files = srcDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue("Expected Kotlin source files in $srcDir", files.isNotEmpty())

        for (file in files) {
            val lines = file.readLines()
            lines.forEachIndexed { idx, line ->
                val lower = line.lowercase()
                for (token in forbidden) {
                    if (lower.contains(token.lowercase())) {
                        violations.add("${file.name}:${idx + 1} contains forbidden '$token': ${line.trim()}")
                    }
                }
            }
        }
        assertTrue("Purity violations found:\n${violations.joinToString("\n")}", violations.isEmpty())
    }
}
