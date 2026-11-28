package ai.documentationfirst.ddd.integration

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import java.io.File
import java.security.MessageDigest

data class MarkdownTask(val text: String, val done: Boolean, val offset: Int, val snapshot: String)

object IntegrationModel {
    val mapper = ObjectMapper()
    fun read(root: File): ObjectNode {
        val file = File(root, ".ai_context/dev-context.json")
        if (!file.exists()) return mapper.createObjectNode()
        return mapper.readTree(file) as? ObjectNode ?: error("dev-context.json must contain an object")
    }
    fun write(root: File, state: ObjectNode) {
        val file = projectFile(root, ".ai_context/dev-context.json")
        file.parentFile.mkdirs()
        file.writeText(mapper.writerWithDefaultPrettyPrinter().writeValueAsString(state) + "\n")
    }
    fun active(state: JsonNode): Boolean = state.path("sddProvider").asText() in listOf("speckit", "generic")
    fun projectFile(root: File, relative: String): File {
        require(relative.isNotBlank() && !File(relative).isAbsolute) { "Choose a project-relative path." }
        val base = root.canonicalFile.toPath()
        val file = File(root, relative).canonicalFile
        require(file.toPath().startsWith(base)) { "The selected path leaves the project." }
        return file
    }
    fun relative(root: File, file: File): String {
        val relative = root.canonicalFile.toPath().relativize(file.canonicalFile.toPath()).toString().replace('\\', '/')
        projectFile(root, relative)
        return relative
    }
    fun digest(text: String): String = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    fun tasks(text: String): List<MarkdownTask> {
        val result = mutableListOf<MarkdownTask>()
        var fence = ' '; var fenceLength = 0; var offset = 0
        val snapshot = digest(text)
        for (line in text.split(Regex("(?<=\\n)"))) {
            val marker = Regex("^\\s*([\\x60]{3,}|~{3,})(.*?)[\\r\\n]*$").find(line)
            if (marker != null) {
                val run = marker.groupValues[1]
                if (fence == ' ') { fence = run[0]; fenceLength = run.length }
                else if (run[0] == fence && run.length >= fenceLength && marker.groupValues[2].isBlank()) fence = ' '
            } else if (fence == ' ') {
                val m = Regex("^(\\s*(?:[-+*]|\\d+[.)])\\s+\\[)([ xX])\\]\\s+(.*)").find(line)
                if (m != null) result.add(MarkdownTask(m.groupValues[3].trim(), m.groupValues[2] != " ", offset + m.groupValues[1].length, snapshot))
            }
            offset += line.length
        }
        return result
    }
    fun changeTask(text: String, task: MarkdownTask, done: Boolean): String {
        require(digest(text) == task.snapshot && tasks(text).any { it.offset == task.offset }) { "Tasks changed. Refresh and try again." }
        return text.replaceRange(task.offset, task.offset + 1, if (done) "x" else " ")
    }
    fun pointer(root: File) {
        val state = read(root)
        if (!active(state)) return
        val file = projectFile(root, ".ai_context/tasks/specification/README.md")
        val marker = "<!-- ddd:sdd-pointer -->"
        if (file.exists() && !file.readText().startsWith(marker)) return
        file.parentFile.mkdirs()
        val spec = state.path("specPath").asText("")
        val link = if (spec.isBlank()) "No current spec selected." else
            "[Current spec](" + file.parentFile.toPath().relativize(projectFile(root, spec).toPath()).toString().replace('\\', '/') + ")"
        file.writeText("$marker\n# SDD specification\n\n$link\n\nRead SDD artifacts in place. Do not copy them into .ai_context. The SDD constitution owns project principles; CONTRACT.md governs agent interaction.\n")
    }
    fun preserve(previous: ObjectNode, next: ObjectNode): ObjectNode {
        previous.fields().forEachRemaining { (key, value) ->
            if (!next.has(key) && key !in listOf("specPath", "tasksPath", "task", "title", "description", "todos", "startedAt")) next.set<JsonNode>(key, value)
        }
        if (active(previous)) {
            next.putNull("specPath"); next.putNull("tasksPath")
            (next.path("task") as? ObjectNode)?.remove("todos")
        }
        return next
    }
    fun reportPath(root: File, specPath: String): File {
        val spec = projectFile(root, specPath)
        val raw = if (spec.name == "spec.md") spec.parentFile.name else spec.nameWithoutExtension
        val slug = raw.lowercase().replace(Regex("[^a-z0-9-]+"), "-").trim('-').ifBlank { "feature" }
        return projectFile(root, ".ai_context/tasks/done/done-$slug.md")
    }
}
