package ai.documentationfirst.ddd.integration

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption

object SddReports {
    fun create(root: File, spec: File): File {
        val state = IntegrationModel.read(root)
        require(SddDocuments.isSpec(root, state, spec)) { "Choose an SDD specification, not another artifact." }
        val specPath = IntegrationModel.relative(root, spec)
        val file = IntegrationModel.reportPath(root, specPath)
        val permanent = File(file.parentFile, "permanent-" + file.name)
        val target = if (permanent.exists()) permanent else file
        if (!target.exists()) {
            target.parentFile.mkdirs()
            val link = target.parentFile.toPath().relativize(spec.canonicalFile.toPath()).toString().replace('\\', '/')
            val content = "# Done — " + file.nameWithoutExtension.removePrefix("done-") +
                "\n\n[Spec: $specPath]($link)\n\n## Changes\n\n## Verification\n\n## Remaining\n"
            Files.writeString(target.toPath(), content, StandardOpenOption.CREATE_NEW)
        }
        return target
    }
}
