package onecainta.service;

import onecainta.model.Priority;
import onecainta.model.Status;

/**
 * Immutable snapshot of the values an administrator can change, pushed onto the
 * undo Stack before every admin action.
 *
 * <p>Package-private on purpose: only {@link ConcernService} creates and reads
 * snapshots, so the UI cannot fabricate an undo entry.</p>
 */
class UndoAction {

    final String trackingId;
    final String description;

    final Status previousStatus;
    final Priority previousPriority;
    final String previousRemarks;

    /** Whether the concern was inside the triage queue before the action. */
    final boolean wasInQueue;

    UndoAction(String trackingId, String description, Status previousStatus,
               Priority previousPriority, String previousRemarks, boolean wasInQueue) {
        this.trackingId = trackingId;
        this.description = description;
        this.previousStatus = previousStatus;
        this.previousPriority = previousPriority;
        this.previousRemarks = previousRemarks;
        this.wasInQueue = wasInQueue;
    }
}
