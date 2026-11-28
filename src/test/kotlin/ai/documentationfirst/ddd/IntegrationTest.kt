package ai.documentationfirst.ddd

import ai.documentationfirst.ddd.integration.IntegrationModel
import ai.documentationfirst.ddd.integration.XdContract
import ai.documentationfirst.ddd.templates.TemplateProvider
import ai.documentationfirst.ddd.templates.AgentProfile
import com.fasterxml.jackson.databind.node.ObjectNode
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class IntegrationTest {
    @TempDir lateinit var root: File

    @Test fun duplicateTasksAndCrlfArePreserved() {
        val text = "- [ ] duplicate\r\n- [ ] duplicate\r\n~~~md\r\n- [ ] example\r\n~~~\r\n1. [X] complete\r\n"
        val tasks = IntegrationModel.tasks(text)
        assertEquals(3, tasks.size)
        assertEquals(text.replace("- [ ] duplicate\r\n~~~", "- [x] duplicate\r\n~~~"), IntegrationModel.changeTask(text, tasks[1], true))
        assertThrows(IllegalArgumentException::class.java) { IntegrationModel.changeTask(text + "\n", tasks[0], true) }
    }

    @Test fun newTaskPreservesSddFilesAndContract() {
        val ai = File(root, ".ai_context")
        TemplateProvider.scaffoldInit(ai, AgentProfile.STRICT, "context", "vision", "task", "desc", listOf("todo"), emptyList())
        val spec = File(root, "specs/feature/spec.md").apply { parentFile.mkdirs(); writeText("# Original") }
        val tasks = File(spec.parentFile, "tasks.md").apply { writeText("- [ ] task\n") }
        val contract = File(root, "api/x-md-openapi.yaml").apply { parentFile.mkdirs(); writeText("# untouched") }
        val report = File(ai, "tasks/done/permanent-done-feature.md").apply { writeText("# keep") }
        val state = IntegrationModel.read(root)
        state.put("sddProvider", "speckit").put("sddRoot", "specs").put("specPath", "specs/feature/spec.md").put("tasksPath", "specs/feature/tasks.md")
        state.putObject("custom").put("preserved", true)
        IntegrationModel.write(root, state)
        IntegrationModel.pointer(root)
        TemplateProvider.scaffoldNewTask(ai, "", "next", "description", emptyList())
        val next = IntegrationModel.read(root)
        assertEquals("speckit", next.path("sddProvider").asText())
        assertTrue(next.path("specPath").isNull)
        assertFalse(next.path("task").has("todos"))
        assertTrue(next.path("custom").path("preserved").asBoolean())
        assertEquals("# Original", spec.readText())
        assertEquals("- [ ] task\n", tasks.readText())
        assertEquals("# untouched", contract.readText())
        assertEquals("# keep", report.readText())
        assertFalse(File(ai, "tasks/specification/spec-next.md").exists())
        assertTrue(File(ai, "tasks/specification/README.md").exists())
    }

    @Test fun pathsCannotLeaveProject() {
        assertThrows(IllegalArgumentException::class.java) { IntegrationModel.projectFile(root, "../outside") }
    }

    @Test fun jsonEscapingAndUnknownMetadataSurvive() {
        val text = TemplateProvider.devContextJson("quote \"\n", "slash \\", "vision", emptyList(), listOf("newline\n"))
        val state = IntegrationModel.mapper.readTree(text) as ObjectNode
        assertEquals("quote \"\n", state.path("task").path("title").asText())
        IntegrationModel.write(root, state)
        assertEquals(state, IntegrationModel.read(root))
    }

    @Test fun contractFixtureAndInvalidReferences() {
        val example = javaClass.getResourceAsStream("/contracts/x-md-openapi.yaml")!!.bufferedReader().use { it.readText() }
        assertEquals(emptyList<String>(), XdContract.validate(example))
        for (bad in listOf(
            example.replace("version: \"1.0\"", "version: \"9.0\""),
            example.replace("x-postconditions:", "x-unknown:"),
            example.replace("#/components/schemas/Counter", "other.yaml#/Counter"),
            example.replace("#/components/schemas/Counter", "#/components/schemas/Missing"),
            example.replace("openapi: 3.1.0", "openapi: 3.0.0"),
            example.replace("title: Portable counter", "title: first\n  title: second")
        )) assertTrue(XdContract.validate(bad).isNotEmpty(), bad)
    }
}
