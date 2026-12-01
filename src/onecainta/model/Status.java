package onecainta.model;

/**
 * Lifecycle stages of a concern, in the order the paper defines them:
 * SUBMITTED -> QUEUED -> IN_PROGRESS -> RESOLVED / REJECTED.
 *
 * <p>RESOLVED and REJECTED are terminal: no further admin update is allowed
 * once a concern reaches either one.</p>
 */
public enum Status {

    SUBMITTED("Submitted"),
    QUEUED("Queued"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved"),
    REJECTED("Rejected");

    private final String label;

    Status(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
