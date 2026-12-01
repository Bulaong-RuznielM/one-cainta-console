package onecainta.model;

import java.time.LocalDateTime;

/**
 * Factory that maps a category to the concern subclass that owns it.
 *
 * <p>Keeping the mapping in one place means the UI and the service never need
 * to know which concrete class to build, and adding a new category only
 * requires a new case here.</p>
 */
public final class ConcernFactory {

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
