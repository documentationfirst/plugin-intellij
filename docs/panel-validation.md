# Review the corrected IntelliJ panel

The source panel is tagged **root-links-strip-v3**. In the tool window toolbar, **About Documentation First** shows this marker, the loaded version and the context path. The old panel has no such diagnostic action. Do not infer the running version from source files alone.


## Acceptance scenarios

| Scenario | Expected result |
|---|---|
| Four root documents, valid or invalid metadata | Contract, Context, Vision, Guide appear in order in the fixed strip between tree and context, open in the editor and use a violet accent. No duplicate links appear under Project. |
| A root document is missing | Only that link disappears; no phantom file is created. If all four are absent, the strip disappears. |
| Narrow panel and scrolling | Reference links wrap to additional rows and remain visible as either pane scrolls. |
| spec-kit configured, no current spec | SDD section displays the adapter's name and a gray waiting node. |
| Selected spec exists or was deleted | A direct editor link, or an explicit missing-spec message. The pointer README remains in tasks/specification/. |
| YAML changes root, constitution or artifact names | Provider uses those paths; spec, plan and tasks keep distinct roles. |
| Spec has a companion task file | Selection offers the file declared by the adapter; no feature is silently selected. |
| Task file absent, missing, empty, or malformed context JSON | A distinct readable state and an action to select files/open the configuration where applicable. |
| Duplicate labels, CRLF, fenced examples, trailing whitespace | Only the chosen checkbox changes; examples stay excluded and formatting is preserved. |
| Unsaved editor or concurrent file change | Refuse the stale change, explain why, refresh; preserve existing edits. |
| Context menu on another recognized spec | Create/open its own linked done report; do not overwrite an existing report. |
| SDD node, including a direct permanent-action invocation | No permanent rename. Eligible local DDD Markdown still offers the action. |
| Refresh during browsing | Open branches, selection and scroll position are retained. |
| Empty/rich context, light/dark theme, narrow view | Readable headings, wrapped labels, task date, step progress, explicit empty states, no clipped toolbar actions. |
| Resize the IntelliJ divider, reopen the window | Divider position is retained. |

## Validation recorded for this change

Source inspections were performed without running builds or tests. TypeScript inspections reported no code errors; the IDE's embedded CSS inspection cannot resolve VS Code theme variables supplied at runtime. Kotlin inspection is unavailable in the current aggregate workspace because its source folders are not imported as Gradle content roots. The new focused tests have been written but not executed. Live rendering and the currently installed plugin revision have not been verified.

The local CONTRACT reserves terminal commands, builds and tests to the developer. The commands below are provided for local execution.

## Commands and local installation

From the plugin-intellij directory:

```bash
./gradlew test --tests ai.documentationfirst.ddd.PanelIntegrationTest --tests ai.documentationfirst.ddd.IntegrationTest
./gradlew buildPlugin
./gradlew runIde
```

Open the plugin directory as a Gradle project in IntelliJ and synchronize it if Kotlin sources are excluded in the aggregate workspace. In the sandbox opened by runIde, open a fixture project with .ai_context and SDD files and exercise the scenarios above.

For installation in the main IDE, use **Settings → Plugins → gear → Install Plugin from Disk**, select the ZIP produced under build/distributions/, then restart/reload as requested. Check **About Documentation First** in the tool window afterward.

## Focused coverage

PanelIntegrationTest exercises reference-strip order, opening, wrapping, conditional visibility and metadata failures, declarative adapter paths/roles, the direct TogglePermanentAction guard, reports from non-current specs, and legacy/empty summary data. IntegrationTest covers Markdown offsets, CRLF, concurrent edits, reset preservation and contract validation.

The native splitter constructor was checked against the [IntelliJ 2024.3 platform source](https://github.com/JetBrains/intellij-community/blob/idea/243.21565.193/platform/platform-api/src/com/intellij/ui/OnePixelSplitter.java).
