package onecainta.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Stack;
import java.util.TreeMap;

import onecainta.model.Concern;
import onecainta.model.ConcernCategory;
import onecainta.model.ConcernFactory;
import onecainta.model.Priority;
import onecainta.model.Status;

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
public class ConcernService {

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
        c.setStatus(Status.RESOLVED);
        c.addHistory("Marked as RESOLVED");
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
                c.getRemarks(), triageQueue.contains(c));
    }

    private void log(String actor, String action, Concern c) {
        auditLog.add("[" + LocalDateTime.now().format(LOG_FMT) + "] "
                + actor + " | " + action + " | " + c.getTrackingId());
    }

    /* ---------- Queries ---------- */

    public int queueSize() { return triageQueue.size(); }

    public Concern peekQueue() { return triageQueue.peek(); }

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
            byBarangay.put(b, byBarangay.get(b) + 1);
        }
        sb.append("\nBy barangay:\n");
        for (Map.Entry<String, Integer> e : byBarangay.entrySet()) {
            sb.append(String.format("  %-13s %d%n", e.getKey(), e.getValue()));
        }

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
