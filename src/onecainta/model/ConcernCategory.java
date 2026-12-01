package onecainta.model;

/**
 * The kinds of concerns a citizen can file.
 *
 * <p>Each constant carries a display label so the console never prints raw
 * enum names in citizen-facing text.</p>
 */
public enum ConcernCategory {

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
