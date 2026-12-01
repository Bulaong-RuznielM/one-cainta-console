package onecainta.user;

/**
 * A resident who files and tracks concerns.
 */
public class Citizen extends User {

    public Citizen(String name, String contact, String barangay) {
        super(name, contact, barangay);
    }

    @Override
    public String role() {
        return "Citizen";
    }
}
