package timetable;

/**
 * Base class of all custom exceptions in the schedule (timetable) feature.
 * Checked, so callers must decide how to handle each failure.
 *
 * Inheritance hierarchy:
 *   TimetableException
 *     |- InvalidDayException          - day is not one of Monday..Sunday
 *     |- InvalidTimeException         - time is not a valid HH:MM
 *           |- InvalidTimeRangeException - end time is not after start time
 *     |- EntryNotFoundException       - no entry with the given id
 *     |- TimetableFullException       - plain array capacity reached
 */
public abstract class TimetableException extends Exception {

    public TimetableException(String message) {
        super(message);
    }
}
