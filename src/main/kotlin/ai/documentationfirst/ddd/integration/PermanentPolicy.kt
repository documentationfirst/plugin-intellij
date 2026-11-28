package ai.documentationfirst.ddd.integration

import java.io.File
import java.nio.file.Files

object PermanentPolicy {
    fun allows(root: File, file: File, origin: DocumentOrigin = DocumentOrigin.PROJECT): Boolean = try {
        val context = File(root, ".ai_context").canonicalFile.toPath()
        val parent = file.canonicalFile.parentFile.toPath()
        context.startsWith(root.canonicalFile.toPath()) && !Files.isSymbolicLink(File(root, ".ai_context").toPath()) && origin == DocumentOrigin.PROJECT && file.isFile && file.extension == "md" &&
            !Files.isSymbolicLink(file.toPath()) && parent.startsWith(context) &&
            listOf("skills", "tasks/done", "tasks/specification", "tasks/technical").any {
                val directory = File(root, ".ai_context/$it").canonicalFile.toPath()
                directory.startsWith(context) && parent == directory
            }
    } catch (_: Exception) { false }
}
