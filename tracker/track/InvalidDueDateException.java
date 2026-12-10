package tracker.track;

/** Thrown when a due date is null or not in the YYYY-MM-DD HH:MM / T format. */
public class InvalidDueDateException extends TrackerException {

    public InvalidDueDateException() {
        super("Bad due date format. Use YYYY-MM-DD HH:MM, e.g. 2026-12-03 14:30. Nothing was changed.");
    }
}
