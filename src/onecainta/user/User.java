package onecainta.user;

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
public abstract class User {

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
