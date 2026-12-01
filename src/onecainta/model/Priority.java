package onecainta.model;

/**
 * Urgency levels and the SLA hours attached to each one.
 *
 * <p>{@code weight} is what the PriorityQueue comparator sorts on: a higher
 * weight is served first. {@code slaHours} is the deadline used by
 * {@link Concern#isOverdue()} and must stay aligned with the research paper
 * (EMERGENCY 2h, URGENT 24h, ROUTINE 72h).</p>
 */
public enum Priority {

    EMERGENCY(3, "Emergency", 2),
    URGENT(2, "Urgent", 24),
    ROUTINE(1, "Routine", 72);

    private final int weight;
    private final String label;
    private final int slaHours;

    Priority(int weight, String label, int slaHours) {
        this.weight = weight;
        this.label = label;
        this.slaHours = slaHours;
    }

    public int getWeight() {
        return weight;
    }

    public String getLabel() {
        return label;
    }

    public int getSlaHours() {
        return slaHours;
    }
}
