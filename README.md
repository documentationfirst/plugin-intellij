# DDD2 — Documentation-Driven Development for AI (JetBrains Plugin)

<div align="center">
    <img src="d-ai.jpg" alt="Documentation-Driven Development" width="260" style="border-radius: 50%; overflow: hidden;" />
</div>

[![PlugIn](https://img.shields.io/badge/JetBrains-Marketplace-orange?style=flat-square)](https://plugins.jetbrains.com/plugin/31829-documentation-first--ddd2)
[![License: MIT](https://img.shields.io/badge/license-MIT-green?style=flat-square)](LICENSE)
[![Website](https://img.shields.io/badge/website-documentationfirst.ai-58a6ff?style=flat-square)](https://documentationfirst.ai)

> Make Documentation-Driven Development v2 a first-class AI citizen of your IDE.

Works with **IntelliJ IDEA, WebStorm, Rider, PyCharm, GoLand** — any JetBrains IDE.


## SDD input and application contracts

The source version adds Project / SDD / Application contract sections. Read spec-kit or another tool's Markdown in place, select the current spec and tasks, and create linked done reports. Import, open and export `api/x-md-openapi.yaml` with structural validation.

**[Workflow, compatibility and validation limits](docs/sdd-xd-contract.md)** · [Panel validation and local installation](docs/panel-validation.md) · [Knowledge and rights proposal](https://documentationfirst.ai/knowledge-rights.html)

---

## Features

| Action | Description |
|--------|-------------|
| **Initialize Context** | Create project context, vision, steps and first task |
| **New Task / New Vision** | Manage work while preserving linked SDD files |
| **Configure SDD input** | Select spec-kit or another Markdown tool |
| **Create done report** | Link an execution report to a selected specification |
| **Import / Export contract** | Exchange a validated xd-contract YAML file |

**DDD Tool Window** — right sidebar panel to navigate all DDD files with icons per type.

**Auto-detection** — on project open, detects whether `.ai_context/` is present and offers to initialize.

**Stack detection** — Angular, React, Vue, Spring Boot, Python, Rust, Go, Generic.

---

## Getting Started

### 1. Install

From the JetBrains Marketplace (when published), or install the `.zip` locally:

```
Settings → Plugins → ⚙️ → Install Plugin from Disk → select plugin-intellij-1.0.3.zip
```

### 2. Open a project

The plugin auto-detects your stack and shows a notification:
- ✅ `DDD Ready` if `.ai_context/` found
- ⚠️ `Initialize?` if not

### 3. Initialize

```
Right-click → DDD → DDD: Initialize Project
```

Or click **Initialize** in the startup notification.

### 4. Select your workflow

Use **Configure SDD input** to link an existing specification and optional tasks file. Without SDD, use **New Task** to create a specification under `.ai_context/tasks/specification/`.

Use **Application contract → Import contract** to load an existing xd-contract. Click the file to read it; export saves a copy.

---

## Development

### Prerequisites

- JDK 17+
- IntelliJ IDEA (for running the plugin sandbox)

### Build

```bash
./gradlew buildPlugin
# → build/distributions/plugin-intellij-1.0.3.zip
```

### Run in sandbox

```bash
./gradlew runIde
# Opens a sandboxed IntelliJ instance with the plugin installed
```

### Tests

```bash
./gradlew test
```

### Publish to Marketplace

```bash
PUBLISH_TOKEN=... ./gradlew publishPlugin
```

---

## Project Structure

```
src/main/kotlin/ai/documentationfirst/ddd/
├── startup/
│   └── DddProjectStartupActivity.kt   ← Auto-detection on project open
├── detector/
│   └── DddDetector.kt                 ← Stack & DDD folder detection
├── templates/
│   └── TemplateProvider.kt            ← MD templates + scaffold logic
├── actions/
│   └── DddActions.kt                  ← All 4 actions (Init, Feature, Migration, ViewDone)
├── toolwindow/
│   └── DddToolWindowFactory.kt        ← Right sidebar panel + tree
└── notifications/
    └── DddNotifications.kt            ← Balloon notifications

src/test/kotlin/ai/documentationfirst/ddd/
├── DddDetectorTest.kt
└── TemplateProviderTest.kt

src/main/resources/META-INF/
└── plugin.xml                         ← Plugin descriptor
```

---

## Roadmap

| Version | Features |
|---------|----------|
| **v1.0** | Detection, scaffolding, tool window, actions, templates (Angular, Spring Boot, Python, Rust, Go, Generic) |
| v1.1 | JetBrains AI context injection (when API stabilizes) |
| v1.2 | More stack templates (React, Vue, Django, Actix) |
| v1.3 | DONE.md diff viewer |
| v2.0 | DDD score per project, AI session recap |

---

## Links

- 🌐 [documentationfirst.ai](https://documentationfirst.ai)
- 📖 [DDD Manifesto](https://github.com/documentationfirst/manifesto)
- 🔌 [IntelliJ Plugin](https://github.com/documentationfirst/plugin-intellij)
- 🔵 [VSCode Plugin](https://github.com/documentationfirst/plugin-vscode)

---

*MIT License — Documentation First*

