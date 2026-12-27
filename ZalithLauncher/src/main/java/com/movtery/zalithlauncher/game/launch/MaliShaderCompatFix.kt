/*
 * Plag Launcher
 * Adapted from Cryogenic Launcher's Mali GLSL compatibility workaround.
 * Copyright (C) 2026 RussoViller and contributors.
 * Licensed under the GNU General Public License, version 3 or later.
 */
package com.movtery.zalithlauncher.game.launch

import com.google.gson.JsonArray
import com.google.gson.JsonParser
import com.movtery.zalithlauncher.utils.logging.Logger
import java.io.File
import java.util.zip.ZipFile

/** Creates a compatibility resource pack only if the affected OIT shader is found in the client JAR. */
internal object MaliShaderCompatFix {
    private const val TAG = "MaliShaderCompatFix"
    private const val PACK_NAME = "PlagMaliShaderCompat"
    private const val PACK_ID = "file/$PACK_NAME"
    private const val SHADER_PATH = "assets/minecraft/shaders/include/oit_add_transmittance.glsl"
    private const val LOCAL = "plagOitTarget"
    private const val MAX_TARGETS = 8
    private val outerLoop = Regex(
        """for\s*\(\s*int\s+attachmentIndex\s*=\s*0\s*;\s*attachmentIndex\s*<\s*([A-Za-z_][A-Za-z0-9_]*)\s*;\s*attachmentIndex\+\+\s*\)\s*\{"""
    )
    private val targetWrite = Regex(
        """\b([A-Za-z_][A-Za-z0-9_]*)\s*\[\s*attachmentIndex\s*]\s*\[\s*i\s*]"""
    )

    private fun closingBrace(source: String, open: Int): Int {
        var depth = 0
        for (index in open until source.length) {
            when (source[index]) {
                '{' -> depth++
                '}' -> if (--depth == 0) return index
            }
        }
        return -1
    }

    private fun patch(source: String): String? {
        val loop = outerLoop.find(source) ?: return null
        val open = loop.range.last
        val close = closingBrace(source, open)
        if (close < 0) return null
        val body = source.substring(open + 1, close)
        val target = targetWrite.find(body)?.groupValues?.get(1) ?: return null
        val countMacro = loop.groupValues[1]
        val rewritten = body.replace(targetWrite) { match ->
            if (match.groupValues[1] == target) "$LOCAL[i]" else match.value
        }
        if (Regex("""\b\${Regex.escape(target)}\b""").containsMatchIn(rewritten)) return null
        val lineStart = source.lastIndexOf('\n', loop.range.first) + 1
        val indent = source.substring(lineStart, loop.range.first).takeWhile { it == ' ' || it == '\t' }
        val unrolled = (0 until MAX_TARGETS).joinToString("\n") { index ->
            "#if $countMacro > $index\n" +
                "$indent{\n" +
                "$indent    const int attachmentIndex = $index;\n" +
                "$indent    vec4 $LOCAL = vec4(0.0);\n" +
                "$indent    \${rewritten.trim()}\n" +
                "$indent    $target[$index] = $LOCAL;\n" +
                "$indent}\n" +
                "#endif"
        }
        val result = source.substring(0, loop.range.first) + "\n" + unrolled +
            "\n" + indent + source.substring(close + 1)
        if (Regex("""\b\${Regex.escape(target)}\s*\[\s*[a-z_]""").containsMatchIn(result)) return null
        return result
    }

    fun apply(gameDir: File, clientJar: File): Boolean = runCatching {
        val shader = readShader(clientJar)
        val patched = shader?.first?.let(::patch)
        if (shader == null || patched == null) {
            removeGeneratedPack(gameDir)
            return false
        }
        val packDir = File(gameDir, "resourcepacks/$PACK_NAME")
        val format = shader.second
        val meta = """{"pack":{"description":"Plag Launcher: Mali GLSL compatibility fix","min_format":$format,"max_format":$format}}"""
        writeIfChanged(File(packDir, "pack.mcmeta"), meta)
        writeIfChanged(File(packDir, SHADER_PATH), patched)
        enableInOptions(File(gameDir, "options.txt"))
        true
    }.onFailure { Logger.warning(TAG, "Mali shader compatibility fix could not be applied", it) }
        .getOrDefault(false)

    private fun readShader(clientJar: File): Pair<String, Int>? {
        if (!clientJar.isFile) return null
        return ZipFile(clientJar).use { zip ->
            val shaderEntry = zip.getEntry(SHADER_PATH) ?: return null
            val source = zip.getInputStream(shaderEntry).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val versionEntry = zip.getEntry("version.json") ?: return null
            val version = zip.getInputStream(versionEntry).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val packVersion = JsonParser.parseString(version).asJsonObject.getAsJsonObject("pack_version")
                ?: return null
            source to (packVersion.get("resource_major")?.asInt ?: return null)
        }
    }

    private fun writeIfChanged(file: File, content: String) {
        if (file.isFile && runCatching { file.readText() }.getOrNull() == content) return
        file.parentFile?.mkdirs()
        file.writeText(content)
    }

    private fun removeGeneratedPack(gameDir: File) {
        File(gameDir, "resourcepacks/$PACK_NAME").deleteRecursively()
        val options = File(gameDir, "options.txt")
        if (!options.isFile) return
        val lines = options.readLines().toMutableList()
        val index = lines.indexOfFirst { it.startsWith("resourcePacks:") }
        if (index < 0) return
        val array = runCatching { JsonParser.parseString(lines[index].substringAfter(':')).asJsonArray }.getOrNull() ?: return
        val kept = JsonArray()
        array.forEach { item -> if (!(item.isJsonPrimitive && item.asString == PACK_ID)) kept.add(item) }
        if (kept.size() != array.size()) {
            lines[index] = "resourcePacks:$kept"
            options.writeText(lines.joinToString("\n"))
        }
    }

    private fun enableInOptions(options: File) {
        val lines = if (options.isFile) options.readLines().toMutableList() else mutableListOf()
        fun readArray(key: String): Pair<Int, JsonArray> {
            val index = lines.indexOfFirst { it.startsWith("$key:") }
            if (index < 0) return -1 to JsonArray()
            val array = runCatching { JsonParser.parseString(lines[index].substringAfter(':')).asJsonArray }.getOrNull() ?: JsonArray()
            return index to array
        }
        val (packsIndex, packs) = readArray("resourcePacks")
        if (packs.none { it.isJsonPrimitive && it.asString == PACK_ID }) {
            if (packs.size() == 0) packs.add("vanilla")
            packs.add(PACK_ID)
            val line = "resourcePacks:$packs"
            if (packsIndex >= 0) lines[packsIndex] = line else lines.add(line)
        }
        val (badIndex, bad) = readArray("incompatibleResourcePacks")
        if (badIndex >= 0) {
            val kept = JsonArray()
            bad.forEach { item -> if (!(item.isJsonPrimitive && item.asString == PACK_ID)) kept.add(item) }
            if (kept.size() != bad.size()) lines[badIndex] = "incompatibleResourcePacks:$kept"
        }
        options.parentFile?.mkdirs()
        options.writeText(lines.joinToString("\n"))
    }
}
