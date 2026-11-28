package ai.documentationfirst.ddd.integration

import com.fasterxml.jackson.databind.JsonNode

data class ContextStep(val name: String, val done: Boolean)
data class ContextSummary(val vision: String, val title: String, val description: String, val date: String, val steps: List<ContextStep>) {
    companion object {
        fun from(state: JsonNode): ContextSummary {
            fun text(node: JsonNode) = if (node.isTextual) node.asText().trim() else ""
            fun task(key: String) = text(state.path("task").path(key)).ifBlank { text(state.path(key)) }
            return ContextSummary(
                text(state.path("vision")), task("title"), task("description"), task("startedAt").take(10),
                state.path("steps").takeIf { it.isArray }?.map { ContextStep(text(it.path("name")), it.path("done").asBoolean()) } ?: emptyList()
            )
        }
    }
}
