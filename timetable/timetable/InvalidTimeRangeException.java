package timetable;

/**
 * Thrown when the end time is not strictly after the start time.
 * Note: this is a CHILD of InvalidTimeException, so a single
 * catch (InvalidTimeException e) block also catches this one -
 * same trick Main.java uses with AppException.
 */
public class InvalidTimeRangeException extends InvalidTimeException {

    public InvalidTimeRangeException(String start, String end) {
        super("end time " + end + " must be AFTER start time " + start);
    }
}
