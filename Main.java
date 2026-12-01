import java.util.*;
import java.time.*;
import java.time.format.DateTimeFormatter;

/* ==================================================================
   ONE CAINTA CONSOLE — Citizen Concern Tracker (Revised)
   Java OOP + Data Structures | Municipality of Cainta, Rizal

   Aligned with the research proposal:
     - HashMap<String, Concern>  -> lookup by tracking ID
     - PriorityQueue<Concern>    -> urgency, then submission time, then ID
     - Stack<UndoAction>         -> undo status changes, urgency overrides,
                                    and remarks
     - ArrayList<Concern>        -> filtering and reports
     - Abstract User class with Admin and Citizen subclasses
     - SLA: EMERGENCY 2h, URGENT 24h, ROUTINE 72h
     - Audit log for administrative activities
   ================================================================== */

public class Main {
    public static void main(String[] args) {
        InputHelper in = new InputHelper(new Scanner(System.in));
        new ConcernApp(in).run();
    }
}

/* ==================== ENUMS ==================== */
enum ConcernCategory {
    ROAD_DAMAGE("Road Damage"),
    WASTE("Waste & Garbage"),
    FLOOD("Flooding"),
    STREETLIGHT("Broken Streetlight"),
    PEACE_ORDER("Peace & Order"),
    HEALTH("Health & Sanitation"),
    OTHER("Other");

    private final String label;
    ConcernCategory(String label) { this.label = label; }
    public String getLabel() { return label; }
}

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
    public int getWeight() { return weight; }
    public String getLabel() { return label; }
    public int getSlaHours() { return slaHours; }
}

enum Status {
    SUBMITTED("Submitted"),
    QUEUED("Queued"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved"),
    REJECTED("Rejected");

    private final String label;
    Status(String label) { this.label = label; }
    public String getLabel() { return label; }
}

/* ==================== USERS (Abstraction / Inheritance / Polymorphism) ==================== */
abstract class User {
    protected final String name;
    protected final String contact;
    protected final String barangay;

    protected User(String name, String contact, String barangay) {
        this.name = name;
        this.contact = contact;
        this.barangay = barangay;
    }

    public abstract String role();

    public String getName() { return name; }
    public String getContact() { return contact; }
    public String getBarangay() { return barangay; }
}

class Citizen extends User {
    Citizen(String name, String contact, String barangay) {
        super(name, contact, barangay);
    }
    @Override public String role() { return "Citizen"; }
}

class Admin extends User {
    Admin(String name) { super(name, "-", "-"); }
    @Override public String role() { return "Administrator"; }
}

/* ==================== MODEL ==================== */
abstract class Concern {
    protected static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

    /** Triage: urgency first, then submission time, then tracking ID. */
    static final Comparator<Concern> TRIAGE_ORDER = (a, b) -> {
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
    private Priority priority;              // mutable: admin can override urgency
    private final LocalDateTime submittedAt;
    private final List<String> history = new ArrayList<>();
    private String remarks = "";            // admin remarks (undoable)
    private Status status = Status.SUBMITTED;

    protected Concern(String id, String name, String contact, String barangay,
                      ConcernCategory category, String description, Priority priority) {
        this.trackingId = id;
        this.reporterName = name;
        this.contact = contact;
        this.barangay = barangay;
        this.category = category;
        this.description = description;
        this.priority = priority;
        this.submittedAt = LocalDateTime.now();
    }

    /* Polymorphic: each office sets its own rules */
    public abstract String department();
    public abstract List<String> requiredDocuments();

    /** SLA is based on urgency, as stated in the research proposal. */
    public int slaHours() { return priority.getSlaHours(); }

    public void addHistory(String entry) {
        history.add("[" + LocalDateTime.now().format(FMT) + "] " + entry);
    }

    public boolean isOverdue() {
        if (status == Status.RESOLVED || status == Status.REJECTED) return false;
        return LocalDateTime.now().isAfter(submittedAt.plusHours(slaHours()));
    }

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
        sb.append("Description : ").append(description).append('\n');
        sb.append("Requirements: ").append(String.join(", ", requiredDocuments())).append('\n');
        sb.append("Remarks     : ").append(remarks.isEmpty() ? "(none)" : remarks).append('\n');
        sb.append("History:\n");
        for (String h : history) sb.append("   - ").append(h).append('\n');
        sb.append("-------------------------------------------------");
        return sb.toString();
    }

    public String summaryLine() {
        return String.format("%-10s %-20s %-10s %-13s %-13s",
                trackingId, category.getLabel(), priority.name(), status.getLabel(), barangay);
    }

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

/* ---- One subclass per office (polymorphism) ---- */
class EngineeringConcern extends Concern {
    public EngineeringConcern(String id, String n, String c, String b, ConcernCategory cat, String d, Priority p) {
        super(id, n, c, b, cat, d, p);
    }
    @Override public String department() { return "City Engineering Office"; }
    @Override public List<String> requiredDocuments() {
        return Arrays.asList("Photo of damage", "Exact location", "Barangay endorsement");
    }
}

class SanitationConcern extends Concern {
    public SanitationConcern(String id, String n, String c, String b, ConcernCategory cat, String d, Priority p) {
        super(id, n, c, b, cat, d, p);
    }
    @Override public String department() { return "City Environment & Sanitation Office"; }
    @Override public List<String> requiredDocuments() {
        return Arrays.asList("Photo of issue", "Location sketch", "Preferred pickup time");
    }
}

class EmergencyConcern extends Concern {
    public EmergencyConcern(String id, String n, String c, String b, ConcernCategory cat, String d, Priority p) {
        super(id, n, c, b, cat, d, p);
    }
    @Override public String department() { return "MDRRMO / Barangay Dispatch"; }
    @Override public List<String> requiredDocuments() {
        return Arrays.asList("Incident narrative", "Nearest landmark", "Contact number");
    }
}

class GeneralConcern extends Concern {
    public GeneralConcern(String id, String n, String c, String b, ConcernCategory cat, String d, Priority p) {
        super(id, n, c, b, cat, d, p);
    }
    @Override public String department() { return "One Cainta Help Desk"; }
    @Override public List<String> requiredDocuments() {
        return Arrays.asList("Valid ID", "Short narration");
    }
}

class ConcernFactory {
    static Concern create(ConcernCategory cat, String id, String n, String c, String b, String d, Priority p) {
        switch (cat) {
            case ROAD_DAMAGE:
            case STREETLIGHT: return new EngineeringConcern(id, n, c, b, cat, d, p);
            case WASTE:
            case HEALTH:      return new SanitationConcern(id, n, c, b, cat, d, p);
            case FLOOD:
            case PEACE_ORDER: return new EmergencyConcern(id, n, c, b, cat, d, p);
            default:          return new GeneralConcern(id, n, c, b, cat, d, p);
        }
    }
}

/* ==================== UNDO SNAPSHOT ==================== */
class UndoAction {
    final String trackingId;
    final String description;
    final Status previousStatus;
    final Priority previousPriority;
    final String previousRemarks;
    final boolean wasInQueue;

    UndoAction(String id, String desc, Status prevStatus, Priority prevPriority,
               String prevRemarks, boolean wasInQueue) {
        this.trackingId = id;
        this.description = desc;
        this.previousStatus = prevStatus;
        this.previousPriority = prevPriority;
        this.previousRemarks = prevRemarks;
        this.wasInQueue = wasInQueue;
    }
}

/* ==================== SERVICE ==================== */
class ConcernService {
    private static final DateTimeFormatter LOG_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm:ss");

    private final Map<String, Concern> byId = new HashMap<>();
    private final List<Concern> all = new ArrayList<>();
    private final PriorityQueue<Concern> triageQueue = new PriorityQueue<>(Concern.TRIAGE_ORDER);
    private final Stack<UndoAction> undoStack = new Stack<>();
    private final List<String> auditLog = new ArrayList<>();

    private int idCounter = 0;

    /* ---------- Submission ---------- */
    public Concern submit(ConcernCategory category, String name, String contact, String barangay,
                          String description, Priority priority, boolean requirementsReady) {
        String id = String.format("CNT-%04d", ++idCounter);
        Concern c = ConcernFactory.create(category, id, name, contact, barangay, description, priority);
        c.addHistory("Concern submitted by " + name);
        byId.put(id, c);
        all.add(c);

        if (requirementsReady) {
            c.setStatus(Status.QUEUED);
            c.addHistory("Requirements complete - queued for triage");
            triageQueue.add(c);
        } else {
            c.addHistory("Waiting for missing requirements");
        }
        return c;
    }

    public Concern find(String id) {
        return id == null ? null : byId.get(id.trim().toUpperCase());
    }

    /* ---------- Admin actions ---------- */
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
        if (wasQueued) triageQueue.add(c);   // re-insert so triage order refreshes
        c.addHistory("Urgency overridden to " + p.getLabel());
        undoStack.push(a);
        log(actor, "Urgency -> " + p.getLabel(), c);
        return id + " urgency set to " + p.getLabel() + ".";
    }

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
    public List<Concern> all() { return all; }
    public List<String> auditLog() { return auditLog; }

    public List<Concern> byReporter(String name) {
        List<Concern> result = new ArrayList<>();
        for (Concern c : all) if (c.getReporterName().equalsIgnoreCase(name)) result.add(c);
        return result;
    }

    /** ArrayList-based filtering by any combination of criteria (null = no filter). */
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
    public String summaryReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("\n========= SUMMARY REPORT =========\n");
        sb.append("Total concerns : ").append(all.size()).append('\n');
        sb.append("In triage queue: ").append(triageQueue.size()).append('\n');

        Map<Status, Integer> byStatus = new EnumMap<>(Status.class);
        for (Status s : Status.values()) byStatus.put(s, 0);
        for (Concern c : all) byStatus.merge(c.getStatus(), 1, Integer::sum);
        sb.append("\nBy status:\n");
        for (Status s : Status.values())
            sb.append(String.format("  %-13s %d%n", s.getLabel(), byStatus.get(s)));

        Map<Priority, Integer> byPriority = new EnumMap<>(Priority.class);
        for (Priority p : Priority.values()) byPriority.put(p, 0);
        for (Concern c : all) byPriority.merge(c.getPriority(), 1, Integer::sum);
        sb.append("\nBy urgency:\n");
        for (Priority p : Priority.values())
            sb.append(String.format("  %-13s %d%n", p.getLabel(), byPriority.get(p)));

        Map<String, Integer> byBarangay = new LinkedHashMap<>();
        for (Concern c : all) byBarangay.merge(c.getBarangay(), 1, Integer::sum);
        sb.append("\nBy barangay:\n");
        for (Map.Entry<String, Integer> e : byBarangay.entrySet())
            sb.append(String.format("  %-13s %d%n", e.getKey(), e.getValue()));

        sb.append("\nBeyond SLA:\n");
        boolean any = false;
        for (Concern c : all) if (c.isOverdue()) {
            any = true;
            sb.append("  - ").append(c.getTrackingId())
              .append(" | ").append(c.getCategory().getLabel())
              .append(" | ").append(c.getPriority().getLabel()).append('\n');
        }
        if (!any) sb.append("  (none)\n");
        sb.append("==================================\n");
        return sb.toString();
    }

    /** Preloads demo data so the app is never empty on first run. */
    public void seedDemoData() {
        Concern a = submit(ConcernCategory.FLOOD, "Maria Santos", "0917-111-2233",
                "San Juan", "Knee-deep flooding along Imelda Ave near the barangay hall.",
                Priority.EMERGENCY, true);
        Concern b = submit(ConcernCategory.STREETLIGHT, "Maria Santos", "0917-111-2233",
                "San Juan", "Streetlight near the chapel has been out for a week.",
                Priority.ROUTINE, true);
        Concern c = submit(ConcernCategory.WASTE, "Jose Cruz", "0918-222-3344",
                "San Andres", "Garbage not collected for 3 days near the elementary school.",
                Priority.URGENT, true);
        submit(ConcernCategory.ROAD_DAMAGE, "Ana Reyes", "0919-333-4455",
                "Sto. Domingo", "Large pothole on Riverside St. causing motorcycle accidents.",
                Priority.URGENT, false);

        processNext("Seed");  // Flood (EMERGENCY) comes out first
        processNext("Seed");  // Then Waste (URGENT)
        resolve(c.getTrackingId(), "Seed");
        resolve(a.getTrackingId(), "Seed");

        undoStack.clear();   // demo data is not undoable
        auditLog.clear();    // keep the audit log clean at start
    }
}

/* ==================== INPUT HELPER (safe Scanner) ==================== */
class InputHelper {
    private final Scanner sc;
    InputHelper(Scanner sc) { this.sc = sc; }

    String readLine(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line;
            try { line = sc.nextLine(); } catch (NoSuchElementException e) { return ""; }
            if (line == null) return "";
            line = line.trim();
            if (!line.isEmpty()) return line;
            System.out.println("  ! Cannot be empty.");
        }
    }

    int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            String line;
            try { line = sc.nextLine(); } catch (NoSuchElementException e) { return min; }
            try {
                int v = Integer.parseInt(line.trim());
                if (v >= min && v <= max) return v;
                System.out.println("  ! Enter a number from " + min + " to " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("  ! Invalid number.");
            }
        }
    }

    boolean confirm(String prompt) {
        while (true) {
            System.out.print(prompt + " (y/n): ");
            String line;
            try { line = sc.nextLine().trim().toLowerCase(); }
            catch (NoSuchElementException e) { return false; }
            if (line.equals("y") || line.equals("yes")) return true;
            if (line.equals("n") || line.equals("no"))  return false;
            System.out.println("  ! Answer y or n.");
        }
    }
}

/* ==================== UI ==================== */
class ConcernApp {
    private static final String[] BARANGAYS = {
            "San Juan", "San Andres", "San Isidro", "Sto. Domingo",
            "San Roque", "Sta. Rosa", "Sto. Niño"
    };

    private final InputHelper in;
    private final ConcernService service = new ConcernService();

    ConcernApp(InputHelper in) { this.in = in; }

    void run() {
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
            if (user instanceof Admin) adminMenu((Admin) user);
            else                       citizenMenu((Citizen) user);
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
            String contact = in.readLine("Contact no.: ");
            String barangay = chooseBarangay();
            return new Citizen(name, contact, barangay);
        }
    }

    /* ---------- Citizen Menu ---------- */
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
            }
        }
    }

    /* ---------- Admin Menu ---------- */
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
            System.out.println("0) Logout");
            int choice = in.readInt("Choose: ", 0, 9);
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
                case 0: System.out.println("Logged out."); return;
            }
        }
    }

    /* ---------- Submit ---------- */
    private void submitConcern(Citizen s) {
        System.out.println("\n--- SUBMIT A CONCERN ---");
        ConcernCategory category = chooseCategory();
        String description = in.readLine("Describe the issue: ");
        Priority priority = suggestPriority(category);
        System.out.println("Auto-assigned urgency: " + priority.getLabel()
                + " (SLA " + priority.getSlaHours() + " hour(s))");

        Concern probe = ConcernFactory.create(category, "TEMP", s.getName(), s.getContact(),
                s.getBarangay(), description, priority);
        System.out.println("\nPlease prepare these requirements:");
        for (String d : probe.requiredDocuments()) System.out.println("   [ ] " + d);
        boolean ready = in.confirm("Are all of these ready now?");

        Concern c = service.submit(category, s.getName(), s.getContact(), s.getBarangay(),
                description, priority, ready);
        System.out.println("\nConcern recorded. Tracking ID: " + c.getTrackingId());
        System.out.println("Handled by : " + c.department());
        System.out.println("Status     : " + c.getStatus().getLabel());
        if (!ready) System.out.println("Note: submit requirements in person so it can be queued.");
    }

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

    /* ---------- Track / view own ---------- */
    private void trackConcern() {
        String id = in.readLine("Enter tracking ID: ");
        Concern c = service.find(id);
        if (c == null) System.out.println("No concern found with that ID.");
        else System.out.println(c.detailReport());
    }

    private void viewMyConcerns(Citizen s) {
        List<Concern> mine = service.byReporter(s.getName());
        System.out.println("\nConcerns filed by " + s.getName() + ": " + mine.size());
        if (mine.isEmpty()) { System.out.println("(none yet)"); return; }
        printConcernTable(mine);
    }

    /* ---------- Admin: view / filter ---------- */
    private void viewAllConcerns() {
        List<Concern> all = service.all();
        System.out.println("\nAll concerns: " + all.size());
        if (all.isEmpty()) { System.out.println("(none)"); return; }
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

        List<Concern> res = new ArrayList<>();
        switch (ch) {
            case 0: return;
            case 1: res = service.filter(chooseBarangay(), null, null, null, null); break;
            case 2: res = service.filter(null, chooseStatus(), null, null, null); break;
            case 3: res = service.filter(null, null, choosePriority(), null, null); break;
            case 4: res = service.filter(null, null, null, chooseCategory(), null); break;
            case 5: res = service.filter(null, null, null, null, in.readLine("Reporter name: ")); break;
            default: return;
        }
        System.out.println("\nMatches: " + res.size());
        if (!res.isEmpty()) printConcernTable(res);
    }

    private void printConcernTable(List<Concern> list) {
        System.out.printf("%-10s %-20s %-10s %-13s %-13s%n",
                "ID", "CATEGORY", "URGENCY", "STATUS", "BARANGAY");
        System.out.println("--------------------------------------------------------------------");
        for (Concern c : list) System.out.println(c.summaryLine());
    }

    /* ---------- Admin: triage ---------- */
    private void triageConsole(Admin admin) {
        System.out.println("\n--- TRIAGE CONSOLE ---");
        System.out.println("In queue: " + service.queueSize());
        Concern next = service.peekQueue();
        if (next == null) { System.out.println("Queue is empty."); return; }
        System.out.println("Next up : " + next.getTrackingId() + " | " + next.getCategory().getLabel()
                + " | " + next.getPriority().getLabel() + " | " + next.getBarangay()
                + " | SLA " + next.slaHours() + "h");
        if (!in.confirm("Process this concern now?")) { System.out.println("No change."); return; }
        Concern done = service.processNext(admin.getName());
        System.out.println("Now IN PROGRESS: " + done.getTrackingId());
    }

    /* ---------- Admin: update ---------- */
    private void updateConcern(Admin admin) {
        String id = in.readLine("Tracking ID: ");
        Concern c = service.find(id);
        if (c == null) { System.out.println("Not found."); return; }
        System.out.println(c.detailReport());

        Status s = c.getStatus();
        if (s == Status.SUBMITTED) {
            System.out.println("1) Mark requirements complete and queue");
            System.out.println("2) Reject");
            System.out.println("0) Cancel");
            int opt = in.readInt("Choose: ", 0, 2);
            if (opt == 1) System.out.println(service.queueConcern(id, admin.getName()));
            else if (opt == 2) {
                String reason = in.readLine("Reason: ");
                System.out.println(service.reject(id, reason, admin.getName()));
            }
        } else if (s == Status.IN_PROGRESS) {
            System.out.println("1) Resolve   2) Reject   0) Cancel");
            int opt = in.readInt("Choose: ", 0, 2);
            if (opt == 1) System.out.println(service.resolve(id, admin.getName()));
            else if (opt == 2) {
                String reason = in.readLine("Reason: ");
                System.out.println(service.reject(id, reason, admin.getName()));
            }
        } else if (s == Status.QUEUED) {
            System.out.println("Use option 3 (Triage console) to process queued concerns.");
        } else {
            System.out.println("Concern is already " + s.getLabel() + ".");
        }
    }

    /* ---------- Admin: urgency override ---------- */
    private void overridePriority(Admin admin) {
        String id = in.readLine("Tracking ID: ");
        Concern c = service.find(id);
        if (c == null) { System.out.println("Not found."); return; }
        System.out.println("Current urgency: " + c.getPriority().getLabel());
        Priority p = choosePriority();
        System.out.println(service.overridePriority(id, p, admin.getName()));
    }

    /* ---------- Admin: remarks ---------- */
    private void addRemark(Admin admin) {
        String id = in.readLine("Tracking ID: ");
        Concern c = service.find(id);
        if (c == null) { System.out.println("Not found."); return; }
        String remarks = in.readLine("Remark: ");
        System.out.println(service.addRemarks(id, remarks, admin.getName()));
    }

    /* ---------- Admin: undo / audit ---------- */
    private void undoAction(Admin admin) {
        System.out.println("Undo actions available: " + service.undoDepth());
        if (service.undoDepth() == 0) { System.out.println("Nothing to undo."); return; }
        if (!in.confirm("Undo the last action?")) { System.out.println("No change."); return; }
        System.out.println(service.undoLast(admin.getName()));
    }

    private void viewAuditLog() {
        List<String> log = service.auditLog();
        System.out.println("\n--- AUDIT LOG (" + log.size() + ") ---");
        if (log.isEmpty()) { System.out.println("(no administrative actions yet)"); return; }
        for (String line : log) System.out.println("  " + line);
    }

    /* ---------- Shared choosers ---------- */
    private String chooseBarangay() {
        System.out.println("Barangay:");
        for (int i = 0; i < BARANGAYS.length; i++) System.out.printf("  %d) %s%n", i + 1, BARANGAYS[i]);
        return BARANGAYS[in.readInt("Select: ", 1, BARANGAYS.length) - 1];
    }

    private ConcernCategory chooseCategory() {
        ConcernCategory[] v = ConcernCategory.values();
        System.out.println("Category:");
        for (int i = 0; i < v.length; i++) System.out.printf("  %d) %s%n", i + 1, v[i].getLabel());
        return v[in.readInt("Select: ", 1, v.length) - 1];
    }

    private Priority choosePriority() {
        Priority[] v = Priority.values();
        System.out.println("Urgency:");
        for (int i = 0; i < v.length; i++)
            System.out.printf("  %d) %s (SLA %d hrs)%n", i + 1, v[i].getLabel(), v[i].getSlaHours());
        return v[in.readInt("Select: ", 1, v.length) - 1];
    }

    private Status chooseStatus() {
        Status[] v = Status.values();
        System.out.println("Status:");
        for (int i = 0; i < v.length; i++) System.out.printf("  %d) %s%n", i + 1, v[i].getLabel());
        return v[in.readInt("Select: ", 1, v.length) - 1];
    }
}