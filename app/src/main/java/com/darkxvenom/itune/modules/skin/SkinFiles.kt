// unpacks a skin archive's safe visual, font, shader, audio script, and game asset files into the module's folder

package com.darkxvenom.itune.modules.skin

import com.darkxvenom.itune.modules.security.ModuleSanitizer
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream

internal object SkinFiles {

    private val PictureKinds = setOf("png", "jpg", "jpeg", "webp", "gif")
    private val FontKinds = setOf("ttf", "otf")
    private val ShaderKinds = setOf("agsl", "sksl")
    private val AudioKinds = setOf("eel")
    val SurfaceAssetKinds = setOf("wad", "pk3", "wl6", "wl1", "pak", "rom", "gb", "gbc", "gba", "nes", "sfc", "smc", "ch8", "dat", "bin")
    private val MediaKinds = setOf("mp4", "webm")
    private val Allowed = PictureKinds + FontKinds + ShaderKinds + AudioKinds + SurfaceAssetKinds + MediaKinds

    private const val MaxFiles = 250
    private const val MaxFileBytes = 24L * 1024 * 1024
    private const val MaxTotalBytes = 64L * 1024 * 1024

    fun folderFor(root: File, moduleId: String): File = File(root, ModuleSanitizer.safeSegment(moduleId))

    fun unpackFromFolder(sourceDir: File, filesRoot: File, moduleId: String): File {
        val target = folderFor(filesRoot, moduleId)
        target.deleteRecursively()
        target.mkdirs()
        if (!sourceDir.isDirectory) return target

        val rootPath = target.canonicalPath + File.separator
        var count = 0
        var total = 0L

        sourceDir.walkTopDown().forEach { src ->
            if (!src.isFile || count >= MaxFiles || total >= MaxTotalBytes) return@forEach
            val rel = src.relativeTo(sourceDir).path.replace('\\', '/')
            if (isSkipped(rel)) return@forEach
            val ext = rel.substringAfterLast('.', "").lowercase()
            if (ext !in Allowed) return@forEach
            val len = src.length()
            if (len <= 0L || len > MaxFileBytes || total + len > MaxTotalBytes) return@forEach
            val out = File(target, rel)
            val resolved = runCatching { out.canonicalPath }.getOrNull() ?: return@forEach
            if (!resolved.startsWith(rootPath)) return@forEach
            out.parentFile?.mkdirs()
            src.copyTo(out, overwrite = true)
            count++
            total += len
        }
        return target
    }

    fun unpack(zipBytes: ByteArray, filesRoot: File, moduleId: String): File {
        val folder = folderFor(filesRoot, moduleId)
        folder.deleteRecursively()
        folder.mkdirs()
        val prefix = commonRoot(zipBytes)
        val rootPath = folder.canonicalPath + File.separator
        var count = 0
        var total = 0L
        val buffer = ByteArray(16 * 1024)

        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
            while (count < MaxFiles && total < MaxTotalBytes) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) {
                    zip.closeEntry()
                    continue
                }
                val rel = entry.name.replace('\\', '/').removePrefix(prefix)
                if (isSkipped(rel) || rel.isEmpty()) {
                    zip.closeEntry()
                    continue
                }
                val ext = rel.substringAfterLast('.', "").lowercase()
                if (ext !in Allowed) {
                    zip.closeEntry()
                    continue
                }
                val out = File(folder, rel)
                val resolved = runCatching { out.canonicalPath }.getOrNull()
                if (resolved == null || !resolved.startsWith(rootPath)) {
                    zip.closeEntry()
                    continue
                }
                out.parentFile?.mkdirs()
                var written = 0L
                val ok = out.outputStream().use { stream ->
                    while (true) {
                        val n = zip.read(buffer)
                        if (n < 0) return@use true
                        written += n
                        if (written > MaxFileBytes || total + written > MaxTotalBytes) return@use false
                        stream.write(buffer, 0, n)
                    }
                    @Suppress("UNREACHABLE_CODE")
                    false
                }
                if (!ok) {
                    out.delete()
                } else {
                    total += written
                    count++
                }
                zip.closeEntry()
            }
        }
        return folder
    }

    private fun isSkipped(rel: String): Boolean {
        if (rel.startsWith("__MACOSX/") || "/__MACOSX/" in rel) return true
        val fileName = rel.substringAfterLast('/')
        return fileName.startsWith("._")
    }

    private fun commonRoot(zipBytes: ByteArray): String {
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.replace('\\', '/')
                if (!entry.isDirectory && !isSkipped(name) && name.substringAfterLast('/').equals("manifest.json", ignoreCase = true)) {
                    val idx = name.lastIndexOf('/')
                    return if (idx >= 0) name.substring(0, idx + 1) else ""
                }
                zip.closeEntry()
            }
        }
        return ""
    }
}
