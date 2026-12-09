# One Cainta Console — AI Context Document

Last updated: December 2026 (single-file app plus export, SLA outcomes, queue view and screen-oriented UI)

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
| UI | Console only; numbered screens, read-only detail view, numbered pickers |
| Storage | **In memory only** — lost on exit; explicit text export to `reports/` |
| Export | `BufferedWriter` → `reports/summary.txt`, `concerns.txt`, `audit_log.txt` (menu 10) |
| Entry point | `OneCaintaConsole.main()` |
| Source | one file: `OneCaintaConsole.java`, no packages |
| Build | `run.bat`, or `javac -d out OneCaintaConsole.java` then `java -cp out OneCaintaConsole` |

---

## 3. The Research Paper

Source of truth: `docs/GROUP 9 OOP - Government_Paper.docx`.
The PDF next to it is the current export. Sections 4–5 describe actual code behavior; if the
paper and code differ, the code is the behavior reference and the paper is the requirement reference.

### 3.1 Problem statement (the four questions the code answers)

1. How can a **HashMap** organize and retrieve concerns efficiently via unique tracking IDs?
2. How can a **PriorityQueue** prioritize concerns by urgency, submission time and tracking ID?
3. How can a **Stack** let admins undo previous actions while recording admin activity?
4. How can an **ArrayList** support filtering and summary report generation?

### 3.2 Scope (features the system MUST have)

| Feature | Description |
|---|---|
| **User Authentication & Roles** | Separate Admin and Citizen access via demo credentials (one predefined citizen, one admin password) plus a guest citizen login and role-specific menus. |
| **Concern Submission** | Citizen provides name, contact, barangay, concern type, description. Each gets a unique tracking ID + timestamp. |
| **Priority-Based Triage** | PriorityQueue orders by **urgency → submission time → tracking ID**. |
| **Status Tracking** | Lifecycle: SUBMITTED → QUEUED → IN_PROGRESS → RESOLVED; REJECTED is available from SUBMITTED, QUEUED or IN_PROGRESS. |
| **Concern Viewing & Navigation** | Numbered concern browser and a shared read-only detail view for citizens and administrators; every screen is marked with a number and header instead of clearing the terminal. |
| **SLA Monitoring** | EMERGENCY = **2 h**, URGENT = **24 h**, ROUTINE = **72 h**. Open concerns are flagged when overdue; resolved concerns are reported as on time or late. |
| **Administrative Undo** | Stack reverses the latest admin action (status changes, urgency overrides, remarks). |
| **Reports & Filtering** | Summaries by status, barangay, urgency, SLA breach. Filter by reporter, barangay, status, urgency, concern type. |
| **File Output** | `BufferedWriter` writes the summary, all concern records and the audit log to `reports/` (admin menu 10). |
| **Sample Data** | Preloaded demo records on startup. |

### 3.3 Limitations (intentional — do NOT "fix" these)

1. No database and no automatic persistence — RAM only; explicit text export is allowed and required. Multi-user database transactions are not supported.
2. No GUI, web or mobile client, and no SMS or email notifications.
3. No file uploads and no identity verification.
4. No password encryption or account management (demo password only).
5. Requirement readiness is a **yes/no** answer only.
6. SLA durations and sample data are for **demonstration only**; record accuracy depends on what users enter.
7. Undo reverses **only the most recent** admin action per invocation.

### 3.4 OOP concepts the panel will ask about

| Concept | Where |
|---|---|
| **Abstraction** | `Concern` (abstract `department()`, `requiredDocuments()`), `User` (abstract `role()`) |
| **Encapsulation** | `Concern` fields are `private` with getters/setters; only priority, status, remarks and `resolvedAt` are settable |
| **Inheritance** | `Admin`/`Citizen` extend `User`; four `*Concern` classes extend `Concern` |
| **Polymorphism** | `department()` / `requiredDocuments()` overridden per office; `user instanceof Admin` menu dispatch |
| **Enums** | `ConcernCategory`, `Priority`, `Status` (each with labels, `Priority` also carries SLA hours) |
| **Factory** | `ConcernFactory.create()` maps category → subclass |
| **Exception handling** | `InputHelper` — `NumberFormatException` and `NoSuchElementException` handled; export also catches `IOException` in `ConcernService` |
| **Timestamps** | `LocalDateTime` + `DateTimeFormatter` |
| **Audit log** | `List<String>` in `ConcernService`, written by every successful admin action (failed actions return without logging) |

---

## 4. Codebase Map

The whole program is **one file**, `OneCaintaConsole.java`, split into eight numbered
sections in dependency order:

| Section | Classes | Responsibility |
|---|---|---|
| 1. Entry point | `OneCaintaConsole` | builds `Scanner` → `InputHelper` → `ConcernApp` |
| 2. Enums | `ConcernCategory`, `Priority`, `Status` | fixed vocabularies; `Priority` carries SLA hours |
| 3. Users | `User`, `Citizen`, `Admin` | abstract role model |
| 4. Model | `Concern`, 4 subclasses, `ConcernFactory` | data, SLA (incl. `resolvedAt`), history, `TRIAGE_ORDER`, reports |
| 5. Undo | `UndoAction` | immutable snapshot for the Stack (incl. `resolvedAt`) |
| 6. Service | `ConcernService` | HashMap, PriorityQueue, Stack, ArrayList, audit log, export, demo data |
| 7. Input helper | `InputHelper` | defensive Scanner wrapper |
| 8. UI | `ConcernApp`, `ConsoleScreen` | login, citizen/admin menus, numbered browser, shared detail view, screen markers |

Search for `=====` to jump between sections.

**Editing rules:**

- Keep the section order and the banners; they are the navigation system for a 1,989-line file.
- Group top-level types by section (several in sections 2–4). Do not nest classes.
- Only `OneCaintaConsole` is `public`; every other type is package-private, which is what Java
  requires when several top-level types share one file.
- The UI calls the service, the service uses the model, and the model knows nothing about the
  console. That direction stays even without packages.
- The terminal is never cleared. Every screen uses `ConsoleScreen.begin()/end()`, long output
  calls `ConsoleScreen.pause()`, and the highest screen number is the current one.
- Tables are numbered; selection goes through `pickConcern()`, which accepts a row number or a
  tracking ID.
- `TRIAGE_ORDER` is `public static final` (accessible to `ConcernService`); `UndoAction` and
  `InputHelper` members are package-private and internal by convention. They share the unnamed
  package, so this is not compiler isolation.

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
- `Concern.dueAt()` = `submittedAt + slaHours()`; the detail view shows `Due` and `SLA state`.
- The clock starts at `submittedAt`, and `Concern.slaHours()` reads the **current** priority, so
  an urgency override immediately changes the deadline.
- `isOverdue()` returns false for RESOLVED and REJECTED. RESOLVED concerns are judged by
  `wasResolvedLate()`; REJECTED has no `resolvedAt` and is neither late nor still open.
- `resolve()` stamps `resolvedAt`; undo restores the previous value, including null.

### 5.3 Triage order

`Concern.TRIAGE_ORDER`: urgency **weight descending** → `submittedAt` **ascending** → tracking ID
**ascending**. A `PriorityQueue` is only ordered at its head; `contains()` / `remove(Object)` are
O(n) scans. That is acceptable at prototype scale and should be stated honestly if asked.

### 5.4 Undo

- One snapshot per successful admin action; `undoLast()` pops exactly one.
- Snapshot stores the tracking ID, description, previous status, previous priority, previous
  remarks, previous `resolvedAt`, and whether the concern was in the queue, so queue membership
  is restored too.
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
empty on a fresh run. It covers all five statuses, all four concern subclasses, two
overdue concerns and one resolved-late concern. Do not "simplify" this back to
`LocalDateTime.now()` — the panel would never see an SLA breach.

### 5.8 Accounts and menu ranges

- Admin password `admin123`; demo citizen is Maria Santos (San Juan).
- Citizen menu accepts `0–3`; admin menu accepts `0–10`; login accepts `0–3`. Top-level menus
  also accept `?` for help.
- Seven barangays: San Juan, San Andres, San Isidro, Sto. Domingo, San Roque, Sta. Rosa, Sto. Niño.

### 5.9 Output formats

- History entry: `[MMM dd, yyyy HH:mm] text`.
- Audit entry: `[MMM dd, yyyy HH:mm:ss] actor | action | CNT-XXXX`.
- Screen header: `>> LATEST SCREEN n | title | subtitle`; footer: `[SCREEN n] hint`.
- Tables have a `#` column; select by row number or tracking ID.
- `detailReport()` shows `Due`, `SLA state` and an optional `Queue` line; the exported
  `concerns.txt` has the same fields but no queue line.
- Tables use `printf` with fixed widths; `summaryLine()` is the shared row formatter for normal
  tables (the triage console formats its own rows).

### 5.10 Export

- Menu 10 calls `exportReports()`, writing `reports/summary.txt`, `reports/concerns.txt` and
  `reports/audit_log.txt` with `BufferedWriter` (UTF-8), overwriting on each run.
- Export is one-way; the console cannot reload exported files.
- Export failures return a message; they never crash the console.
- Export does not modify in-memory records or the audit log; it is not itself audited.
- `reports/` is gitignored; never commit exported files.

### 5.11 UI and navigation

- Every screen starts with `>> LATEST SCREEN n | title | subtitle` and ends with
  `[SCREEN n] hint`. The highest number is the current screen.
- The terminal is never cleared; older screens remain in the scrollback. Do not add `cls` or
  ANSI clear codes.
- `?` opens the help screen from the top-level menus; `0` backs out or logs out.
- Tables are numbered. `pickConcern()` accepts a row number or a tracking ID from the displayed list.
- `showConcernDetail()` is shared by citizens and administrators. Citizens see it read-only;
  administrators get an `Update this concern` shortcut only for open concerns.
- `submitConcern()` shows a preview and creates nothing until the user chooses Submit.
- Reports, the audit log and export pause with `Press Enter to continue...`. Citizen detail
  views pause; admin detail ends with an Update or Back prompt.

---

## 6. Coding Conventions

- **Java 8+** — no `var`, no records, no switch expressions, no text blocks.
- **Standard library only** — no Maven/Gradle, no Gson/Jackson/Lombok/JUnit.
- **Names**: `PascalCase` classes, `camelCase` methods/fields, `UPPER_SNAKE` enum constants.
- **Comments**: Javadoc `/** */` for public classes/methods; `//` for inline logic.
- **Section banners** like `/* ---------- Submission ---------- */` — keep them, they help the panel navigate.
- **Output**: `printf` with aligned columns for tables, `println` for prose. Wrap screens with
  `ConsoleScreen.begin()` / `end()`; long output ends with `ConsoleScreen.pause()`. Never clear
  the terminal.
- **Input**: always through `InputHelper`, never a raw `Scanner` in the UI. Top-level menus use
  `readMenuChoice()` (`?` = help); the admin password uses `readPassword()`.
- **Errors**: never crash — catch and re-prompt, or return a message string.
- **No dead code, no `System.exit()` mid-flow.**
- Explicit loops are preferred over streams/`Optional`; a comparator lambda is fine.

---

## 7. What the Student Typically Wants

1. **Feature additions** (new barangay, category, report).
2. **Bug fixes** (undo does not restore X).
3. **Refactoring** (extract a method, rename a field).
4. **Explanations** for defense prep (why HashMap lookup is average O(1), why a Stack for undo).
5. **Documentation** (README, class diagram, flowchart).
6. **Test scenarios** (a walkthrough to demo triage).
7. **Code review** against the paper's scope.
8. **UI/QoL refinements** (screen markers, numbered browser, detail view, submit preview).

When producing code:

- Give the **full file** (or full class if large) — partial edits are hard to paste.
- End with a short **"what changed"** summary.
- **Do not break existing features.** If a request conflicts with §3.3, say so instead of coding it.
- After code changes, the build command is:
  `javac -d out OneCaintaConsole.java`

---

## 8. Do Not Do

- Do not add a database, ORM, JDBC, or JSON persistence. Explicit `BufferedWriter` export to
  `reports/` is required by the paper and already implemented.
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

## 9. Paper Status (kept in sync with the code)

The paper in `docs/` is the current revision:

- The ToC lists only 1.1 Background, 1.2 Statement, 1.3 Scope and Delimitation and 1.4 Definition
  of Terms. The four sections (Conceptual Framework, Theoretical Framework, Hypothesis,
  Significance) were **deliberately removed** by the group; do not re-add them to the ToC without
  real content.
- The **Status** definition reads "Submitted, Queued, In Progress, Resolved, or Rejected".
- The Scope now includes **Concern Viewing and Navigation**: a numbered browser, shared
  read-only detail view for citizens and administrators, and screen markers.
- **File Output** is implemented (`BufferedWriter`, menu 10), and the Limitations paragraph is
  accurate.
- The title page reads "December 2026" and the ToC page numbers match the exported PDF.

Any further paper edit must be followed by a Word export so the PDF stays current.

---

## 10. Confirmation Checklist

Before writing code, confirm you understand:

- The 4 data structures: HashMap (ID lookup), PriorityQueue (triage), Stack (undo), ArrayList (filters/reports).
- The 4 OOP pillars and where each is implemented (§3.4).
- The SLA values: 2 / 24 / 72 hours.
- The 7 limitations in §3.3.
- The 5 statuses and terminal states.
- The screen frame: `ConsoleScreen` headers/footers, no clearing, pauses, and `?` help.
- The numbered picker and the shared read-only detail view for citizens and administrators.
- The submit preview before `service.submit()`.
- The export contract (menu 10 → `reports/`) and the `resolvedAt` SLA outcomes.
- The eight-section layout and that the file is edited by hand.

Then ask what the student wants to do next.
