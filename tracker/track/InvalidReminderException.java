package tracker.track;

/** Thrown when a reminder number is outside 0 (none) to 5 (one week before). */
public class InvalidReminderException extends TrackerException {

    public InvalidReminderException(int option) {
        super("Reminder number " + option + " is not valid. Use 0 (none) to 5 (one week before).");
    }
}
