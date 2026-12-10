package timetable;

/** Thrown when a time string is not a valid HH:MM (00:00 - 23:59). */
public class InvalidTimeException extends TimetableException {

    public InvalidTimeException(String time) {
        super("\"" + time + "\" is not a valid time. Use HH:MM, e.g. 09:00 or 14:30.");
    }
}
