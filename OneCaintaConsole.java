/* ==================================================================
   ONE CAINTA CONSOLE - Citizen Concern Tracker
   Java OOP + Data Structures | Municipality of Cainta, Rizal

   BUILD     javac OneCaintaConsole.java
             java OneCaintaConsole

   CONTENTS
     1. Entry point ..... OneCaintaConsole.main()
     2. Enums ........... ConcernCategory, Priority, Status
     3. Users ........... User, Citizen, Admin
     4. Model ........... Concern + 4 subclasses + ConcernFactory
     5. Undo ............ UndoAction
     6. Service ......... ConcernService
     7. Input helper .... InputHelper
     8. UI .............. ConcernApp

   QUICK REFERENCE
     Barangays ....... ConcernApp.BARANGAYS
     Categories ...... ConcernCategory
     SLA hours ....... Priority
     Demo records .... ConcernService.seedDemoData()
     Export reports .. ConcernService.exportReports()
     Admin password .. ConcernApp.login()

   Sections are in dependency order. Search for "=====" to jump
   between them.

   Aligned with the research proposal:
     - HashMap<String, Concern>  -> lookup by tracking ID
     - PriorityQueue<Concern>    -> urgency, then submission time, then ID
     - Stack<UndoAction>         -> undo administrative actions
     - ArrayList<Concern>        -> filtering and reports
     - SLA: EMERGENCY 2h, URGENT 24h, ROUTINE 72h
   ================================================================== */

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.PriorityQueue;
import java.util.Scanner;
import java.util.Stack;
import java.util.TreeMap;

/* ==================== 1. ENTRY POINT ==================== */

/**
 * Entry point for One Cainta Console.
 *
 * <p>Wires the console input helper to the application object and starts the
 * session loop.</p>
 */
public class OneCaintaConsole {

    public static void main(String[] args) {
        InputHelper in = new InputHelper(new Scanner(System.in));
        new ConcernApp(in).run();
    }
}

/* ==================== 2. ENUMS ==================== */

/**
 * The kinds of concerns a citizen can file.
 *
 * <p>Each constant carries a display label so the console never prints raw
 * enum names in citizen-facing text.</p>
 */
enum ConcernCategory {

    ROAD_DAMAGE("Road Damage"),
    WASTE("Waste & Garbage"),
    FLOOD("Flooding"),
    STREETLIGHT("Broken Streetlight"),
    PEACE_ORDER("Peace & Order"),
    HEALTH("Health & Sanitation"),
    OTHER("Other");

    private final String label;

    ConcernCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

/**
 * Urgency levels and the SLA hours attached to each one.
 *
 * <p>{@code weight} is what the PriorityQueue comparator sorts on: a higher
 * weight is served first. {@code slaHours} is the deadline used by
 * {@link Concern#isOverdue()} and must stay aligned with the research paper
 * (EMERGENCY 2h, URGENT 24h, ROUTINE 72h).</p>
 */
enum Priority {

    EMERGENCY(3, "Emergency", 2),
    URGENT(2, "Urgent", 24),
    ROUTINE(1, "Routine", 72);

    private final int weight;
    private final String label;
    private final int slaHours;

    Priority(int weight, String label, int slaHours) {
        this.weight = weight;
        this.label = label;
        this.slaHours = slaHours;
    }

    public int getWeight() {
        return weight;
    }

    public String getLabel() {
        return label;
    }

    public int getSlaHours() {
        return slaHours;
    }
}

/**
 * Lifecycle stages of a concern, in the order the paper defines them:
 * SUBMITTED -> QUEUED -> IN_PROGRESS -> RESOLVED / REJECTED.
 *
 * <p>RESOLVED and REJECTED are terminal: no further admin update is allowed
 * once a concern reaches either one.</p>
 */
enum Status {

    SUBMITTED("Submitted"),
    QUEUED("Queued"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved"),
    REJECTED("Rejected");

    private final String label;

    Status(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

/* ==================== 3. USERS ==================== */

/**
 * Abstract base class for anyone who logs into the console.
 *
 * <p>Abstraction: the base type never decides what a role can do. It only
 * guarantees that every user has a name and can describe its role, while
 * {@link Citizen} and {@link Admin} supply their own menus at runtime.</p>
 *
 * <p>The three fields are {@code protected final} rather than private because
 * subclasses are the only intended readers and the values never change after
 * construction.</p>
 */
abstract class User {

    protected final String name;
    protected final String contact;
    protected final String barangay;

    protected User(String name, String contact, String barangay) {
        this.name = name;
        this.contact = contact;
        this.barangay = barangay;
    }

    /** Human-readable role name shown in the console header. */
    public abstract String role();

    public String getName() { return name; }

    public String getContact() { return contact; }

    public String getBarangay() { return barangay; }
}

/**
 * A resident who files and tracks concerns.
 */
class Citizen extends User {

    public Citizen(String name, String contact, String barangay) {
        super(name, contact, barangay);
    }

    @Override
    public String role() {
        return "Citizen";
    }
}

/**
 * A municipal staff member who triages and updates concerns.
 *
 * <p>Admins have no contact number or barangay in this prototype, so the
 * placeholder "-" keeps the inherited fields valid without inventing data.</p>
 */
class Admin extends User {

    public Admin(String name) {
        super(name, "-", "-");
    }

    @Override
    public String role() {
        return "Administrator";
    }
}

/* ==================== 4. MODEL ==================== */

/**
 * Abstract base class for every citizen concern.
 *
 * <p>Holds the data that all concern types share (tracking ID, reporter,
 * barangay, urgency, status, remarks and history) and forces every subclass to
 * declare the office that handles it and the documents a citizen must
 * prepare.</p>
 *
 * <p><b>Abstraction + Encapsulation:</b> fields are private and only the three
 * values an administrator may legitimately change (priority, remarks, status)
 * expose setters.</p>
 */
abstract class Concern {

    /** Display format used in reports and history entries. */
    protected static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

    /**
     * Triage order used by the PriorityQueue:
     * <ol>
     *   <li>urgency weight, highest first,</li>
     *   <li>then submission time, oldest first,</li>
     *   <li>then tracking ID, so ties are always resolved the same way.</li>
     * </ol>
     */
    public static final Comparator<Concern> TRIAGE_ORDER = (a, b) -> {
        int byPriority = Integer.compare(b.getPriority().getWeight(), a.getPriority().getWeight());
        if (byPriority != 0) return byPriority;
        int byTime = a.getSubmittedAt().compareTo(b.getSubmittedAt());
        if (byTime != 0) return byTime;
        return a.getTrackingId().compareTo(b.getTrackingId());
    };

    private final String trackingId;
    private final String reporterName;
    private final String contact;
    private final String barangay;
    private final ConcernCategory category;
    private final String description;
    private final LocalDateTime submittedAt;

    // Mutable state that administrators can change (and undo).
    private Priority priority;
    private String remarks = "";
    private Status status = Status.SUBMITTED;
    private LocalDateTime resolvedAt;      // set when the concern is resolved

    /** Append-only activity trail for this concern. */
    private final List<String> history = new ArrayList<>();

    protected Concern(String id, String name, String contact, String barangay,
                      ConcernCategory category, String description, Priority priority,
                      LocalDateTime submittedAt) {
        this.trackingId = id;
        this.reporterName = name;
        this.contact = contact;
        this.barangay = barangay;
        this.category = category;
        this.description = description;
        this.priority = priority;
        this.submittedAt = submittedAt;
    }

    /* ---------- Polymorphic behaviour: each office sets its own rules ---------- */

    /** The office that owns this kind of concern. */
    public abstract String department();

    /** Documents the citizen must prepare before the concern can be queued. */
    public abstract List<String> requiredDocuments();

    /* ---------- SLA ---------- */

    /** SLA limit in hours, taken from the concern's current urgency. */
    public int slaHours() {
        return priority.getSlaHours();
    }

    /** True when the concern is still open and has passed its SLA deadline. */
    public boolean isOverdue() {
        if (status == Status.RESOLVED || status == Status.REJECTED) return false;
        return LocalDateTime.now().isAfter(submittedAt.plusHours(slaHours()));
    }

    /** True when the concern was resolved after its SLA deadline. */
    public boolean wasResolvedLate() {
        if (resolvedAt == null) return false;
        return resolvedAt.isAfter(submittedAt.plusHours(slaHours()));
    }

    /** Human-readable age since submission, for example {@code "26h 14m"}. */
    public String elapsedText() {
        long minutes = Duration.between(submittedAt, LocalDateTime.now()).toMinutes();
        if (minutes < 0) minutes = 0;
        return String.format("%dh %02dm", minutes / 60, minutes % 60);
    }

    /* ---------- History ---------- */

    /** Appends a timestamped history entry using the current time. */
    public void addHistory(String entry) {
        addHistory(entry, LocalDateTime.now());
    }

    /** Appends a timestamped history entry at an explicit time (used by demo data). */
    public void addHistory(String entry, LocalDateTime at) {
        history.add("[" + at.format(FMT) + "] " + entry);
    }

    /* ---------- Output helpers ---------- */

    /** Full record shown when a concern is opened. */
    public String detailReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("-------------------------------------------------\n");
        sb.append("Tracking ID : ").append(trackingId).append('\n');
        sb.append("Category    : ").append(category.getLabel()).append('\n');
        sb.append("Urgency     : ").append(priority.getLabel()).append('\n');
        sb.append("Status      : ").append(status.getLabel());
        if (isOverdue()) sb.append("   (BEYOND SLA)");
        sb.append('\n');
        sb.append("Barangay    : ").append(barangay).append('\n');
        sb.append("Reporter    : ").append(reporterName).append(" (").append(contact).append(")\n");
        sb.append("Submitted   : ").append(submittedAt.format(FMT)).append('\n');
        sb.append("Office      : ").append(department()).append('\n');
        sb.append("SLA         : ").append(slaHours()).append(" hour(s) by urgency\n");
        sb.append("Elapsed     : ").append(elapsedText()).append('\n');
        if (resolvedAt != null) {
            sb.append("Resolved    : ").append(resolvedAt.format(FMT));
            sb.append(wasResolvedLate() ? "   (BEYOND SLA)" : "   (within SLA)");
            sb.append('\n');
        }
        sb.append("Description : ").append(description).append('\n');
        sb.append("Requirements: ").append(String.join(", ", requiredDocuments())).append('\n');
        sb.append("Remarks     : ").append(remarks.isEmpty() ? "(none)" : remarks).append('\n');
        sb.append("History:\n");
        for (String h : history) sb.append("   - ").append(h).append('\n');
        sb.append("-------------------------------------------------");
        return sb.toString();
    }

    /** One row of the console tables. */
    public String summaryLine() {
        return String.format("%-10s %-20s %-10s %-13s %-13s",
                trackingId, category.getLabel(), priority.name(), status.getLabel(), barangay);
    }

    /* ---------- Getters / setters ---------- */

    public String getTrackingId() { return trackingId; }

    public String getReporterName() { return reporterName; }

    public String getContact() { return contact; }

    public String getBarangay() { return barangay; }

    public ConcernCategory getCategory() { return category; }

    public String getDescription() { return description; }

    public Priority getPriority() { return priority; }

    public void setPriority(Priority p) { this.priority = p; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }

    public Status getStatus() { return status; }

    public void setStatus(Status s) { this.status = s; }

    public LocalDateTime getResolvedAt() { return resolvedAt; }

    public void setResolvedAt(LocalDateTime at) { this.resolvedAt = at; }

    public String getRemarks() { return remarks; }

    public void setRemarks(String r) { this.remarks = r; }
}

/**
 * Concerns handled by the City Engineering Office
 * (road damage, broken streetlights).
 */
class EngineeringConcern extends Concern {

    public EngineeringConcern(String id, String name, String contact, String barangay,
                              ConcernCategory category, String description, Priority priority,
                              LocalDateTime submittedAt) {
        super(id, name, contact, barangay, category, description, priority, submittedAt);
    }

    @Override
    public String department() {
        return "City Engineering Office";
    }

    @Override
    public List<String> requiredDocuments() {
        return Arrays.asList("Photo of damage", "Exact location", "Barangay endorsement");
    }
}

/**
 * Concerns handled by the City Environment &amp; Sanitation Office
 * (waste collection, health and sanitation).
 */
class SanitationConcern extends Concern {

    public SanitationConcern(String id, String name, String contact, String barangay,
                             ConcernCategory category, String description, Priority priority,
                             LocalDateTime submittedAt) {
        super(id, name, contact, barangay, category, description, priority, submittedAt);
    }

    @Override
    public String department() {
        return "City Environment & Sanitation Office";
    }

    @Override
    public List<String> requiredDocuments() {
        return Arrays.asList("Photo of issue", "Location sketch", "Preferred pickup time");
    }
}

/**
 * Concerns handled by the MDRRMO / Barangay Dispatch
 * (flooding, peace and order).
 */
class EmergencyConcern extends Concern {

    public EmergencyConcern(String id, String name, String contact, String barangay,
                            ConcernCategory category, String description, Priority priority,
                            LocalDateTime submittedAt) {
        super(id, name, contact, barangay, category, description, priority, submittedAt);
    }

    @Override
    public String department() {
        return "MDRRMO / Barangay Dispatch";
    }

    @Override
    public List<String> requiredDocuments() {
        return Arrays.asList("Incident narrative", "Nearest landmark", "Contact number");
    }
}

/**
 * Fallback concern type for requests that do not belong to a specific office.
 * Handled by the One Cainta Help Desk.
 */
class GeneralConcern extends Concern {

    public GeneralConcern(String id, String name, String contact, String barangay,
                          ConcernCategory category, String description, Priority priority,
                          LocalDateTime submittedAt) {
        super(id, name, contact, barangay, category, description, priority, submittedAt);
    }

    @Override
    public String department() {
        return "One Cainta Help Desk";
    }

    @Override
    public List<String> requiredDocuments() {
        return Arrays.asList("Valid ID", "Short narration");
    }
}

/**
 * Factory that maps a category to the concern subclass that owns it.
 *
 * <p>Keeping the mapping in one place means the UI and the service never need
 * to know which concrete class to build, and adding a new category only
 * requires a new case here.</p>
 */
final class ConcernFactory {

    private ConcernFactory() {
        // Utility class: never instantiated.
    }

    /**
     * Builds the correct {@link Concern} subclass for the given category.
     *
     * @param submittedAt the filing time (normally "now"; demo data may back-date it)
     */
    public static Concern create(ConcernCategory cat, String id, String name, String contact,
                                 String barangay, String description, Priority priority,
                                 LocalDateTime submittedAt) {
        switch (cat) {
            case ROAD_DAMAGE:
            case STREETLIGHT: return new EngineeringConcern(id, name, contact, barangay, cat, description, priority, submittedAt);
            case WASTE:
            case HEALTH:      return new SanitationConcern(id, name, contact, barangay, cat, description, priority, submittedAt);
            case FLOOD:
            case PEACE_ORDER: return new EmergencyConcern(id, name, contact, barangay, cat, description, priority, submittedAt);
            default:          return new GeneralConcern(id, name, contact, barangay, cat, description, priority, submittedAt);
        }
    }
}

/* ==================== 5. UNDO SNAPSHOT ==================== */

/**
 * Immutable snapshot of the values an administrator can change, pushed onto the
 * undo Stack before every admin action.
 *
 * <p>Package-private on purpose: only {@link ConcernService} creates and reads
 * snapshots, so the UI cannot fabricate an undo entry.</p>
 */
class UndoAction {

    final String trackingId;
    final String description;

    final Status previousStatus;
    final Priority previousPriority;
    final String previousRemarks;
    final LocalDateTime previousResolvedAt;

    /** Whether the concern was inside the triage queue before the action. */
    final boolean wasInQueue;

    UndoAction(String trackingId, String description, Status previousStatus,
               Priority previousPriority, String previousRemarks,
               LocalDateTime previousResolvedAt, boolean wasInQueue) {
        this.trackingId = trackingId;
        this.description = description;
        this.previousStatus = previousStatus;
        this.previousPriority = previousPriority;
        this.previousRemarks = previousRemarks;
        this.previousResolvedAt = previousResolvedAt;
        this.wasInQueue = wasInQueue;
    }
}

/* ==================== 6. SERVICE ==================== */

/**
 * Business logic for One Cainta Console. The UI only renders what this class
 * returns; every rule lives here.
 *
 * <p><b>Data structures used (and why):</b></p>
 * <ul>
 *   <li>{@link HashMap} {@code byId} - O(1) retrieval by tracking ID, which is
 *       the problem statement's first question.</li>
 *   <li>{@link PriorityQueue} {@code triageQueue} - always exposes the most
 *       urgent open concern at its head. Note that only {@code peek}/{@code poll}
 *       are O(log n); {@code contains}/{@code remove(Object)} scan the backing
 *       heap and are O(n), which is fine at prototype scale.</li>
 *   <li>{@link Stack} {@code undoStack} - last-in, first-out snapshots so the
 *       newest admin action is the first one reversed.</li>
 *   <li>{@link ArrayList} {@code all} and {@code auditLog} - ordered storage
 *       used by filtering and report generation.</li>
 * </ul>
 */
class ConcernService {

    private static final DateTimeFormatter LOG_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm:ss");

    /** Primary index: tracking ID -> concern. */
    private final Map<String, Concern> byId = new HashMap<>();

    /** Insertion-ordered master list used by filters and reports. */
    private final List<Concern> all = new ArrayList<>();

    /** Pending concerns, ordered by urgency -> submission time -> ID. */
    private final PriorityQueue<Concern> triageQueue = new PriorityQueue<>(Concern.TRIAGE_ORDER);

    /** Most recent admin action on top. */
    private final Stack<UndoAction> undoStack = new Stack<>();

    /** Human-readable record of every administrative action. */
    private final List<String> auditLog = new ArrayList<>();

    private int idCounter = 0;

    /* ---------- Submission ---------- */

    /**
     * Records a new concern filed by a citizen.
     *
     * <p>A concern whose requirements are already complete is queued straight
     * away; otherwise it stays SUBMITTED until an admin verifies the
     * requirements with {@link #queueConcern(String, String)}.</p>
     */
    public Concern submit(ConcernCategory category, String name, String contact, String barangay,
                          String description, Priority priority, boolean requirementsReady) {
        LocalDateTime now = LocalDateTime.now();
        Concern c = register(category, name, contact, barangay, description, priority, now);

        if (requirementsReady) {
            c.setStatus(Status.QUEUED);
            c.addHistory("Requirements complete - queued for triage", now);
            triageQueue.add(c);
        } else {
            c.addHistory("Waiting for missing requirements", now);
        }
        return c;
    }

    /** HashMap lookup by tracking ID, tolerant of casing and stray spaces. */
    public Concern find(String id) {
        return id == null ? null : byId.get(id.trim().toUpperCase());
    }

    /* ---------- Admin actions ---------- */

    /** Moves a SUBMITTED concern into the triage queue once requirements exist. */
    public String queueConcern(String id, String actor) {
        Concern c = find(id);
        if (c == null) return "No concern found.";
        if (c.getStatus() != Status.SUBMITTED)
            return "Only SUBMITTED concerns can be queued. Current: " + c.getStatus().getLabel() + ".";

        UndoAction a = snapshot(c, "Queue concern");
        c.setStatus(Status.QUEUED);
        c.addHistory("Requirements confirmed - queued for triage");
        triageQueue.add(c);
        undoStack.push(a);
        log(actor, "Queued concern", c);
        return id + " is now QUEUED.";
    }

    /** Pulls the highest-priority queued concern and starts work on it. */
    public Concern processNext(String actor) {
        Concern c = triageQueue.peek();
        if (c == null) return null;

        UndoAction a = snapshot(c, "Process from queue");
        triageQueue.poll();
        c.setStatus(Status.IN_PROGRESS);
        c.addHistory("Assigned to " + c.department());
        undoStack.push(a);
        log(actor, "Processed from queue", c);
        return c;
    }

    /** Closes an IN_PROGRESS concern as resolved. */
    public String resolve(String id, String actor) {
        Concern c = find(id);
        if (c == null) return "No concern found.";
        if (c.getStatus() != Status.IN_PROGRESS)
            return "Only IN_PROGRESS concerns can be resolved. Current: " + c.getStatus().getLabel() + ".";

        UndoAction a = snapshot(c, "Resolve concern");
        LocalDateTime now = LocalDateTime.now();
        c.setStatus(Status.RESOLVED);
        c.setResolvedAt(now);
        c.addHistory("Marked as RESOLVED", now);
        undoStack.push(a);
        log(actor, "Resolved concern", c);
        return id + " marked RESOLVED.";
    }

    /** Closes a concern as rejected; allowed from SUBMITTED, QUEUED or IN_PROGRESS. */
    public String reject(String id, String reason, String actor) {
        Concern c = find(id);
        if (c == null) return "No concern found.";
        if (c.getStatus() == Status.RESOLVED || c.getStatus() == Status.REJECTED)
            return "Concern is already closed.";

        UndoAction a = snapshot(c, "Reject concern");
        c.setStatus(Status.REJECTED);
        c.addHistory("Rejected: " + reason);
        triageQueue.remove(c);
        undoStack.push(a);
        log(actor, "Rejected concern: " + reason, c);
        return id + " rejected.";
    }

    /** Changes urgency and re-inserts the concern so triage order refreshes. */
    public String overridePriority(String id, Priority p, String actor) {
        Concern c = find(id);
        if (c == null) return "No concern found.";
        if (c.getStatus() == Status.RESOLVED || c.getStatus() == Status.REJECTED)
            return "Cannot change urgency of a closed concern.";
        if (c.getPriority() == p)
            return "Urgency is already " + p.getLabel() + ".";

        UndoAction a = snapshot(c, "Override urgency to " + p.getLabel());
        boolean wasQueued = triageQueue.remove(c);
        c.setPriority(p);
        if (wasQueued) triageQueue.add(c);
        c.addHistory("Urgency overridden to " + p.getLabel());
        undoStack.push(a);
        log(actor, "Urgency -> " + p.getLabel(), c);
        return id + " urgency set to " + p.getLabel() + ".";
    }

    /** Replaces the admin remark on a concern. */
    public String addRemarks(String id, String remarks, String actor) {
        Concern c = find(id);
        if (c == null) return "No concern found.";
        if (c.getStatus() == Status.RESOLVED || c.getStatus() == Status.REJECTED)
            return "Cannot add remarks to a closed concern.";

        UndoAction a = snapshot(c, "Add remark");
        c.setRemarks(remarks);
        c.addHistory("Admin remark: " + remarks);
        undoStack.push(a);
        log(actor, "Added remark", c);
        return "Remark saved for " + id + ".";
    }

    /**
     * Reverses the most recent administrative action.
     *
     * <p>Only one action is reversed per invocation, as stated in the paper's
     * limitations. The undo itself is still written to the audit log and to the
     * concern's history, so the trail is never silently rewritten.</p>
     */
    public String undoLast(String actor) {
        if (undoStack.isEmpty()) return "Nothing to undo.";
        UndoAction a = undoStack.pop();
        Concern c = byId.get(a.trackingId);
        if (c == null) return "Concern no longer exists.";

        triageQueue.remove(c);
        c.setStatus(a.previousStatus);
        c.setPriority(a.previousPriority);
        c.setRemarks(a.previousRemarks);
        c.setResolvedAt(a.previousResolvedAt);
        if (a.wasInQueue) triageQueue.add(c);

        c.addHistory("UNDO: " + a.description);
        log(actor, "Undo: " + a.description, c);
        return "Undone: " + a.description + " | " + c.getTrackingId()
                + " -> " + a.previousStatus.getLabel();
    }

    /* ---------- Internal helpers ---------- */

    /**
     * Creates a concern, records its submission history and indexes it.
     *
     * <p>Citizen submissions and demo records both go through here, so the
     * tracking-ID counter is only ever advanced in one place.</p>
     */
    private Concern register(ConcernCategory category, String name, String contact,
                             String barangay, String description, Priority priority,
                             LocalDateTime submittedAt) {
        String id = String.format("CNT-%04d", ++idCounter);
        Concern c = ConcernFactory.create(category, id, name, contact, barangay, description,
                priority, submittedAt);
        c.addHistory("Concern submitted by " + name, submittedAt);
        byId.put(id, c);
        all.add(c);
        return c;
    }

    /** Captures the undoable state before an admin action is applied. */
    private UndoAction snapshot(Concern c, String description) {
        return new UndoAction(c.getTrackingId(), description, c.getStatus(), c.getPriority(),
                c.getRemarks(), c.getResolvedAt(), triageQueue.contains(c));
    }

    private void log(String actor, String action, Concern c) {
        auditLog.add("[" + LocalDateTime.now().format(LOG_FMT) + "] "
                + actor + " | " + action + " | " + c.getTrackingId());
    }

    /* ---------- Queries ---------- */

    public int queueSize() { return triageQueue.size(); }

    public Concern peekQueue() { return triageQueue.peek(); }

    /** Returns up to {@code limit} queued concerns, in triage order. */
    public List<Concern> queueSnapshot(int limit) {
        List<Concern> copy = new ArrayList<>(triageQueue);
        copy.sort(Concern.TRIAGE_ORDER);
        if (copy.size() > limit) {
            return new ArrayList<>(copy.subList(0, limit));
        }
        return copy;
    }

    public int undoDepth() { return undoStack.size(); }

    /** Master list. Treat as read-only outside the service. */
    public List<Concern> all() { return all; }

    /** Audit trail. Treat as read-only outside the service. */
    public List<String> auditLog() { return auditLog; }

    public List<Concern> byReporter(String name) {
        List<Concern> result = new ArrayList<>();
        for (Concern c : all) {
            if (c.getReporterName().equalsIgnoreCase(name)) result.add(c);
        }
        return result;
    }

    /**
     * ArrayList-based filtering by any combination of criteria.
     * A {@code null} argument means "do not filter on this field".
     */
    public List<Concern> filter(String barangay, Status status, Priority priority,
                                ConcernCategory category, String reporter) {
        List<Concern> result = new ArrayList<>();
        for (Concern c : all) {
            if (barangay != null && !c.getBarangay().equalsIgnoreCase(barangay)) continue;
            if (status != null && c.getStatus() != status) continue;
            if (priority != null && c.getPriority() != priority) continue;
            if (category != null && c.getCategory() != category) continue;
            if (reporter != null && !c.getReporterName().equalsIgnoreCase(reporter)) continue;
            result.add(c);
        }
        return result;
    }

    /* ---------- Reports ---------- */

    /** Counts by status, urgency, barangay and the current SLA breaches. */
    public String summaryReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("\n========= SUMMARY REPORT =========\n");
        sb.append("Total concerns : ").append(all.size()).append('\n');
        sb.append("In triage queue: ").append(triageQueue.size()).append('\n');

        Map<Status, Integer> byStatus = new EnumMap<>(Status.class);
        for (Status s : Status.values()) byStatus.put(s, 0);
        for (Concern c : all) {
            Status s = c.getStatus();
            byStatus.put(s, byStatus.get(s) + 1);
        }
        sb.append("\nBy status:\n");
        for (Status s : Status.values()) {
            sb.append(String.format("  %-13s %d%n", s.getLabel(), byStatus.get(s)));
        }

        Map<Priority, Integer> byPriority = new EnumMap<>(Priority.class);
        for (Priority p : Priority.values()) byPriority.put(p, 0);
        for (Concern c : all) {
            Priority p = c.getPriority();
            byPriority.put(p, byPriority.get(p) + 1);
        }
        sb.append("\nBy urgency:\n");
        for (Priority p : Priority.values()) {
            sb.append(String.format("  %-13s %d%n", p.getLabel(), byPriority.get(p)));
        }

        // TreeMap keeps the barangay breakdown alphabetical for a readable report.
        Map<String, Integer> byBarangay = new TreeMap<>();
        for (Concern c : all) {
            String b = c.getBarangay();
            byBarangay.put(b, byBarangay.getOrDefault(b, 0) + 1);
        }
        sb.append("\nBy barangay:\n");
        for (Map.Entry<String, Integer> e : byBarangay.entrySet()) {
            sb.append(String.format("  %-13s %d%n", e.getKey(), e.getValue()));
        }

        int onTime = 0;
        int late = 0;
        int stillOpen = 0;
        for (Concern c : all) {
            if (c.getResolvedAt() != null) {
                if (c.wasResolvedLate()) late++;
                else onTime++;
            } else if (c.getStatus() != Status.REJECTED) {
                stillOpen++;
            }
        }
        sb.append("\nSLA outcomes:\n");
        sb.append(String.format("  %-13s %d%n", "On time", onTime));
        sb.append(String.format("  %-13s %d%n", "Resolved late", late));
        sb.append(String.format("  %-13s %d%n", "Still open", stillOpen));

        sb.append("\nBeyond SLA:\n");
        boolean any = false;
        for (Concern c : all) {
            if (c.isOverdue()) {
                any = true;
                sb.append("  - ").append(c.getTrackingId())
                  .append(" | ").append(c.getCategory().getLabel())
                  .append(" | ").append(c.getPriority().getLabel())
                  .append(" | elapsed ").append(c.elapsedText()).append('\n');
            }
        }
        if (!any) sb.append("  (none)\n");
        sb.append("==================================\n");
        return sb.toString();
    }

    /* ---------- Export ---------- */

    /**
     * Writes the summary report, every concern record and the audit log into
     * the reports folder using BufferedWriter, as described in the paper.
     */
    public String exportReports() {
        File dir = new File("reports");
        if (!dir.exists() && !dir.mkdirs()) {
            return "Could not create the reports folder.";
        }
        try {
            writeSummaryFile(new File(dir, "summary.txt"));
            writeConcernsFile(new File(dir, "concerns.txt"));
            writeAuditFile(new File(dir, "audit_log.txt"));
        } catch (IOException e) {
            return "Export failed: " + e.getMessage();
        }
        return "Exported summary.txt, concerns.txt and audit_log.txt to "
                + dir.getAbsolutePath();
    }

    private void writeSummaryFile(File file) throws IOException {
        BufferedWriter w = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(file), "UTF-8"));
        try {
            w.write(summaryReport());
        } finally {
            w.close();
        }
    }

    private void writeConcernsFile(File file) throws IOException {
        BufferedWriter w = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(file), "UTF-8"));
        try {
            w.write("ONE CAINTA CONSOLE - CONCERN RECORDS\n\n");
            for (Concern c : all) {
                w.write(c.detailReport());
                w.write("\n\n");
            }
        } finally {
            w.close();
        }
    }

    private void writeAuditFile(File file) throws IOException {
        BufferedWriter w = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(file), "UTF-8"));
        try {
            w.write("ONE CAINTA CONSOLE - AUDIT LOG\n\n");
            if (auditLog.isEmpty()) {
                w.write("(no administrative actions yet)\n");
            } else {
                for (String line : auditLog) {
                    w.write(line);
                    w.write("\n");
                }
            }
        } finally {
            w.close();
        }
    }

    /* ---------- Demo data ---------- */

    /**
     * Preloads demo records so the console is never empty on first run and so
     * every status and the SLA monitor are visible without waiting hours.
     *
     * <p>Timestamps are back-dated to make two records legitimately overdue.
     * The undo stack and audit log are cleared afterwards so demo data does not
     * look like work done by the person demoing.</p>
     */
    public void seedDemoData() {
        LocalDateTime now = LocalDateTime.now();

        // 1) EMERGENCY filed 3 hours ago: past its 2-hour SLA and being worked on.
        Concern flood = register(ConcernCategory.FLOOD, "Maria Santos", "0917-111-2233",
                "San Juan", "Knee-deep flooding along Imelda Ave near the barangay hall.",
                Priority.EMERGENCY, now.minusHours(3));
        flood.addHistory("Requirements complete - queued for triage", now.minusHours(3));
        flood.setStatus(Status.IN_PROGRESS);
        flood.addHistory("Assigned to " + flood.department(), now.minusHours(2));

        // 2) URGENT and already resolved, to show a completed record with a remark.
        Concern waste = register(ConcernCategory.WASTE, "Jose Cruz", "0918-222-3344",
                "San Andres", "Garbage not collected for 3 days near the elementary school.",
                Priority.URGENT, now.minusHours(30));
        waste.addHistory("Requirements complete - queued for triage", now.minusHours(30));
        waste.setStatus(Status.IN_PROGRESS);
        waste.addHistory("Assigned to " + waste.department(), now.minusHours(28));
        waste.setStatus(Status.RESOLVED);
        waste.setResolvedAt(now.minusHours(4));
        waste.setRemarks("Collected by the sanitation team.");
        waste.addHistory("Marked as RESOLVED", now.minusHours(4));

        // 3) ROUTINE and still waiting in the queue.
        Concern streetlight = register(ConcernCategory.STREETLIGHT, "Maria Santos", "0917-111-2233",
                "San Juan", "Streetlight near the chapel has been out for a week.",
                Priority.ROUTINE, now.minusHours(5));
        streetlight.addHistory("Requirements complete - queued for triage", now.minusHours(5));
        streetlight.setStatus(Status.QUEUED);
        triageQueue.add(streetlight);

        // 4) URGENT and overdue, but requirements are still missing (SUBMITTED).
        Concern roadDamage = register(ConcernCategory.ROAD_DAMAGE, "Ana Reyes", "0919-333-4455",
                "Sto. Domingo", "Large pothole on Riverside St. causing motorcycle accidents.",
                Priority.URGENT, now.minusHours(26));
        roadDamage.addHistory("Waiting for missing requirements", now.minusHours(26));

        // 5) Fresh EMERGENCY: this becomes the head of the triage queue.
        Concern peace = register(ConcernCategory.PEACE_ORDER, "Ben Dela Cruz", "0920-444-5566",
                "San Roque", "Ongoing drinking session causing noise past midnight.",
                Priority.EMERGENCY, now.minusMinutes(20));
        peace.addHistory("Requirements complete - queued for triage", now.minusMinutes(20));
        peace.setStatus(Status.QUEUED);
        triageQueue.add(peace);

        // 6) Rejected duplicate: covers the REJECTED status and GeneralConcern.
        Concern duplicate = register(ConcernCategory.OTHER, "Liza Mercado", "0921-555-6677",
                "Sta. Rosa", "Request for a barangay clearance schedule.",
                Priority.ROUTINE, now.minusHours(8));
        duplicate.addHistory("Rejected: duplicate of an earlier report", now.minusHours(7));
        duplicate.setStatus(Status.REJECTED);

        // Demo data must not be undoable and the audit log starts clean.
        undoStack.clear();
        auditLog.clear();
    }
}

/* ==================== 7. INPUT HELPER ==================== */

/**
 * Thin, defensive wrapper around {@link Scanner}.
 *
 * <p>Every console read goes through this class so a bad keystroke can never
 * crash the program: {@link #readInt(String, int, int)} re-prompts until the
 * value is inside the accepted range, and end-of-input is treated as "cancel"
 * instead of throwing.</p>
 */
class InputHelper {

    private final Scanner sc;

    public InputHelper(Scanner sc) {
        this.sc = sc;
    }

    /** Reads a non-empty line. Returns "" when the input stream closes. */
    String readLine(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line;
            try {
                line = sc.nextLine();
            } catch (NoSuchElementException e) {
                return "";
            }
            if (line == null) return "";
            line = line.trim();
            if (!line.isEmpty()) return line;
            System.out.println("  ! Cannot be empty.");
        }
    }

    /** Reads an integer inside {@code [min, max]}, re-prompting on bad input. */
    int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            String line;
            try {
                line = sc.nextLine();
            } catch (NoSuchElementException e) {
                return min;
            }
            try {
                int value = Integer.parseInt(line.trim());
                if (value >= min && value <= max) return value;
                System.out.println("  ! Enter a number from " + min + " to " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("  ! Invalid number.");
            }
        }
    }

    /** Yes/no confirmation. Returns false when the input stream closes. */
    boolean confirm(String prompt) {
        while (true) {
            System.out.print(prompt + " (y/n): ");
            String line;
            try {
                line = sc.nextLine().trim().toLowerCase();
            } catch (NoSuchElementException e) {
                return false;
            }
            if (line.equals("y") || line.equals("yes")) return true;
            if (line.equals("n") || line.equals("no")) return false;
            System.out.println("  ! Answer y or n.");
        }
    }
}

/* ==================== 8. UI ==================== */

/**
 * Console presentation layer: login, the citizen menu, the admin menu and all
 * table/report formatting.
 *
 * <p>No business rule is implemented here. The UI collects input, calls
 * {@link ConcernService}, and prints whatever the service returns, which keeps
 * the data structures testable and the menus easy to defend.</p>
 */
class ConcernApp {

    private static final String[] BARANGAYS = {
            "San Juan", "San Andres", "San Isidro", "Sto. Domingo",
            "San Roque", "Sta. Rosa", "Sto. Niño"
    };

    private final InputHelper in;
    private final ConcernService service = new ConcernService();

    public ConcernApp(InputHelper in) {
        this.in = in;
    }

    /** Program loop: banner, demo data, then login sessions until exit. */
    public void run() {
        System.out.println("\n======================================================");
        System.out.println("   ONE CAINTA CONSOLE");
        System.out.println("   Citizen Concern & Reporting Tracker");
        System.out.println("   Municipality of Cainta, Rizal");
        System.out.println("======================================================");
        service.seedDemoData();

        while (true) {
            User user = login();
            if (user == null) {
                System.out.println("\nSalamat! Session ended.");
                return;
            }
            if (user instanceof Admin) {
                adminMenu((Admin) user);
            } else {
                citizenMenu((Citizen) user);
            }
        }
    }

    /* ---------- Login ---------- */

    private User login() {
        while (true) {
            System.out.println("\n--- LOGIN ---");
            System.out.println("1) Citizen login");
            System.out.println("2) Demo citizen (Maria Santos - San Juan)");
            System.out.println("3) Admin login");
            System.out.println("0) Exit");
            int choice = in.readInt("Choose: ", 0, 3);

            if (choice == 0) return null;

            if (choice == 2) {
                return new Citizen("Maria Santos", "0917-111-2233", "San Juan");
            }
            if (choice == 3) {
                System.out.println("(Demo admin password: admin123)");
                String pwd = in.readLine("Password: ");
                if (pwd.equals("admin123")) return new Admin("Admin");
                System.out.println("  ! Wrong password.");
                continue;
            }

            String name = in.readLine("Your name  : ");
            String contact = readContact();
            if (contact == null) return null;   // input stream closed
            String barangay = chooseBarangay();
            return new Citizen(name, contact, barangay);
        }
    }

    /** Reads a contact number, re-prompting until it looks like one. */
    private String readContact() {
        while (true) {
            String contact = in.readLine("Contact no.: ");
            if (contact.isEmpty()) return null;   // input stream closed
            if (contact.matches("[0-9+\\- ]{7,15}")) return contact;
            System.out.println("  ! Use 7-15 digits (spaces, + and - allowed).");
        }
    }

    /* ---------- Citizen menu ---------- */

    private void citizenMenu(Citizen s) {
        System.out.println("\n======================================================");
        System.out.println("  Welcome, " + s.getName() + " (" + s.getBarangay() + ")");
        System.out.println("  Role: " + s.role());
        System.out.println("======================================================");
        while (true) {
            System.out.println("\n--- CITIZEN MENU ---");
            System.out.println("1) Submit a concern");
            System.out.println("2) Track a concern by ID");
            System.out.println("3) View my concerns");
            System.out.println("0) Logout");
            int choice = in.readInt("Choose: ", 0, 3);
            switch (choice) {
                case 1: submitConcern(s); break;
                case 2: trackConcern(); break;
                case 3: viewMyConcerns(s); break;
                case 0: System.out.println("Logged out."); return;
                default: break;
            }
        }
    }

    /* ---------- Admin menu ---------- */

    private void adminMenu(Admin admin) {
        System.out.println("\n======================================================");
        System.out.println("  ADMIN CONSOLE - One Cainta");
        System.out.println("======================================================");
        while (true) {
            System.out.println("\n--- ADMIN MENU ---");
            System.out.println("1) View all concerns");
            System.out.println("2) Filter concerns");
            System.out.println("3) Triage console (process next priority)");
            System.out.println("4) Update a concern");
            System.out.println("5) Override urgency");
            System.out.println("6) Add remark");
            System.out.println("7) Undo last action");
            System.out.println("8) View audit log");
            System.out.println("9) Reports");
            System.out.println("10) Export reports");
            System.out.println("0) Logout");
            int choice = in.readInt("Choose: ", 0, 10);
            switch (choice) {
                case 1: viewAllConcerns(); break;
                case 2: filterConcerns(); break;
                case 3: triageConsole(admin); break;
                case 4: updateConcern(admin); break;
                case 5: overridePriority(admin); break;
                case 6: addRemark(admin); break;
                case 7: undoAction(admin); break;
                case 8: viewAuditLog(); break;
                case 9: System.out.println(service.summaryReport()); break;
                case 10: System.out.println(service.exportReports()); break;
                case 0: System.out.println("Logged out."); return;
                default: break;
            }
        }
    }

    /* ---------- Citizen: submit ---------- */

    private void submitConcern(Citizen s) {
        System.out.println("\n--- SUBMIT A CONCERN ---");
        ConcernCategory category = chooseCategory();
        String description = in.readLine("Describe the issue: ");
        Priority priority = suggestPriority(category);
        System.out.println("Auto-assigned urgency: " + priority.getLabel()
                + " (SLA " + priority.getSlaHours() + " hour(s))");

        // Throw-away object used only to ask the subclass which documents it needs.
        Concern probe = ConcernFactory.create(category, "TEMP", s.getName(), s.getContact(),
                s.getBarangay(), description, priority, LocalDateTime.now());
        System.out.println("\nPlease prepare these requirements:");
        for (String d : probe.requiredDocuments()) {
            System.out.println("   [ ] " + d);
        }
        boolean ready = in.confirm("Are all of these ready now?");

        Concern c = service.submit(category, s.getName(), s.getContact(), s.getBarangay(),
                description, priority, ready);
        System.out.println("\nConcern recorded. Tracking ID: " + c.getTrackingId());
        System.out.println("Handled by : " + c.department());
        System.out.println("Status     : " + c.getStatus().getLabel());
        if (!ready) {
            System.out.println("Note: submit requirements in person so it can be queued.");
        }
    }

    /** Simple rule table: emergency categories are auto-escalated. */
    private Priority suggestPriority(ConcernCategory cat) {
        switch (cat) {
            case FLOOD:
            case PEACE_ORDER:  return Priority.EMERGENCY;
            case ROAD_DAMAGE:
            case WASTE:
            case HEALTH:       return Priority.URGENT;
            default:           return Priority.ROUTINE;
        }
    }

    /* ---------- Citizen: track / view own ---------- */

    private void trackConcern() {
        String id = in.readLine("Enter tracking ID: ");
        Concern c = service.find(id);
        if (c == null) {
            System.out.println("No concern found with that ID.");
        } else {
            System.out.println(c.detailReport());
        }
    }

    private void viewMyConcerns(Citizen s) {
        List<Concern> mine = service.byReporter(s.getName());
        System.out.println("\nConcerns filed by " + s.getName() + ": " + mine.size());
        if (mine.isEmpty()) {
            System.out.println("(none yet)");
            return;
        }
        printConcernTable(mine);
    }

    /* ---------- Admin: view / filter ---------- */

    private void viewAllConcerns() {
        List<Concern> all = service.all();
        System.out.println("\nAll concerns: " + all.size());
        if (all.isEmpty()) {
            System.out.println("(none)");
            return;
        }
        printConcernTable(all);
    }

    private void filterConcerns() {
        System.out.println("\n--- FILTER CONCERNS ---");
        System.out.println("1) By barangay");
        System.out.println("2) By status");
        System.out.println("3) By urgency");
        System.out.println("4) By concern type");
        System.out.println("5) By reporter");
        System.out.println("0) Cancel");
        int ch = in.readInt("Choose: ", 0, 5);

        List<Concern> res = null;
        if (ch == 1) {
            res = service.filter(chooseBarangay(), null, null, null, null);
        } else if (ch == 2) {
            res = service.filter(null, chooseStatus(), null, null, null);
        } else if (ch == 3) {
            res = service.filter(null, null, choosePriority(), null, null);
        } else if (ch == 4) {
            res = service.filter(null, null, null, chooseCategory(), null);
        } else if (ch == 5) {
            res = service.filter(null, null, null, null, in.readLine("Reporter name: "));
        }

        if (res == null) return;   // 0 = cancel

        System.out.println("\nMatches: " + res.size());
        if (!res.isEmpty()) printConcernTable(res);
    }

    private void printConcernTable(List<Concern> list) {
        System.out.printf("%-10s %-20s %-10s %-13s %-13s%n",
                "ID", "CATEGORY", "URGENCY", "STATUS", "BARANGAY");
        System.out.println("--------------------------------------------------------------------");
        for (Concern c : list) {
            System.out.println(c.summaryLine());
        }
    }

    /* ---------- Admin: triage ---------- */

    private void triageConsole(Admin admin) {
        System.out.println("\n--- TRIAGE CONSOLE ---");
        System.out.println("In queue: " + service.queueSize());
        Concern next = service.peekQueue();
        if (next == null) {
            System.out.println("Queue is empty.");
            return;
        }

        List<Concern> top = service.queueSnapshot(5);
        if (top.size() > 1) {
            System.out.println("\nQueue order:");
            System.out.printf("  %-3s %-10s %-20s %-10s %s%n",
                    "#", "ID", "CATEGORY", "URGENCY", "BARANGAY");
            for (int i = 0; i < top.size(); i++) {
                Concern q = top.get(i);
                System.out.printf("  %-3d %-10s %-20s %-10s %s%n",
                        i + 1, q.getTrackingId(), q.getCategory().getLabel(),
                        q.getPriority().name(), q.getBarangay());
            }
            System.out.println();
        }

        System.out.println("Next up : " + next.getTrackingId() + " | " + next.getCategory().getLabel()
                + " | " + next.getPriority().getLabel() + " | " + next.getBarangay()
                + " | SLA " + next.slaHours() + "h");
        if (!in.confirm("Process this concern now?")) {
            System.out.println("No change.");
            return;
        }
        Concern done = service.processNext(admin.getName());
        if (done != null) {
            System.out.println("Now IN PROGRESS: " + done.getTrackingId());
        }
    }

    /* ---------- Admin: update ---------- */

    private void updateConcern(Admin admin) {
        String id = in.readLine("Tracking ID: ");
        Concern c = service.find(id);
        if (c == null) {
            System.out.println("Not found.");
            return;
        }
        System.out.println(c.detailReport());

        Status s = c.getStatus();
        if (s == Status.SUBMITTED) {
            System.out.println("1) Mark requirements complete and queue");
            System.out.println("2) Reject");
            System.out.println("0) Cancel");
            int opt = in.readInt("Choose: ", 0, 2);
            if (opt == 1) {
                System.out.println(service.queueConcern(id, admin.getName()));
            } else if (opt == 2) {
                rejectConcern(c, admin);
            }
        } else if (s == Status.QUEUED) {
            System.out.println("1) Reject");
            System.out.println("2) How to start work");
            System.out.println("0) Cancel");
            int opt = in.readInt("Choose: ", 0, 2);
            if (opt == 1) {
                rejectConcern(c, admin);
            } else if (opt == 2) {
                System.out.println("Use option 3 (Triage console) so priority order is respected.");
            }
        } else if (s == Status.IN_PROGRESS) {
            System.out.println("1) Resolve");
            System.out.println("2) Reject");
            System.out.println("0) Cancel");
            int opt = in.readInt("Choose: ", 0, 2);
            if (opt == 1) {
                System.out.println(service.resolve(id, admin.getName()));
            } else if (opt == 2) {
                rejectConcern(c, admin);
            }
        } else {
            System.out.println("Concern is already " + s.getLabel() + ". No further update is allowed.");
        }
    }

    private void rejectConcern(Concern c, Admin admin) {
        String reason = in.readLine("Reason: ");
        System.out.println(service.reject(c.getTrackingId(), reason, admin.getName()));
    }

    /* ---------- Admin: urgency override ---------- */

    private void overridePriority(Admin admin) {
        String id = in.readLine("Tracking ID: ");
        Concern c = service.find(id);
        if (c == null) {
            System.out.println("Not found.");
            return;
        }
        System.out.println("Current urgency: " + c.getPriority().getLabel());
        Priority p = choosePriority();
        System.out.println(service.overridePriority(id, p, admin.getName()));
    }

    /* ---------- Admin: remarks ---------- */

    private void addRemark(Admin admin) {
        String id = in.readLine("Tracking ID: ");
        Concern c = service.find(id);
        if (c == null) {
            System.out.println("Not found.");
            return;
        }
        String remarks = in.readLine("Remark: ");
        System.out.println(service.addRemarks(id, remarks, admin.getName()));
    }

    /* ---------- Admin: undo / audit ---------- */

    private void undoAction(Admin admin) {
        System.out.println("Undo actions available: " + service.undoDepth());
        if (service.undoDepth() == 0) {
            System.out.println("Nothing to undo.");
            return;
        }
        if (!in.confirm("Undo the last action?")) {
            System.out.println("No change.");
            return;
        }
        System.out.println(service.undoLast(admin.getName()));
    }

    private void viewAuditLog() {
        List<String> log = service.auditLog();
        System.out.println("\n--- AUDIT LOG (" + log.size() + ") ---");
        if (log.isEmpty()) {
            System.out.println("(no administrative actions yet)");
            return;
        }
        for (String line : log) {
            System.out.println("  " + line);
        }
    }

    /* ---------- Shared choosers ---------- */

    private String chooseBarangay() {
        System.out.println("Barangay:");
        for (int i = 0; i < BARANGAYS.length; i++) {
            System.out.printf("  %d) %s%n", i + 1, BARANGAYS[i]);
        }
        return BARANGAYS[in.readInt("Select: ", 1, BARANGAYS.length) - 1];
    }

    private ConcernCategory chooseCategory() {
        ConcernCategory[] v = ConcernCategory.values();
        System.out.println("Category:");
        for (int i = 0; i < v.length; i++) {
            System.out.printf("  %d) %s%n", i + 1, v[i].getLabel());
        }
        return v[in.readInt("Select: ", 1, v.length) - 1];
    }

    private Priority choosePriority() {
        Priority[] v = Priority.values();
        System.out.println("Urgency:");
        for (int i = 0; i < v.length; i++) {
            System.out.printf("  %d) %s (SLA %d hrs)%n", i + 1, v[i].getLabel(), v[i].getSlaHours());
        }
        return v[in.readInt("Select: ", 1, v.length) - 1];
    }

    private Status chooseStatus() {
        Status[] v = Status.values();
        System.out.println("Status:");
        for (int i = 0; i < v.length; i++) {
            System.out.printf("  %d) %s%n", i + 1, v[i].getLabel());
        }
        return v[in.readInt("Select: ", 1, v.length) - 1];
    }
}
