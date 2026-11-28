package ai.documentationfirst.ddd.integration

import com.fasterxml.jackson.databind.JsonNode
import com.networknt.schema.JsonSchemaFactory
import com.networknt.schema.SpecVersion
import org.snakeyaml.engine.v2.api.Load
import org.snakeyaml.engine.v2.api.LoadSettings
import org.snakeyaml.engine.v2.api.lowlevel.Parse
import org.snakeyaml.engine.v2.events.AliasEvent
import java.net.URLDecoder

object XdContract {
    fun yaml(text: String): Any? {
        require(text.toByteArray(Charsets.UTF_8).size <= 4 * 1024 * 1024) { "Contract exceeds 4 MiB." }
        val settings = LoadSettings.builder().setAllowDuplicateKeys(false).setMaxAliasesForCollections(0).setCodePointLimit(4 * 1024 * 1024).build()
        require(Parse(settings).parseString(text).none { it is AliasEvent }) { "YAML aliases are not supported." }
        return Load(settings).loadFromString(text)
    }

    fun validate(text: String): List<String> = try {
        val mapper = IntegrationModel.mapper
        val data = mapper.valueToTree<JsonNode>(yaml(text))
        val schemaText = javaClass.getResourceAsStream("/contracts/xd-contract-1.0.schema.json")!!.bufferedReader().use { it.readText() }
        val schema = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012).getSchema(mapper.readTree(schemaText))
        val errors = schema.validate(data).map { it.toString() }.toMutableList()
        val ids = mutableSetOf<String>()
        fun visit(node: JsonNode, location: String, depth: Int) {
            if (depth > 100) { errors.add("$location: nesting exceeds 100"); return }
            if (!node.isContainerNode) return
            val ref = node.path("\$ref")
            if (ref.isTextual) {
                val value = ref.asText()
                if (!value.startsWith("#/")) errors.add("$location/\$ref: only internal JSON pointers are supported")
                else {
                    val pointer = value.drop(1).split("/").joinToString("/") { URLDecoder.decode(it.replace("+", "%2B"), "UTF-8") }
                    if (data.at(pointer).isMissingNode) errors.add("$location/\$ref: unresolved reference")
                }
            }
            if (Regex("^/paths/[^/]+/(get|post|put|patch|delete|head|options|trace)$").matches(location)) {
                val id = node.path("operationId").asText("")
                if (id.isNotEmpty() && !ids.add(id)) errors.add("$location: duplicate operationId")
            }
            val machine = node.path("x-state-machine")
            if (machine.path("states").isArray) {
                val states = machine.path("states").map { it.asText() }
                if (machine.path("initial").asText() !in states) errors.add("$location/x-state-machine: initial state is undeclared")
                for (t in machine.path("transitions")) {
                    if (t.path("from").asText() !in states || t.path("to").asText() !in states) errors.add("$location/x-state-machine: transition state is undeclared")
                }
            }
            if (node.isArray) node.forEachIndexed { i, child -> visit(child, "$location/$i", depth + 1) }
            else node.fields().forEachRemaining { (key, child) ->
                if (key !in listOf("example", "examples", "default", "enum", "const", "x-params"))
                    visit(child, location + "/" + key.replace("~", "~0").replace("/", "~1"), depth + 1)
            }
        }
        visit(data, "", 0)
        errors
    } catch (e: Exception) { listOf(e.message ?: e.toString()) }
}
