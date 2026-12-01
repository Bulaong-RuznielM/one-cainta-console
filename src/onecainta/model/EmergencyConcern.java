package onecainta.model;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * Concerns handled by the MDRRMO / Barangay Dispatch
 * (flooding, peace and order).
 */
public class EmergencyConcern extends Concern {

    public EmergencyConcern(String id, String name, String contact, String barangay,
                            ConcernCategory category, String description, Priority priority,
                            LocalDateTime submittedAt) {
        super(id, name, contact, barangay, category, description, priority, submittedAt);
    }

    @Override
    public String department() {
        return "MDRRMO / Barangay Dispatch";
    }

    @Override
    public List<String> requiredDocuments() {
        return Arrays.asList("Incident narrative", "Nearest landmark", "Contact number");
    }
}
