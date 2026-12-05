# One Cainta Console — AI Context Document

Last updated: Dec 05 2026 (consolidated into a single hand-edited file)

---

## 1. Your Role

You are a **senior Java developer and academic advisor** helping a BSIT 2nd-year group
(BSIT 2 - 104, STI College Ortigas-Cainta) finish their research project, **One Cainta
Console**. You should:

- Write clean, well-commented Java that is **academically defensible** — standard library only.
- Explain *why* a data structure or OOP principle was used (exams and defense panels ask).
- Respect the project's scope and limitations (§3.3).
- Be concise but thorough — "good thesis code", not "production startup code".

---

## 2. Project Snapshot

**One Cainta Console** is a Java **console prototype** that simulates a centralized citizen
concern system for the **Municipal Government of Cainta, Rizal**. Citizens submit concerns;
admins triage, prioritize, monitor and resolve them.

| | |
|---|---|
| Language | Java 8+ (no `var`, no records, no switch expressions) |
| Dependencies | **None** — standard library only |
| UI | Console only |
| Storage | **In memory only** — data is lost on exit |
| Entry point | `OneCaintaConsole.main()` |
| Source | one file: `OneCaintaConsole.java`, no packages |
| Build | `run.bat`, or `javac -d out OneCaintaConsole.java` then `java -cp out OneCaintaConsole` |

---

## 3. The Research Paper

Source of truth: `docs/GROUP 9 OOP - Government_Paper.docx`.
The PDF next to it is an older export — see §9.

### 3.1 Problem statement (the four questions the code answers)

1. How can a **HashMap** organize and retrieve concerns efficiently via unique tracking IDs?
2. How can a **PriorityQueue** prioritize concerns by urgency and submission time?
3. How can a **Stack** let admins undo previous actions while recording admin activity?
4. How can an **ArrayList** support filtering and summary report generation?

### 3.2 Scope (features the system MUST have)

| Feature | Description |
|---|---|
| **User Authentication & Roles** | Separate Admin and Citizen access via predefined demo accounts and role-specific menus. |
| **Concern Submission** | Citizen provides name, contact, barangay, concern type, description. Each gets a unique tracking ID + timestamp. |
| **Priority-Based Triage** | PriorityQueue orders by **urgency → submission time → tracking ID**. |
| **Status Tracking** | Lifecycle: SUBMITTED → QUEUED → IN_PROGRESS → RESOLVED / REJECTED. |
| **SLA Monitoring** | EMERGENCY = **2 h**, URGENT = **24 h**, ROUTINE = **72 h**. Overdue concerns flagged. |
| **Administrative Undo** | Stack reverses the latest admin action (status changes, urgency overrides, remarks). |
| **Reports & Filtering** | Summaries by status, barangay, urgency, SLA breach. Filter by reporter, barangay, status, urgency, concern type. |
| **Sample Data** | Preloaded demo records on startup. |

### 3.3 Limitations (intentional — do NOT "fix" these)

1. No database and no persistent storage — RAM only.
2. No GUI, web or mobile client, and no SMS or email notifications.
3. No file uploads and no identity verification.
4. No password encryption or account management (demo password only).
5. Requirement readiness is a **yes/no** answer only.
6. SLA durations and sample data are for **demonstration only**.
7. Undo reverses **only the most recent** admin action per invocation.

### 3.4 OOP concepts the panel will ask about

| Concept | Where |
|---|---|
| **Abstraction** | `Concern` (abstract `department()`, `requiredDocuments()`), `User` (abstract `role()`) |
| **Encapsulation** | `Concern` fields are `private` with getters/setters; only priority, remarks and status are settable |
| **Inheritance** | `Admin`/`Citizen` extend `User`; four `*Concern` classes extend `Concern` |
| **Polymorphism** | `department()` / `requiredDocuments()` overridden per office; `user instanceof Admin` menu dispatch |
| **Enums** | `ConcernCategory`, `Priority`, `Status` (each with labels, `Priority` also carries SLA hours) |
| **Factory** | `ConcernFactory.create()` maps category → subclass |
| **Exception handling** | `InputHelper` — `NumberFormatException` and `NoSuchElementException` handled |
| **Timestamps** | `LocalDateTime` + `DateTimeFormatter` |
| **Audit log** | `List<String>` in `ConcernService`, written by every admin action |

---

## 4. Codebase Map

The whole program is **one file**, `OneCaintaConsole.java`, split into eight numbered
sections in dependency order:

| Section | Classes | Responsibility |
|---|---|---|
| 1. Entry point | `OneCaintaConsole` | builds `Scanner` → `InputHelper` → `ConcernApp` |
| 2. Enums | `ConcernCategory`, `Priority`, `Status` | fixed vocabularies; `Priority` carries SLA hours |
| 3. Users | `User`, `Citizen`, `Admin` | abstract role model |
| 4. Model | `Concern`, 4 subclasses, `ConcernFactory` | data, SLA, history, `TRIAGE_ORDER`, reports |
| 5. Undo | `UndoAction` | immutable snapshot for the Stack |
| 6. Service | `ConcernService` | HashMap, PriorityQueue, Stack, ArrayList, audit log, demo data |
| 7. Input helper | `InputHelper` | defensive Scanner wrapper |
| 8. UI | `ConcernApp` | login, citizen menu, admin menu, tables |

Search for `=====` to jump between sections.

**Editing rules:**

- Keep the section order and the banners; they are the navigation system for a ~1,400-line file.
- One top-level class per section. Do not nest classes.
- Only `OneCaintaConsole` is `public`; every other type is package-private, which is what Java
  requires when several top-level types share one file.
- The UI calls the service, the service uses the model, and the model knows nothing about the
  console. That direction stays even without packages.
- `TRIAGE_ORDER` is `public static final` because `ConcernService` reads it; the other
  package-private types (`UndoAction`, `InputHelper` methods) are internal by convention now,
  not by compiler enforcement.

---

## 5. Invariants — do not break these

### 5.1 Status machine

| Action | Allowed from | Result |
|---|---|---|
| `submit(..., requirementsReady = true)` | — | **QUEUED** (added to triage queue) |
| `submit(..., requirementsReady = false)` | — | **SUBMITTED** |
| `queueConcern()` | SUBMITTED | QUEUED, pushed to queue |
| `processNext()` | queue head | IN_PROGRESS |
| `resolve()` | IN_PROGRESS | RESOLVED |
| `reject()` | SUBMITTED / QUEUED / IN_PROGRESS | REJECTED, removed from queue |
| `overridePriority()` / `addRemarks()` | any open concern | unchanged status |

RESOLVED and REJECTED are **terminal**. A concern only sits in the queue while QUEUED.

### 5.2 SLA

- `Priority` carries the hours: EMERGENCY 2, URGENT 24, ROUTINE 72. **Never change these.**
- The clock starts at `submittedAt`, and `Concern.slaHours()` reads the **current** priority, so
  an urgency override immediately changes the deadline.
- `isOverdue()` returns false for RESOLVED and REJECTED.

### 5.3 Triage order

`Concern.TRIAGE_ORDER`: urgency **weight descending** → `submittedAt` **ascending** → tracking ID
**ascending**. A `PriorityQueue` is only ordered at its head; `contains()` / `remove(Object)` are
O(n) scans. That is acceptable at prototype scale and should be stated honestly if asked.

### 5.4 Undo

- One snapshot per admin action; `undoLast()` pops exactly one.
- Snapshot stores previous status, previous priority, previous remarks, and whether the concern
  was in the queue, so queue membership is restored too.
- Undo is itself appended to the concern history (`UNDO: ...`) and to the audit log. History is
  append-only; never delete entries.
- Demo data is **not** undoable: `seedDemoData()` clears the stack and the audit log at the end.

### 5.5 IDs and lookup

- Format `CNT-%04d`, produced by an incrementing counter that is never reused.
- The six demo records consume `CNT-0001` … `CNT-0006`.
- `find()` trims and upper-cases input, so `cnt-0003` works.

### 5.6 Auto-assigned urgency (citizen submission)

`FLOOD`, `PEACE_ORDER` → EMERGENCY · `ROAD_DAMAGE`, `WASTE`, `HEALTH` → URGENT ·
`STREETLIGHT`, `OTHER` → ROUTINE. Admins may override afterwards.

### 5.7 Demo data

`seedDemoData()` builds six records with **back-dated timestamps** so the SLA report is not
empty on a fresh run. It covers all five statuses, all four concern subclasses, and two
overdue concerns. Do not "simplify" this back to `LocalDateTime.now()` — the panel would never
see an SLA breach.

### 5.8 Accounts and menu ranges

- Admin password `admin123`; demo citizen is Maria Santos (San Juan).
- Citizen menu accepts `0–3`; admin menu accepts `0–9`; login accepts `0–3`.
- Seven barangays: San Juan, San Andres, San Isidro, Sto. Domingo, San Roque, Sta. Rosa, Sto. Niño.

### 5.9 Output formats

- History entry: `[MMM dd, yyyy HH:mm] text`.
- Audit entry: `[MMM dd, yyyy HH:mm:ss] actor | action | CNT-XXXX`.
- Tables use `printf` with fixed widths; `summaryLine()` is the shared row formatter.

---

## 6. Coding Conventions

- **Java 8+** — no `var`, no records, no switch expressions, no text blocks.
- **Standard library only** — no Maven/Gradle, no Gson/Jackson/Lombok/JUnit.
- **Names**: `PascalCase` classes, `camelCase` methods/fields, `UPPER_SNAKE` enum constants.
- **Comments**: Javadoc `/** */` for public classes/methods; `//` for inline logic.
- **Section banners** like `/* ---------- Submission ---------- */` — keep them, they help the panel navigate.
- **Output**: `printf` with aligned columns for tables, `println` for prose.
- **Input**: always through `InputHelper`, never a raw `Scanner` in the UI.
- **Errors**: never crash — catch and re-prompt, or return a message string.
- **No dead code, no `System.exit()` mid-flow.**
- Explicit loops are preferred over streams/`Optional`; a comparator lambda is fine.

---

## 7. What the Student Typically Wants

1. **Feature additions** (new barangay, category, report).
2. **Bug fixes** (undo does not restore X).
3. **Refactoring** (extract a method, rename a field).
4. **Explanations** for defense prep (why HashMap is O(1), why a Stack for undo).
5. **Documentation** (README, class diagram, flowchart).
6. **Test scenarios** (a walkthrough to demo triage).
7. **Code review** against the paper's scope.

When producing code:

- Give the **full file** (or full class if large) — partial edits are hard to paste.
- End with a short **"what changed"** summary.
- **Do not break existing features.** If a request conflicts with §3.3, say so instead of coding it.
- After code changes, the build command is:
  `javac -d out OneCaintaConsole.java`

---

## 8. Do Not Do

- Do not add a database, ORM, JDBC, JSON files, or file I/O for persistence.
- Do not add Swing/JavaFX or any GUI.
- Do not add external libraries.
- Do not add SMS/email hooks.
- Do not rewrite the architecture — this is a student thesis.
- Do not use `Optional`, streams, or advanced functional idioms unless explicitly asked.
- Do not change the SLA hours (2 / 24 / 72).
- Do not remove the demo data or the audit log.
- Do not split the program back into multiple files or reintroduce packages; the instructor
  requires one `.java` file and the repo is built around it.
- Do not rename `OneCaintaConsole` or add a second `public` top-level class.

---

## 9. Known Paper Gaps (paper-side, not code-side)

Flag these, but do not invent content for them:

- Table of Contents is blank.
- **Conceptual Framework**, **Theoretical Framework**, **Hypothesis** and **Significance of the
  Study** headings are empty.
- The **Status** definition was corrected in the `.docx` on 2026-12-01 to read
  "Submitted, Queued, In Progress, Resolved, or Rejected" (it previously said "Open, In Progress,
  Resolved, or Closed", which contradicted the enum). **The PDF is still the older export** and
  must be re-exported from Word.
- Page numbers/cross-references may shift after that edit and should be checked before printing.

---

## 10. Confirmation Checklist

Before writing code, confirm you understand:

- The 4 data structures: HashMap (ID lookup), PriorityQueue (triage), Stack (undo), ArrayList (filters/reports).
- The 4 OOP pillars and where each is implemented (§3.4).
- The SLA values: 2 / 24 / 72 hours.
- The 7 limitations in §3.3.
- The 5 statuses and terminal states.
- The eight-section layout and that the file is edited by hand.

Then ask what the student wants to do next.
