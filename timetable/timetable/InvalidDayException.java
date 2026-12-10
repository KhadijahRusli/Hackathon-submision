package timetable;

/** Thrown when a day is not one of Monday..Sunday. */
public class InvalidDayException extends TimetableException {

    public InvalidDayException(String day) {
        super("\"" + day + "\" is not a valid day. Use Monday to Sunday.");
    }
}
