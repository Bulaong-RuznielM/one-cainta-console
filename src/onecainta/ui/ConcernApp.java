package onecainta.ui;

import java.time.LocalDateTime;
import java.util.List;

import onecainta.model.Concern;
import onecainta.model.ConcernCategory;
import onecainta.model.ConcernFactory;
import onecainta.model.Priority;
import onecainta.model.Status;
import onecainta.service.ConcernService;
import onecainta.user.Admin;
import onecainta.user.Citizen;
import onecainta.user.User;

/**
 * Console presentation layer: login, the citizen menu, the admin menu and all
 * table/report formatting.
 *
 * <p>No business rule is implemented here. The UI collects input, calls
 * {@link ConcernService}, and prints whatever the service returns, which keeps
 * the data structures testable and the menus easy to defend.</p>
 */
public class ConcernApp {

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
            String contact = in.readLine("Contact no.: ");
            String barangay = chooseBarangay();
            return new Citizen(name, contact, barangay);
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
