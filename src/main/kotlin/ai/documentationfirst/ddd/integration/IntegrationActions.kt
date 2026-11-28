package ai.documentationfirst.ddd.integration

import ai.documentationfirst.ddd.toolwindow.DddToolWindowFactory
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import com.intellij.openapi.actionSystem.*
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.fileChooser.*
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogBuilder
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.ui.components.JBList
import com.intellij.ui.components.JBScrollPane
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.swing.ListSelectionModel

object IntegrationActions {
    fun run(project: Project, action: () -> Unit) {
        try { action() } catch (e: Exception) { Messages.showErrorDialog(project, e.message ?: e.toString(), "Documentation First") }
        project.basePath?.let { LocalFileSystem.getInstance().refreshAndFindFileByIoFile(File(it))?.refresh(true, true) }
        DddToolWindowFactory.refresh(project)
    }
    private fun choose(project: Project, title: String, folder: Boolean = false, initial: File? = null): File? {
        val descriptor = if (folder) FileChooserDescriptorFactory.createSingleFolderDescriptor() else FileChooserDescriptorFactory.createSingleFileDescriptor()
        descriptor.title = title
        val file = FileChooser.chooseFile(descriptor, project, initial?.let { LocalFileSystem.getInstance().refreshAndFindFileByIoFile(it) }) ?: return null
        return File(file.path)
    }
    fun configure(project: Project) {
        val root = File(project.basePath ?: return)
        require(File(root, ".ai_context").exists()) { "Initialize the DDD context first." }
        val state = IntegrationModel.read(root)
        val labels = arrayOf("spec-kit" + if (File(root, ".specify").exists()) " — detected" else "", "Other SDD — choose Markdown files", "DDD standalone")
        val choices = JBList(labels.toList()).apply { selectedIndex = 0 }
        val dialog = DialogBuilder(project).apply {
            setTitle("Configure SDD input"); setCenterPanel(JBScrollPane(choices)); addOkAction(); addCancelAction()
        }
        if (!dialog.showAndGet()) return
        val choice = choices.selectedIndex
        if (choice < 0) return
        var folder: String? = null
        var name = "spec-kit"
        if (choice == 0) {
            val adapter = SddAdapter.speckit()
            folder = adapter.root
            name = adapter.name
        } else if (choice == 1) {
            folder = IntegrationModel.relative(root, choose(project, "Choose SDD Markdown folder", true, root) ?: return)
            name = Messages.showInputDialog(project, "SDD tool name", "Configure SDD", null, "Markdown", null) ?: return
        }
        folder?.let { IntegrationModel.projectFile(root, it) }
        if (!IntegrationModel.active(state) && choice != 2) state.set<JsonNode>("standaloneTodos", state.path("task").path("todos").takeUnless { it.isMissingNode } ?: IntegrationModel.mapper.createArrayNode())
        state.put("sddProvider", listOf("speckit", "generic", "none")[choice])
        state.put("sddRoot", folder); state.put("sddName", name); state.putNull("specPath"); state.putNull("tasksPath")
        val task = state.path("task") as? ObjectNode ?: state.putObject("task")
        if (IntegrationModel.active(state)) task.remove("todos")
        else task.set<JsonNode>("todos", state.path("standaloneTodos").takeUnless { it.isMissingNode } ?: IntegrationModel.mapper.createArrayNode())
        IntegrationModel.write(root, state); IntegrationModel.pointer(root)
        if (IntegrationModel.active(state)) selectFiles(project)
    }
    fun selectFiles(project: Project) {
        val root = File(project.basePath ?: return)
        val state = IntegrationModel.read(root)
        if (!IntegrationModel.active(state)) { configure(project); return }
        val initial = state.path("sddRoot").asText("").takeIf { it.isNotBlank() }?.let { IntegrationModel.projectFile(root, it) }
        val spec = choose(project, "Select current SDD specification (.md)", initial = initial) ?: return
        val specPath = IntegrationModel.relative(root, spec)
        require(spec.extension == "md" && !specPath.startsWith(".ai_context/")) { "Choose an original SDD Markdown file outside .ai_context." }
        require(state.path("sddProvider").asText() != "speckit" || SddDocuments.isSpec(root, state, spec)) { "Choose a specification declared by the SDD adapter." }
        val suggested = SddDocuments.suggestedTasks(root, state, spec)
        val options = JBList(listOfNotNull(suggested?.let { "Use " + IntegrationModel.relative(root, it) }, "Choose tasks Markdown", "No tasks file")).apply { selectedIndex = 0 }
        val dialog = DialogBuilder(project).apply {
            setTitle("SDD task list"); setCenterPanel(JBScrollPane(options)); addOkAction(); addCancelAction()
        }
        if (!dialog.showAndGet()) return
        val choice = options.selectedValue ?: return
        var tasksPath: String? = if (suggested != null && choice.startsWith("Use ")) IntegrationModel.relative(root, suggested) else null
        if (choice == "Choose tasks Markdown") {
            val tasks = choose(project, "Select tasks Markdown", initial = spec.parentFile) ?: return
            tasksPath = IntegrationModel.relative(root, tasks)
            require(tasks.extension == "md" && !tasksPath.startsWith(".ai_context/")) { "Choose the original SDD tasks Markdown outside .ai_context." }
        }
        state.put("specPath", specPath); state.put("tasksPath", tasksPath)
        IntegrationModel.write(root, state); IntegrationModel.pointer(root)
    }
    fun createDone(project: Project, spec: File) {
        val root = File(project.basePath ?: return)
        open(project, SddReports.create(root, spec))
    }
    fun retainReports(project: Project): Boolean {
        val root = File(project.basePath ?: return false)
        val state = IntegrationModel.read(root)
        val dir = IntegrationModel.projectFile(root, ".ai_context/tasks/done")
        val reports = dir.listFiles()?.filter { it.isFile && !Files.isSymbolicLink(it.toPath()) && it.extension == "md" && !it.name.startsWith("permanent-") } ?: emptyList()
        if (reports.isEmpty()) return true
        val list = JBList(reports.map { it.name }).apply {
            selectionMode = ListSelectionModel.MULTIPLE_INTERVAL_SELECTION
            if (IntegrationModel.active(state)) setSelectionInterval(0, reports.lastIndex)
        }
        val dialog = DialogBuilder(project).apply {
            setTitle("Keep done reports — select to mark permanent before reset")
            setCenterPanel(JBScrollPane(list)); addOkAction(); addCancelAction()
        }
        if (!dialog.showAndGet()) return false
        val selected = list.selectedIndices.map { reports[it] }
        selected.forEach { require(!File(dir, "permanent-" + it.name).exists()) { "A permanent report already exists: " + it.name } }
        selected.forEach { Files.move(it.toPath(), File(dir, "permanent-" + it.name).toPath()) }
        return true
    }
    fun toggle(project: Project, path: String, task: MarkdownTask, done: Boolean) {
        run(project) {
            val root = File(project.basePath ?: return@run)
            val state = IntegrationModel.read(root)
            require(IntegrationModel.active(state) && state.path("tasksPath").asText() == path) { "Refresh the task list first." }
            val file = IntegrationModel.projectFile(root, path)
            val vf = LocalFileSystem.getInstance().refreshAndFindFileByIoFile(file) ?: error("Tasks file missing")
            val document = FileDocumentManager.getInstance().getDocument(vf) ?: error("Cannot open tasks")
            WriteCommandAction.runWriteCommandAction(project) {
                val manager = FileDocumentManager.getInstance()
                require(!manager.isDocumentUnsaved(document)) { "Save the tasks editor before checking a task." }
                val bytes = vf.contentsToByteArray()
                val source = bytes.toString(Charsets.UTF_8)
                require(bytes.contentEquals(source.toByteArray(Charsets.UTF_8))) { "Tasks Markdown must use UTF-8." }
                val updated = IntegrationModel.changeTask(source, task, done)
                // A raw VFS write avoids format-on-save and trailing-whitespace hooks.
                vf.setBinaryContent(updated.toByteArray(Charsets.UTF_8))
                manager.reloadFromDisk(document)
            }
        }
    }
    fun transfer(project: Project, importing: Boolean) {
        val root = File(project.basePath ?: return)
        val contract = IntegrationModel.projectFile(root, "api/x-md-openapi.yaml")
        val source = if (importing) choose(project, "Import application contract (.yaml)", initial = root) ?: return else contract
        val manager = FileDocumentManager.getInstance()
        LocalFileSystem.getInstance().refreshAndFindFileByIoFile(source)?.let { vf ->
            manager.getCachedDocument(vf)?.let { doc ->
                manager.saveDocument(doc)
                require(!manager.isDocumentUnsaved(doc)) { "Save the contract first." }
            }
        }
        require(source.length() <= 4 * 1024 * 1024) { "Contract exceeds 4 MiB." }
        val bytes = source.readBytes()
        val errors = XdContract.validate(bytes.toString(Charsets.UTF_8))
        require(errors.isEmpty()) { "No file replaced. xd-contract structural validation:\n" + errors.joinToString("\n") }
        val target = if (importing) contract else {
            val vf = LocalFileSystem.getInstance().refreshAndFindFileByIoFile(root)
            FileChooserFactory.getInstance().createSaveFileDialog(FileSaverDescriptor("Export application contract", "", "yaml"), project)
                .save(vf, "x-md-openapi.yaml")?.file ?: return
        }
        if (source.canonicalFile == target.canonicalFile) return
        if (target.exists()) {
            val vf = LocalFileSystem.getInstance().refreshAndFindFileByIoFile(target)
            require(vf == null || manager.getCachedDocument(vf)?.let { !manager.isDocumentUnsaved(it) } != false) { "Destination has unsaved edits." }
            if (Messages.showYesNoDialog(project, "Replace $target?", "Application contract", Messages.getWarningIcon()) != Messages.YES) return
        }
        target.parentFile.mkdirs()
        val temp = Files.createTempFile(target.parentFile.toPath(), ".ddd-contract-", ".tmp")
        try {
            Files.write(temp, bytes)
            Files.move(temp, target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally { Files.deleteIfExists(temp) }
        if (importing) open(project, target)
        Messages.showInfoMessage(project, "Contract " + (if (importing) "imported" else "exported") + ".\nStructure checked; CEL and application behavior were not executed.", "Application contract")
    }
    fun open(project: Project, file: File) {
        LocalFileSystem.getInstance().refreshAndFindFileByIoFile(file)?.let { it.refresh(false, false); FileEditorManager.getInstance(project).openFile(it, true) }
    }
    fun suggest(project: Project) {
        val root = File(project.basePath ?: return)
        if (!File(root, ".ai_context/dev-context.json").exists() || !File(root, ".specify").exists()) return
        val state = IntegrationModel.read(root)
        if (IntegrationModel.active(state) || state.path("sddDetectionDismissed").asBoolean()) return
        val choice = Messages.showYesNoDialog(project, "spec-kit detected. Read its artifacts in Documentation First?", "SDD input", "Configure", "Ignore", null)
        if (choice == Messages.YES) configure(project)
        else { state.put("sddDetectionDismissed", true); IntegrationModel.write(root, state) }
    }
}
class ConfigureSddAction : AnAction("Configure SDD input") {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT
    override fun actionPerformed(e: AnActionEvent) { e.project?.let { p -> IntegrationActions.run(p) { IntegrationActions.configure(p) } } }
}
class ImportContractAction : AnAction("Import application contract") {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT
    override fun actionPerformed(e: AnActionEvent) { e.project?.let { p -> IntegrationActions.run(p) { IntegrationActions.transfer(p, true) } } }
}
class ExportContractAction : AnAction("Export application contract") {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT
    override fun update(e: AnActionEvent) { e.presentation.isEnabled = e.project?.basePath?.let { File(it, "api/x-md-openapi.yaml").isFile } == true }
    override fun actionPerformed(e: AnActionEvent) { e.project?.let { p -> IntegrationActions.run(p) { IntegrationActions.transfer(p, false) } } }
}
