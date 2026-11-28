package ai.documentationfirst.ddd.toolwindow

import ai.documentationfirst.ddd.integration.*
import ai.documentationfirst.ddd.integration.IntegrationActions
import com.fasterxml.jackson.databind.node.ObjectNode
import com.intellij.openapi.fileEditor.FileDocumentManager
import java.nio.file.Files
import ai.documentationfirst.ddd.actions.NewDocumentAction
import ai.documentationfirst.ddd.actions.NewSkillAction
import ai.documentationfirst.ddd.actions.NewTaskAction
import ai.documentationfirst.ddd.actions.NewVisionAction
import ai.documentationfirst.ddd.actions.Refresh
import ai.documentationfirst.ddd.actions.TogglePermanentAction
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.SimpleToolWindowPanel
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.IconLoader
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.LayeredIcon
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.ui.JBUI
import java.awt.*
import java.io.File
import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.openapi.extensions.PluginId
import com.intellij.ui.OnePixelSplitter
import com.intellij.ui.JBColor
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import javax.swing.tree.TreePath
import javax.swing.*
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeCellRenderer
import javax.swing.tree.DefaultTreeModel

// ── Tool Window Factory ───────────────────────────────────────────────────────

class DddToolWindowFactory : ToolWindowFactory {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val panel = DddToolWindowPanel(project)
        registry[project] = panel
        val content = toolWindow.contentManager.factory.createContent(panel, null, false)
        toolWindow.contentManager.addContent(content)
        updateToolWindowIcon(project, toolWindow)
        Disposer.register(project) { unregister(project) }
    }

    companion object {
        private val baseIcon = IconLoader.getIcon("/assets/icon.svg", DddToolWindowFactory::class.java)

        private fun badgedIcon() = LayeredIcon(2).apply {
            setIcon(baseIcon, 0)
            setIcon(AllIcons.Nodes.ErrorMark, 1, 6, 0)
        }

        private fun updateToolWindowIcon(project: Project, toolWindow: ToolWindow) {
            val initialized = project.basePath?.let { File(it, ".ai_context").exists() } ?: false
            toolWindow.setIcon(if (initialized) baseIcon else badgedIcon())
        }

        private val registry = mutableMapOf<Project, DddToolWindowPanel>()

        fun refresh(project: Project) {
            registry[project]?.refresh()
            val toolWindow = com.intellij.openapi.wm.ToolWindowManager.getInstance(project)
                .getToolWindow("Documentation first") ?: return
            updateToolWindowIcon(project, toolWindow)
        }

        fun unregister(project: Project) {
            registry.remove(project)
        }
    }
}

class DddToolWindowPanel(private val project: Project) : SimpleToolWindowPanel(true) {
    private val tree = Tree(DefaultTreeModel(DefaultMutableTreeNode("Documentation First")))
    private val treeScroll = JBScrollPane(tree)
    private val rootDocuments = RootDocumentsPanel { file ->
        IntegrationActions.run(project) { IntegrationActions.open(project, file) }
    }
    private val contextPanel = ContextPanel(project)
    private val topPanel = JPanel(BorderLayout())
    private var toolbarInitialized: Boolean? = null
    private var restoring = false

    init {
        tree.isRootVisible = false
        tree.showsRootHandles = true
        tree.cellRenderer = DddTreeCellRenderer()
        ToolTipManager.sharedInstance().registerComponent(tree)
        tree.addTreeSelectionListener {
            if (!restoring) selected()?.takeIf { it.role != DocumentRole.ACTION && it.file?.isFile == true }?.file?.let { IntegrationActions.open(project, it) }
        }
        tree.addMouseListener(object : java.awt.event.MouseAdapter() {
            override fun mouseClicked(e: java.awt.event.MouseEvent) {
                if (SwingUtilities.isLeftMouseButton(e) && tree.getPathForLocation(e.x, e.y) != null) selected()?.takeIf { it.role == DocumentRole.ACTION }?.let { activate(it) }
            }
            override fun mousePressed(e: java.awt.event.MouseEvent) { if (e.isPopupTrigger) popup(e) }
            override fun mouseReleased(e: java.awt.event.MouseEvent) { if (e.isPopupTrigger) popup(e) }
        })
        tree.inputMap.put(KeyStroke.getKeyStroke("ENTER"), "ddd.open")
        tree.actionMap.put("ddd.open", object : AbstractAction() {
            override fun actionPerformed(e: java.awt.event.ActionEvent) { selected()?.let { activate(it) } }
        })
        val splitter = OnePixelSplitter(true, "DocumentationFirst.context.splitter", 0.62f).apply {
            firstComponent = JPanel(BorderLayout()).apply {
                add(treeScroll, BorderLayout.CENTER)
                add(rootDocuments, BorderLayout.SOUTH)
            }
            secondComponent = contextPanel
        }
        setContent(JPanel(BorderLayout()).apply {
            add(topPanel, BorderLayout.NORTH)
            add(splitter, BorderLayout.CENTER)
        })
        refresh()
    }

    private fun selected() = (tree.lastSelectedPathComponent as? DefaultMutableTreeNode)?.userObject as? DocumentLink
    private fun activate(link: DocumentLink) {
        IntegrationActions.run(project) {
            when (link.action) {
                "configure" -> IntegrationActions.configure(project)
                "select" -> IntegrationActions.selectFiles(project)
                "import" -> IntegrationActions.transfer(project, true)
                "export" -> IntegrationActions.transfer(project, false)
                "init" -> ActionManager.getInstance().tryToExecute(ActionManager.getInstance().getAction("ddd.initContext"), null, tree, ActionPlaces.TOOLWINDOW_CONTENT, true)
                else -> link.file?.takeIf { it.isFile }?.let { IntegrationActions.open(project, it) }
            }
        }
    }

    private fun popup(e: java.awt.event.MouseEvent) {
        val path = tree.getPathForLocation(e.x, e.y) ?: return
        restoring = true
        try { tree.selectionPath = path } finally { restoring = false }
        val link = selected() ?: return
        val file = link.file ?: return
        val menu = JPopupMenu()
        fun item(label: String, action: () -> Unit) {
            menu.add(JMenuItem(label).apply { addActionListener { action() } })
        }
        if (link.origin == DocumentOrigin.SDD) {
            if (link.role == DocumentRole.SPEC) item("Create done report") {
                IntegrationActions.run(project) { IntegrationActions.createDone(project, file) }
            }
        } else if (link.origin == DocumentOrigin.PROJECT) {
            if (file.isDirectory) {
                val action = when (file.name) {
                    "skills" -> NewSkillAction(file, project)
                    "tasks" -> NewTaskAction()
                    else -> NewDocumentAction(file, project)
                }
                item(if (file.name == "tasks") "New Task" else if (file.name == "skills") "New skill" else "New document") {
                    ActionManager.getInstance().tryToExecute(action, null, tree, ActionPlaces.POPUP, true)
                }
            } else if (project.basePath?.let { PermanentPolicy.allows(File(it), file, link.origin) } == true) {
                item(if (file.name.startsWith("permanent-")) "Make non-permanent" else "Mark as permanent") {
                    ActionManager.getInstance().tryToExecute(TogglePermanentAction(file, project, link.origin), null, tree, ActionPlaces.POPUP, true)
                }
            }
        }
        if (menu.componentCount > 0) menu.show(tree, e.x, e.y)
    }

    private fun buildTreeNode(): DefaultMutableTreeNode {
        val result = DefaultMutableTreeNode("Documentation First")
        val root = project.basePath?.let(::File) ?: return result
        if (!File(root, ".ai_context").isDirectory) {
            result.add(DefaultMutableTreeNode(DocumentLink("Initialize context", action = "init")))
            return result
        }
        val state = try { IntegrationModel.read(root) } catch (_: Exception) { IntegrationModel.mapper.createObjectNode() }
        val adapter = if (state.path("sddProvider").asText() == "speckit") runCatching { SddAdapter.speckit() }.getOrNull() else null
        fun add(parent: DefaultMutableTreeNode, link: DocumentLink) {
            val node = DefaultMutableTreeNode(link)
            parent.add(node)
            val dir = link.file ?: return
            if (!dir.isDirectory) return
            dir.listFiles()?.filter { !Files.isSymbolicLink(it.toPath()) && it.name != ".gitkeep" && (link.origin != DocumentOrigin.SDD || it.isDirectory || it.extension == "md") }
                ?.sortedWith(compareBy({ !it.isDirectory }, { it.name }))?.forEach { file ->
                    val child = if (link.origin == DocumentOrigin.SDD) SddDocuments.link(root, state, file, adapter = adapter)
                    else DocumentLink(file.name, file, link.origin)
                    add(node, child)
                }
        }
        for (section in documentSections(root)) {
            val node = DefaultMutableTreeNode(DocumentLink(section.title, role = DocumentRole.SECTION))
            result.add(node)
            section.nodes.forEach { add(node, it) }
        }
        return result
    }

    fun refresh() {
        val oldRoot = tree.model.root as DefaultMutableTreeNode
        val expanded = tree.getExpandedDescendants(TreePath(oldRoot.path))?.toList()?.mapNotNull {
            ((it.lastPathComponent as? DefaultMutableTreeNode)?.userObject as? DocumentLink)?.id
        }?.toSet() ?: emptySet()
        val selectedId = selected()?.id
        val position = treeScroll.viewport.viewPosition
        val initial = oldRoot.childCount == 0
        project.basePath?.let { rootDocuments.load(File(it)) }
        val newRoot = buildTreeNode()
        restoring = true
        try {
            (tree.model as DefaultTreeModel).setRoot(newRoot)
            for (node in newRoot.depthFirstEnumeration().toList().filterIsInstance<DefaultMutableTreeNode>()) {
                val link = node.userObject as? DocumentLink ?: continue
                val path = TreePath(node.path)
                if (link.id in expanded || initial && link.role == DocumentRole.SECTION) tree.expandPath(path)
                if (link.id == selectedId) tree.selectionPath = path
            }
        } finally { restoring = false }
        SwingUtilities.invokeLater { treeScroll.viewport.viewPosition = position }
        val initialized = project.basePath?.let { File(it, ".ai_context").isDirectory } == true
        if (toolbarInitialized != initialized) {
            toolbarInitialized = initialized
            topPanel.removeAll()
            val group = DefaultActionGroup()
            fun action(title: String, icon: Icon, run: () -> Unit) {
                group.add(object : AnAction(title, title, icon) {
                    override fun actionPerformed(e: AnActionEvent) { run() }
                })
            }
            action("Refresh", AllIcons.Actions.Refresh) { refresh() }
            if (initialized) {
                action("New Vision", AllIcons.General.Add) {
                    ActionManager.getInstance().tryToExecute(NewVisionAction(), null, tree, ActionPlaces.TOOLWINDOW_CONTENT, true)
                }
                action("New Task", AllIcons.Actions.Execute) {
                    ActionManager.getInstance().tryToExecute(NewTaskAction(), null, tree, ActionPlaces.TOOLWINDOW_CONTENT, true)
                }
            }
            action("About Documentation First", AllIcons.General.Information) {
                val plugin = PluginManagerCore.getPlugin(PluginId.getId("ai.documentationfirst.ddd"))
                com.intellij.openapi.ui.Messages.showInfoMessage(project,
                    "Loaded plugin: " + (plugin?.version ?: "unknown") + "\nContext: " + project.basePath + "/.ai_context\nPanel revision: root-links-strip-v3",
                    "Documentation First")
            }
            val toolbar = ActionManager.getInstance().createActionToolbar("DocumentationFirst", group, true)
            toolbar.targetComponent = tree
            topPanel.add(toolbar.component, BorderLayout.CENTER)
        }
        project.basePath?.let { contextPanel.load(File(it, ".ai_context")) }
        topPanel.revalidate(); topPanel.repaint()
    }
}

private class ContextContent : JPanel(), Scrollable {
    init { layout = BoxLayout(this, BoxLayout.Y_AXIS); border = JBUI.Borders.empty(10, 12) }
    override fun getPreferredScrollableViewportSize() = preferredSize
    override fun getScrollableUnitIncrement(rect: Rectangle, orientation: Int, direction: Int) = JBUI.scale(18)
    override fun getScrollableBlockIncrement(rect: Rectangle, orientation: Int, direction: Int) = rect.height.coerceAtLeast(1)
    override fun getScrollableTracksViewportWidth() = true
    override fun getScrollableTracksViewportHeight() = false
}

class ContextPanel(private val project: Project) : JPanel(BorderLayout()) {
    private val content = ContextContent()
    private val scroll = JBScrollPane(content)
    private val wrapping = mutableListOf<JTextArea>()
    init {
        minimumSize = Dimension(0, JBUI.scale(70))
        scroll.border = JBUI.Borders.empty()
        add(scroll, BorderLayout.CENTER)
        scroll.viewport.addComponentListener(object : ComponentAdapter() {
            override fun componentResized(e: ComponentEvent) { resizeText() }
        })
    }
    private fun resizeText() {
        val width = (scroll.viewport.width - JBUI.scale(44)).coerceAtLeast(JBUI.scale(100))
        wrapping.forEach {
            it.setSize(width, Short.MAX_VALUE.toInt())
            val height = it.preferredSize.height
            it.maximumSize = Dimension(Int.MAX_VALUE, height)
        }
        content.revalidate()
    }
    private fun heading(title: String, detail: String = "") {
        if (content.componentCount > 0) content.add(Box.createVerticalStrut(JBUI.scale(12)))
        content.add(JPanel(BorderLayout()).apply {
            isOpaque = false; alignmentX = Component.LEFT_ALIGNMENT
            add(JLabel(title).apply { font = font.deriveFont(Font.BOLD) }, BorderLayout.WEST)
            if (detail.isNotBlank()) add(JLabel(detail).apply { foreground = JBColor.GRAY }, BorderLayout.EAST)
            maximumSize = Dimension(Int.MAX_VALUE, preferredSize.height)
        })
        content.add(Box.createVerticalStrut(JBUI.scale(4)))
    }
    private fun text(value: String, muted: Boolean = false) {
        val area = JTextArea(value).apply {
            isEditable = false; isOpaque = false; lineWrap = true; wrapStyleWord = true
            font = UIManager.getFont("Label.font")
            foreground = if (muted) JBColor.GRAY else UIManager.getColor("Label.foreground")
            border = null; alignmentX = Component.LEFT_ALIGNMENT
        }
        wrapping.add(area); content.add(area)
    }
    private fun link(title: String, file: File) {
        content.add(JButton(title).apply {
            alignmentX = Component.LEFT_ALIGNMENT
            toolTipText = file.absolutePath
            addActionListener { IntegrationActions.run(project) { IntegrationActions.open(project, file) } }
        })
    }
    private fun todo(label: String, done: Boolean, key: String, action: (Boolean) -> Unit) {
        val row = JPanel(BorderLayout(JBUI.scale(4), 0)).apply {
            isOpaque = false; alignmentX = Component.LEFT_ALIGNMENT
        }
        val check = JCheckBox().apply {
            isSelected = done; name = key; accessibleContext.accessibleName = label
            addActionListener { action(isSelected) }
        }
        val area = JTextArea(label).apply {
            isEditable = false; isOpaque = false; lineWrap = true; wrapStyleWord = true
            font = UIManager.getFont("Label.font")
            foreground = if (done) JBColor.GRAY else UIManager.getColor("Label.foreground")
            border = JBUI.Borders.emptyTop(3)
        }
        wrapping.add(area)
        row.add(check, BorderLayout.WEST); row.add(area, BorderLayout.CENTER)
        content.add(row)
    }
    fun load(aiContextRoot: File) {
        val position = scroll.viewport.viewPosition
        val focusName = KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner?.takeIf { SwingUtilities.isDescendingFrom(it, content) }?.name
        content.removeAll(); wrapping.clear()
        try {
            val root = aiContextRoot.parentFile
            val contextFile = File(aiContextRoot, "dev-context.json")
            if (!contextFile.isFile) {
                heading("Context")
                text("No context metadata found.", true)
                text(contextFile.absolutePath, true)
            } else {
                val state = IntegrationModel.read(root)
                val summary = ContextSummary.from(state)
                heading("Vision")
                text(summary.vision.ifBlank { "No vision defined." }, summary.vision.isBlank())
                heading("Steps", if (summary.steps.isEmpty()) "" else "${summary.steps.count { it.done }}/${summary.steps.size}")
                if (summary.steps.isEmpty()) text("No steps defined.", true)
                else {
                    content.add(JProgressBar(0, summary.steps.size).apply {
                        value = summary.steps.count { it.done }; alignmentX = Component.LEFT_ALIGNMENT
                        maximumSize = Dimension(Int.MAX_VALUE, JBUI.scale(5))
                        accessibleContext.accessibleName = "Completed steps"
                    })
                    content.add(Box.createVerticalStrut(JBUI.scale(4)))
                    summary.steps.forEach { text((if (it.done) "✓ " else "○ ") + it.name, it.done) }
                }
                heading("Task", summary.date)
                text(summary.title.ifBlank { "No current task." }, summary.title.isBlank())
                if (summary.description.isNotBlank()) text(summary.description, true)
                heading("Todo")
                if (IntegrationModel.active(state)) {
                    val tasksPath = state.path("tasksPath").asText("")
                    content.add(JButton("Select spec / tasks").apply {
                        alignmentX = Component.LEFT_ALIGNMENT
                        addActionListener { IntegrationActions.run(project) { IntegrationActions.selectFiles(project) } }
                    })
                    if (tasksPath.isBlank()) text("No tasks file selected.", true)
                    else {
                        val file = IntegrationModel.projectFile(root, tasksPath)
                        if (!file.isFile) text("Tasks file not found: $tasksPath", true)
                        else {
                            link("Open tasks", file)
                            val vf = LocalFileSystem.getInstance().refreshAndFindFileByIoFile(file)
                            val manager = FileDocumentManager.getInstance()
                            val document = vf?.let { manager.getDocument(it) }
                            val source = if (document != null && manager.isDocumentUnsaved(document)) document.text else file.readText()
                            val tasks = IntegrationModel.tasks(source)
                            if (tasks.isEmpty()) text("No tasks in this file.", true)
                            tasks.forEach { task -> todo(task.text, task.done, "sdd:${task.offset}") { IntegrationActions.toggle(project, tasksPath, task, it) } }
                        }
                    }
                } else {
                    val task = state.path("task") as? ObjectNode ?: state
                    val todos = task.path("todos").takeIf { it.isArray }
                    if (todos == null || todos.isEmpty) text("No tasks defined.", true)
                    else todos.forEachIndexed { index, item ->
                        todo(item.path("text").asText(), item.path("done").asBoolean(), "ddd:$index") { done ->
                            IntegrationActions.run(project) {
                                val latest = IntegrationModel.read(root)
                                val latestTask = latest.path("task") as? ObjectNode ?: latest
                                require(!IntegrationModel.active(latest) && latestTask.path("todos") == todos) { "Tasks changed. Refresh first." }
                                (latestTask.path("todos")[index] as ObjectNode).put("done", done)
                                IntegrationModel.write(root, latest)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            content.removeAll(); wrapping.clear()
            heading("Context unavailable")
            text(e.message ?: "Cannot read context metadata.", true)
            val file = File(aiContextRoot, "dev-context.json")
            if (file.isFile) link("Open dev-context.json", file)
        }
        resizeText(); content.revalidate(); content.repaint()
        SwingUtilities.invokeLater {
            resizeText()
            scroll.viewport.viewPosition = position
            if (focusName != null) {
                fun restore(component: Component) {
                    if (component.name == focusName) component.requestFocusInWindow()
                    if (component is Container) component.components.forEach { restore(it) }
                }
                restore(content)
            }
        }
    }
}

class DddTreeCellRenderer : DefaultTreeCellRenderer() {
    override fun getTreeCellRendererComponent(tree: JTree, value: Any, sel: Boolean, expanded: Boolean, leaf: Boolean, row: Int, hasFocus: Boolean): Component {
        super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus)
        val link = ((value as? DefaultMutableTreeNode)?.userObject as? DocumentLink) ?: return this
        text = if (link.file?.name?.startsWith("permanent-") == true) link.label.removePrefix("permanent-") else link.label
        icon = when (link.role) {
            DocumentRole.SECTION -> AllIcons.Nodes.Folder
            DocumentRole.DIRECTORY -> AllIcons.Nodes.Folder
            DocumentRole.SPEC -> AllIcons.FileTypes.Text
            DocumentRole.ACTION -> AllIcons.Actions.Execute
            DocumentRole.STATUS -> AllIcons.General.Information
            else -> AllIcons.FileTypes.Text
        }
        font = tree.font.deriveFont(if (link.role == DocumentRole.SECTION) Font.BOLD else Font.PLAIN)
        if (!sel) {
            foreground = when {
                link.role == DocumentRole.STATUS -> JBColor.GRAY
                link.origin == DocumentOrigin.PROJECT && link.file?.let { it.name.startsWith("permanent-") || it.parentFile.name == ".ai_context" && it.name in listOf("CONTRACT.md", "CONTEXT.md", "vision.md", "README.md") } == true -> JBColor(Color(140, 82, 200), Color(190, 145, 235))
                else -> tree.foreground
            }
        }
        toolTipText = link.file?.absolutePath
        return this
    }
}
