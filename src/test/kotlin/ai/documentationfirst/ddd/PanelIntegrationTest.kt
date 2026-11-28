package ai.documentationfirst.ddd

import ai.documentationfirst.ddd.actions.TogglePermanentAction
import ai.documentationfirst.ddd.integration.*
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.Project
import com.intellij.ui.scale.JBUIScale
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.awt.GridLayout
import java.awt.event.ComponentEvent
import javax.swing.JButton
import javax.swing.SwingUtilities
import ai.documentationfirst.ddd.toolwindow.RootDocumentsPanel

class PanelIntegrationTest {
    companion object {
        @JvmStatic
        @BeforeAll
        fun initializeUiScale() {
            // Plain JUnit does not run the IntelliJ startup that precomputes UI scaling.
            JBUIScale.setSystemScaleFactor(1f)
            JBUIScale.setUserScaleFactorForTest(1f)
        }
    }

    @TempDir lateinit var root: File
    private fun file(path: String, text: String = "# document") = File(root, path).apply { parentFile.mkdirs(); writeText(text) }

    @Test fun referenceStripSurvivesBrokenJsonWrapsAndOpensFiles() {
        val names = listOf("CONTRACT.md", "CONTEXT.md", "vision.md", "README.md")
        names.forEach { file(".ai_context/$it") }
        file(".ai_context/dev-context.json", "{ invalid")
        val links = rootDocumentLinks(root)
        assertEquals(listOf("Contract", "Context", "Vision", "Guide"), links.map { it.label })
        assertTrue(documentSections(root).first().nodes.none { node -> links.any { it.file == node.file } })
        assertTrue(documentSections(root).any { it.title == "Context" })
        val opened = mutableListOf<File>()
        SwingUtilities.invokeAndWait {
            val strip = RootDocumentsPanel { opened.add(it) }
            strip.load(root)
            assertEquals(listOf("Contract", "Context", "Vision", "Guide"), strip.components.filterIsInstance<JButton>().map { it.text })
            strip.components.filterIsInstance<JButton>().forEach { it.doClick(0) }
            assertEquals(names.map { File(root, ".ai_context/$it").canonicalFile }, opened)
            strip.setSize(120, 50)
            strip.dispatchEvent(ComponentEvent(strip, ComponentEvent.COMPONENT_RESIZED))
            assertTrue((strip.layout as GridLayout).columns < 4)
            File(root, ".ai_context/vision.md").delete()
            strip.load(root)
            assertEquals(listOf("Contract", "Context", "Guide"), strip.components.filterIsInstance<JButton>().map { it.text })
            names.forEach { File(root, ".ai_context/$it").delete() }
            strip.load(root)
            assertFalse(strip.isVisible)
        }
    }

    @Test fun yamlControlsSectionsArtifactRolesAndSuggestedTasks() {
        val adapter = SddAdapter.parse("""
            name: Custom spec-kit
            root: requirements
            constitution: policy/principles.md
            artifacts:
              spec: feature.md
              plan: design.md
              tasks: checklist.md
        """.trimIndent())
        val spec = file("requirements/one/feature.md")
        val plan = file("requirements/one/design.md")
        val tasks = file("requirements/one/checklist.md", "- [ ] Do it")
        val constitution = file("policy/principles.md")
        val state = IntegrationModel.mapper.createObjectNode().put("sddProvider", "speckit")
        val section = SddSection(adapter).section(root, state)!!
        assertEquals("SDD — Custom spec-kit", section.title)
        assertTrue(section.nodes.any { it.file == constitution.canonicalFile })
        assertTrue(section.nodes.any { it.file == File(root, "requirements").canonicalFile })
        assertTrue(section.nodes.first().label.contains("/speckit-specify"))
        assertEquals(DocumentRole.SPEC, SddDocuments.link(root, state, spec, adapter = adapter).role)
        assertEquals(DocumentRole.PLAN, SddDocuments.link(root, state, plan, adapter = adapter).role)
        assertEquals(DocumentRole.TASKS, SddDocuments.link(root, state, tasks, adapter = adapter).role)
        assertEquals(tasks, SddDocuments.suggestedTasks(root, state, spec, adapter))
        state.put("specPath", "requirements/one/feature.md")
        assertEquals(spec.canonicalFile, SddSection(adapter).section(root, state)!!.nodes.first().file)
        assertThrows(IllegalArgumentException::class.java) { SddAdapter.parse("name: bad\nroot: ../outside\nartifacts: {spec: spec.md, tasks: tasks.md}") }
    }

    @Test fun directPermanentActionCannotRenameSddOrAnSddOriginNode() {
        val project = mockk<Project>()
        every { project.basePath } returns root.absolutePath
        val event = mockk<AnActionEvent>(relaxed = true)
        val external = file("specs/one/spec.md")
        // Deliberately bypass the context menu and omit the origin.
        TogglePermanentAction(external, project).actionPerformed(event)
        assertTrue(external.isFile)
        assertFalse(File(external.parentFile, "permanent-spec.md").exists())
        val local = file(".ai_context/tasks/specification/spec-local.md")
        assertTrue(PermanentPolicy.allows(root, local))
        TogglePermanentAction(local, project, DocumentOrigin.SDD).actionPerformed(event)
        assertTrue(local.isFile)
        assertFalse(File(local.parentFile, "permanent-spec-local.md").exists())
        assertFalse(PermanentPolicy.allows(root, file(".ai_context/README.md")))
    }

    @Test fun otherSpecCanCreateReportWithoutOverwritingIt() {
        val current = file("specs/current/spec.md")
        val other = file("specs/other/spec.md")
        val tasks = file("specs/other/tasks.md", "- [ ] work")
        IntegrationModel.write(root, IntegrationModel.mapper.createObjectNode()
            .put("sddProvider", "speckit").put("sddRoot", "specs").put("specPath", IntegrationModel.relative(root, current)))
        val report = SddReports.create(root, other)
        assertEquals("done-other.md", report.name)
        assertTrue(report.readText().contains("[Spec: specs/other/spec.md]"))
        assertTrue(report.readText().contains("../../../specs/other/spec.md"))
        report.writeText("human edits")
        assertEquals("human edits", SddReports.create(root, other).readText())
        assertThrows(IllegalArgumentException::class.java) { SddReports.create(root, tasks) }
        IntegrationModel.pointer(root)
        assertTrue(File(root, ".ai_context/tasks/specification/README.md").readText().contains("specs/current/spec.md"))
    }

    @Test fun summarySupportsLegacyAndEmptyMetadataWithoutRewritingIt() {
        val source = """{"title":"Legacy","description":"Details","startedAt":"2026-10-29T10:00:00Z","steps":[{"name":"One","done":true}]}"""
        val state = IntegrationModel.mapper.readTree(source)
        val summary = ContextSummary.from(state)
        assertEquals("Legacy", summary.title)
        assertEquals("2026-10-29", summary.date)
        assertEquals(1, summary.steps.count { it.done })
        assertEquals("", summary.vision)
        assertEquals(state, IntegrationModel.mapper.readTree(source))
        assertTrue(ContextSummary.from(IntegrationModel.mapper.createObjectNode()).steps.isEmpty())
    }
}
