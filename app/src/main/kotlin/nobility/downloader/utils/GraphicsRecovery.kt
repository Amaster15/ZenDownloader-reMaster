package nobility.downloader.utils

import java.io.File

/** Runs before any Compose/Skiko initialization, including the asset updater. */
object GraphicsRecovery {
    @JvmStatic
    fun isNvidiaRenderingCrash(header: String): Boolean =
        header.contains("# A fatal error has been detected by the Java Runtime Environment") &&
            Regex("Command Line: [^\\r\\n]*ZenDownloader[^\\r\\n]*\\.jar").containsMatchIn(header) &&
            Regex("# C  \\[libnvidia-glcore\\.so[^\\r\\n]*").containsMatchIn(header) &&
            header.contains("org.jetbrains.skiko.redrawer.LinuxOpenGLRedrawer")

    @JvmStatic
    fun configure() {
        if (!System.getProperty("os.name").startsWith("Linux", ignoreCase = true)) return
        // Respect deliberate overrides, including requests to retry hardware rendering.
        if (!System.getProperty("skiko.renderApi").isNullOrBlank() ||
            !System.getenv("SKIKO_RENDER_API").isNullOrBlank()) return
        val marker = File(System.getProperty("user.home"), ".zen_database/software-rendering")
        val recovered = marker.isFile || crashDirectories().any { directory ->
            directory.listFiles { f -> f.isFile && f.name.matches(Regex("hs_err_pid\\d+\\.log")) }
                ?.any { file ->
                    runCatching {
                        file.reader().use { reader ->
                            val buffer = CharArray(32768)
                            val count = reader.read(buffer)
                            count > 0 && isNvidiaRenderingCrash(String(buffer, 0, count))
                        }
                    }.getOrDefault(false)
                } == true
        }
        if (!recovered) return
        System.setProperty("skiko.renderApi", "SOFTWARE")
        runCatching {
            marker.parentFile.mkdirs()
            marker.writeText("Software rendering enabled after a Zen NVIDIA OpenGL crash.\n")
        }.onFailure { System.err.println("Could not save graphics recovery preference: ${it.message}") }
        println("Graphics recovery: using software rendering after an NVIDIA OpenGL crash.")
    }

    private fun crashDirectories(): List<File> {
        val directories = mutableListOf(File(System.getProperty("user.dir")))
        runCatching {
            val jar = File(GraphicsRecovery::class.java.protectionDomain.codeSource.location.toURI())
            directories += jar.parentFile
            if (jar.parentFile.name == "app") directories += jar.parentFile.parentFile
        }
        return directories.distinct()
    }
}
