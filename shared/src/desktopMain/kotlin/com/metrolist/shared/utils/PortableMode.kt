/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.utils

import java.io.File
import java.nio.file.Path
import java.security.MessageDigest

object PortableMode {
    val directory: File? by lazy {
        portableDirectory(
            appImage = System.getenv("APPIMAGE"),
            launcher =
                System.getProperty("jpackage.app-path") ?: ProcessHandle
                    .current()
                    .info()
                    .command()
                    .orElse(null),
        )
    }

    val id: String? by lazy {
        directory?.let { root ->
            MessageDigest.getInstance("SHA-256").digest(root.path.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        }
    }

    fun rebase(path: String): String {
        val root = directory ?: return path
        val file = File(path)
        if (!file.isAbsolute) return path
        val names = runCatching { file.toPath() }.getOrNull()?.map(Path::toString) ?: return path
        val index = names.indices.lastOrNull { it + 1 < names.size && names[it] == root.name && names[it + 1] in homes } ?: return path
        return names.drop(index + 1).fold(root) { parent, name -> File(parent, name) }.path
    }

    private val homes = setOf("data", "cache", "state", "config")
}

private fun portableDirectory(
    appImage: String?,
    launcher: String?,
): File? {
    val app = (appImage?.takeIf(String::isNotBlank) ?: launcher?.takeIf(String::isNotBlank))?.let { File(it).absoluteFile } ?: return null
    val bundle = generateSequence(app) { it.parentFile }.firstOrNull { it.extension == "app" } ?: app
    val directory = bundle.parentFile ?: return null
    return File(directory, ".metrolist").takeIf { File(directory, "portable.txt").isFile }
}
