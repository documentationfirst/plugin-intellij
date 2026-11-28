# SDD input and xd-contract

## Read an existing SDD

Initialize the DDD context, then choose **Configure SDD input** in the Documents panel. Choose spec-kit or **Other SDD**, select a Markdown folder, and select the current specification and optional task list. Kiro, OpenSpec, Tessl and other layouts use the generic route. Detection proposes spec-kit without changing modes automatically.

The tree has **Project**, **SDD — selected tool**, and **Application contract** sections. A fixed strip between the tree and context displays **Contract · Context · Vision · Guide**, only for existing files. These links are not duplicated under Project. A click opens the document in the editor.

SDD files stay at their original paths. DDD neither copies their content nor runs their commands. Only the selected tasks Markdown can be modified by the panel, one checkbox character at a time. Code fences are excluded; stale snapshots are rejected. Original text and line endings are preserved.

Choose **Select current spec / tasks** to change the active feature. Without a selection, the spec node is gray. Missing files are reported; the plugin does not pick another feature automatically. The bottom panel keeps vision, step progress, active task and date.

## Close a task

Right-click a spec and choose **Create done report**. The report contains a link to the source specification; an existing report is opened without overwriting it.

Before resetting a task or vision, select reports to retain. Selected reports become permanent- files; SDD mode preselects them. A new task preserves the provider, clears the active spec/tasks selection, and refreshes the pointer README. External SDD files and the application contract are never reset. Standalone mode still uses JSON todos.

## Exchange an application contract

1. Choose **Import contract** and select an existing YAML file.
2. Structural validation runs before copying to api/x-md-openapi.yaml. Confirm any replacement.
3. Click the contract to open it in your editor.
4. Choose **Export contract** to save a faithful copy elsewhere.

These actions do not generate a contract from code or rebuild an application. Ask the agent to author/extract the contract, review it, then test application conformance.

The v1 profile accepts an autonomous OpenAPI 3.1 YAML document with xd-contract 1.0 conventions, internal JSON pointers and no YAML aliases. Limit: 4 MiB. Invalid files and unknown grammar versions are rejected with diagnostics. Validation checks document structure and declarations; it does not execute CEL or prove business correctness.

See the bundled resources/ or contracts/ example and schema, and [the published grammar](https://documentationfirst.ai/xd-contract.html).

## Agent instructions

Read .ai_context first, then dev-context.json's specPath and tasksPath in their native SDD folders. Related plans and constitutions stay owned by the SDD tool. CONTRACT.md governs interaction with the developer. Read the entire application contract, including descriptions. Reference models instead of copying them into Markdown.

## State and compatibility

Optional root fields in dev-context.json:
- sddProvider: none, speckit or generic; missing means standalone.
- sddRoot: project-relative folder or null.
- sddName: display label.
- specPath / tasksPath: selected project-relative Markdown files or null.
- standaloneTodos: saved standalone todo list when entering SDD.
- sddDetectionDismissed: whether the startup detection suggestion was ignored.

In SDD mode task.todos is absent. Returning to standalone restores its saved todos. Unknown root metadata is preserved across task changes. No remote service is needed; validators and schema are bundled. Third-party YAML/JSON-schema libraries are runtime dependencies.

## Compact context panel

The lower panel presents Vision, Steps with a progress bar, Task with its date, and Todo using the IDE theme. Missing values have explicit messages instead of placeholder dashes or a 0/0 counter. Long labels wrap. Root document links remain available even when dev-context.json cannot be parsed.

For spec-kit, the bundled YAML supplies the tool name, root, constitution and spec/plan/tasks artifact names. When selecting a spec, the task file declared by that adapter is proposed if it exists. Any recognized spec can create a done report, including a spec other than the current selection. In generic mode, the explicitly selected document is the spec.

SDD tasks must be UTF-8. A checkbox change preserves the original text, line endings and trailing whitespace; it does not invoke format-on-save. Save any unsaved edits in the tasks editor before using its checkboxes. A stale task snapshot is rejected.

Tree expansion/selection and the context panel's scroll position survive refresh. The IntelliJ tree/context divider is resizable and persists its position; VS Code uses its native resizable view divider.

Use **About** to inspect the loaded plugin version, context folder and panel revision. The corrected panel identifies itself as **root-links-strip-v3**. Editing plugin source does not update an already installed plugin; rebuild and reload the local artifact to review this version.

[Local validation and installation](panel-validation.md)

The reference strip stays visible while scrolling and wraps onto additional rows in a narrow panel. IntelliJ places it below the tree, before the divider; VS Code places it at the top of the Context view, above its independently scrolling content. No document content is rendered in the strip.
