package timetable;

/** Thrown when a date is not a real calendar date in YYYY-MM-DD form. */
public class InvalidDateException extends TimetableException {

    public InvalidDateException(String date) {
        super("\"" + date + "\" is not a real calendar date. Pick it from the calendar.");
    }
}
