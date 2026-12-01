package onecainta.user;

/**
 * A municipal staff member who triages and updates concerns.
 *
 * <p>Admins have no contact number or barangay in this prototype, so the
 * placeholder "-" keeps the inherited fields valid without inventing data.</p>
 */
public class Admin extends User {

    public Admin(String name) {
        super(name, "-", "-");
    }

    @Override
    public String role() {
        return "Administrator";
    }
}
