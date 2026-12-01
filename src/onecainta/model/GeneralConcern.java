package onecainta.model;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * Fallback concern type for requests that do not belong to a specific office.
 * Handled by the One Cainta Help Desk.
 */
public class GeneralConcern extends Concern {

    public GeneralConcern(String id, String name, String contact, String barangay,
                          ConcernCategory category, String description, Priority priority,
                          LocalDateTime submittedAt) {
        super(id, name, contact, barangay, category, description, priority, submittedAt);
    }

    @Override
    public String department() {
        return "One Cainta Help Desk";
    }

    @Override
    public List<String> requiredDocuments() {
        return Arrays.asList("Valid ID", "Short narration");
    }
}
