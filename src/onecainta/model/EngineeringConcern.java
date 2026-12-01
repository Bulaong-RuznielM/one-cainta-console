package onecainta.model;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * Concerns handled by the City Engineering Office
 * (road damage, broken streetlights).
 */
public class EngineeringConcern extends Concern {

    public EngineeringConcern(String id, String name, String contact, String barangay,
                              ConcernCategory category, String description, Priority priority,
                              LocalDateTime submittedAt) {
        super(id, name, contact, barangay, category, description, priority, submittedAt);
    }

    @Override
    public String department() {
        return "City Engineering Office";
    }

    @Override
    public List<String> requiredDocuments() {
        return Arrays.asList("Photo of damage", "Exact location", "Barangay endorsement");
    }
}
