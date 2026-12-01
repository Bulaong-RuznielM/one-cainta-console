package onecainta.model;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * Concerns handled by the City Environment &amp; Sanitation Office
 * (waste collection, health and sanitation).
 */
public class SanitationConcern extends Concern {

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
