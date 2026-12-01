package onecainta.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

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
public abstract class Concern {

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

    public String getRemarks() { return remarks; }

    public void setRemarks(String r) { this.remarks = r; }
}
