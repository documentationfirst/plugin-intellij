package ai.documentationfirst.ddd.integration

import com.fasterxml.jackson.databind.node.ObjectNode
import java.io.File
import java.nio.file.Files

enum class DocumentOrigin { PROJECT, SDD, CONTRACT }
enum class DocumentRole { SECTION, DIRECTORY, SPEC, PLAN, TASKS, DOCUMENT, ACTION, STATUS }
data class DocumentLink(
    val label: String,
    val file: File? = null,
    val origin: DocumentOrigin = DocumentOrigin.PROJECT,
    val action: String? = null,
    val role: DocumentRole = when {
        action != null -> DocumentRole.ACTION
        file?.isDirectory == true -> DocumentRole.DIRECTORY
        file != null -> DocumentRole.DOCUMENT
        else -> DocumentRole.STATUS
    }
) {
    val id: String get() = "${origin.name}:${role.name}:${file?.absolutePath ?: action ?: label}"
    override fun toString() = label
}
data class DocumentSection(val title: String, val nodes: List<DocumentLink>)
interface SectionProvider { fun section(root: File, state: ObjectNode): DocumentSection? }

data class SddAdapter(val name: String, val root: String, val constitution: String?, val artifacts: Map<String, String>) {
    companion object {
        fun parse(text: String): SddAdapter {
            val data = XdContract.yaml(text) as? Map<*, *> ?: error("Invalid SDD adapter")
            fun value(key: String) = (data[key] as? String)?.takeIf { it.isNotBlank() } ?: error("Missing adapter $key")
            val artifacts = (data["artifacts"] as? Map<*, *>)?.entries?.associate {
                (it.key as? String ?: error("Invalid artifact role")) to (it.value as? String ?: error("Invalid artifact path"))
            } ?: error("Missing adapter artifacts")
            require(artifacts.keys.containsAll(listOf("spec", "tasks"))) { "Adapter must declare spec and tasks" }
            (listOf(value("root")) + listOfNotNull(data["constitution"] as? String) + artifacts.values).forEach {
                require(it.isNotBlank() && !File(it).isAbsolute && ".." !in it.replace('\\', '/').split('/')) { "Adapter paths must stay within the project" }
            }
            return SddAdapter(value("name"), value("root"), data["constitution"] as? String, artifacts)
        }
        fun speckit(): SddAdapter = parse(SddAdapter::class.java.getResourceAsStream("/contracts/speckit.yaml")!!.bufferedReader().use { it.readText() })
    }
}

object SddDocuments {
    fun isSpec(root: File, state: ObjectNode, file: File, adapter: SddAdapter? = null): Boolean {
        if (!IntegrationModel.active(state) || !file.isFile || Files.isSymbolicLink(file.toPath())) return false
        val relative = IntegrationModel.relative(root, file)
        if (relative.startsWith(".ai_context/")) return false
        if (state.path("sddProvider").asText() == "generic") return relative == state.path("specPath").asText()
        val descriptor = adapter ?: SddAdapter.speckit()
        val base = IntegrationModel.projectFile(root, state.path("sddRoot").asText(descriptor.root))
        val inside = base.toPath().relativize(file.canonicalFile.toPath()).toString().replace('\\', '/')
        return !inside.startsWith("../") && (inside == descriptor.artifacts.getValue("spec") || inside.endsWith("/" + descriptor.artifacts.getValue("spec")))
    }
    fun suggestedTasks(root: File, state: ObjectNode, spec: File, adapter: SddAdapter? = null): File? {
        if (state.path("sddProvider").asText() != "speckit") return null
        val candidate = File(spec.parentFile, (adapter ?: SddAdapter.speckit()).artifacts.getValue("tasks"))
        IntegrationModel.relative(root, candidate)
        return candidate.takeIf { it.isFile }
    }
    fun link(root: File, state: ObjectNode, file: File, label: String = file.name, adapter: SddAdapter? = null): DocumentLink {
        val descriptor = if (state.path("sddProvider").asText() == "speckit") adapter ?: SddAdapter.speckit() else null
        val normalized = file.path.replace('\\', '/')
        val role = when {
            file.isDirectory -> DocumentRole.DIRECTORY
            isSpec(root, state, file, descriptor) -> DocumentRole.SPEC
            descriptor?.artifacts?.get("plan")?.let { normalized.endsWith("/$it") } == true -> DocumentRole.PLAN
            descriptor?.artifacts?.get("tasks")?.let { normalized.endsWith("/$it") } == true -> DocumentRole.TASKS
            else -> DocumentRole.DOCUMENT
        }
        return DocumentLink(label, file, DocumentOrigin.SDD, role = role)
    }
}

/** Fixed reference links are rendered between the document tree and the context panel. */
fun rootDocumentLinks(root: File): List<DocumentLink> =
    listOf("CONTRACT.md" to "Contract", "CONTEXT.md" to "Context", "vision.md" to "Vision", "README.md" to "Guide").mapNotNull { (name, label) ->
        val file = IntegrationModel.projectFile(root, ".ai_context/$name")
        if (file.isFile) DocumentLink(label, file) else null
    }

class ProjectSection : SectionProvider {
    override fun section(root: File, state: ObjectNode): DocumentSection {
        val nodes = mutableListOf<DocumentLink>()
        for (name in listOf("tasks", "steps", "skills")) {
            val dir = IntegrationModel.projectFile(root, ".ai_context/$name")
            if (dir.isDirectory) nodes.add(DocumentLink(name, dir))
        }
        nodes.add(DocumentLink("Configure SDD input", action = "configure"))
        return DocumentSection("Project", nodes)
    }
}
class SddSection(private val descriptor: SddAdapter? = null) : SectionProvider {
    override fun section(root: File, state: ObjectNode): DocumentSection? {
        if (!IntegrationModel.active(state)) return null
        val adapter = if (state.path("sddProvider").asText() == "speckit") descriptor ?: SddAdapter.speckit() else null
        val nodes = mutableListOf<DocumentLink>()
        val path = state.path("specPath").asText("")
        val spec = path.takeIf { it.isNotBlank() }?.let { IntegrationModel.projectFile(root, it) }
        nodes.add(if (spec?.isFile == true) SddDocuments.link(root, state, spec, "📋 Current spec → $path", adapter) else
            DocumentLink(if (path.isNotEmpty()) "Current spec missing — select another" else if (adapter != null) "⏳ Waiting for /speckit-specify" else "No current spec selected", origin = DocumentOrigin.SDD))
        nodes.add(DocumentLink("Select current spec / tasks", origin = DocumentOrigin.SDD, action = "select"))
        val folder = state.path("sddRoot").asText(adapter?.root ?: "")
        if (folder.isNotBlank()) {
            val file = IntegrationModel.projectFile(root, folder)
            if (file.isDirectory) nodes.add(SddDocuments.link(root, state, file, adapter = adapter))
        }
        adapter?.constitution?.let {
            val file = IntegrationModel.projectFile(root, it)
            if (file.isFile) nodes.add(DocumentLink("Constitution", file, DocumentOrigin.SDD))
        }
        return DocumentSection("SDD — " + (adapter?.name ?: state.path("sddName").asText("Markdown")), nodes)
    }
}
class ContractSection : SectionProvider {
    override fun section(root: File, state: ObjectNode): DocumentSection {
        val contract = IntegrationModel.projectFile(root, "api/x-md-openapi.yaml")
        return DocumentSection("Application contract", listOf(
            DocumentLink(if (contract.isFile) contract.name else "No contract imported", contract.takeIf { it.isFile }, DocumentOrigin.CONTRACT),
            DocumentLink("Import contract", origin = DocumentOrigin.CONTRACT, action = "import"),
            DocumentLink("Export contract", origin = DocumentOrigin.CONTRACT, action = if (contract.isFile) "export" else null)
        ))
    }
}

/** Project folders remain available even when the integration state cannot be read. */
fun documentSections(root: File): List<DocumentSection> {
    val sections = mutableListOf(ProjectSection().section(root, IntegrationModel.mapper.createObjectNode()))
    val state = try { IntegrationModel.read(root) } catch (_: Exception) {
        sections.add(DocumentSection("Context", listOf(DocumentLink("Cannot read context — open dev-context.json", File(root, ".ai_context/dev-context.json")))))
        null
    }
    if (state != null) {
        try { SddSection().section(root, state)?.let { sections.add(it) } }
        catch (e: Exception) { sections.add(DocumentSection("SDD", listOf(DocumentLink("Configuration error: " + e.message)))) }
    }
    sections.add(ContractSection().section(root, state ?: IntegrationModel.mapper.createObjectNode()))
    return sections
}
