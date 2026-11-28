# Changelog — Documentation First (IntelliJ)

## [1.0.3] — 2026-11-28

### New features
- **SDD integration** — Project, SDD and Application contract sections; spec-kit detection and configurable Markdown input, current-spec links, original-file checkbox editing and linked reports. Adapter fields drive artifact roles and companion-task suggestions; reports work for every recognized spec.
- **xd-contract support** — import/export with a shared structural schema and byte-preserving copies.
- **Context panel** — native compact sections, step progress, explicit empty states, preserved scrolling and a persistent IntelliJ divider. Contract, Context, Vision and Guide open in the editor from a fixed purple strip; links wrap in narrow panels without duplication under Project.
- **Diagnostics** — About identifies the loaded version, context path and panel revision.

### Fixes
- Root document links survive invalid metadata; tree selection and expansion survive refresh.
- Permanent actions reject SDD paths/origins even when invoked directly.
- Explicit report retention and integration metadata are preserved through resets.

### Validation
- Workflow and local validation guides supplied; focused action and provider tests added.
- Builds, tests, Plugin Verifier and live UI validation remain to be run locally before publication.


## [1.0.2] — 2026-07-06

### New features
- **Permanent toggle action** — Markdown context files can now be marked as permanent or made non-permanent from the IntelliJ Project View via the `Documentation First` context menu.
- The toggle adds or removes the `permanent-` prefix for eligible `.ai_context` files in `skills/`, `tasks/done/`, `tasks/specification/`, and `tasks/technical/`.

## [1.0.1] — 2026-05-21

### New features
- **Steps retrospective** — when a step is marked done in "New Task", a retrospective section is automatically appended to the corresponding `steps/<slug>.md` file
- **Spec file auto-created** — a `tasks/specification/spec-<slug>.md` is created at every init, new vision, and new task
- **Selective spec deletion** — "New Task" now shows a multi-select list of non-permanent spec files; only selected ones are deleted
- **Quick init mode** — new choice at init: Full (5 steps) or Quick (profile + context + first task)
- **CONTRACT session protocol** — generated `CONTRACT.md` now includes a session close protocol with 4 auto-triggers for the agent
- **New Vision and New Task actions** now registered in `plugin.xml` menus
- All UI labels translated to English

### Fixes
- `plugin.xml` description updated: removed obsolete `history.log` reference (now `history.json`)
- `change-notes` added to `plugin.xml` (required for JetBrains marketplace)

## [1.0.0] — 2026-04-30

### Initial public release
- Full DDD v2 lifecycle: init → vision → steps → tasks → done
- Agent-agnostic: works with JetBrains AI, GitHub Copilot, Cursor, or any assistant
- Zero external dependencies — pure Markdown + Git
- DDD tool window: tree view of all `.ai_context/` files
- Permanent files (`permanent-*`) survive all context resets
- Task history in `history.json` (JSON Lines, append-only)

