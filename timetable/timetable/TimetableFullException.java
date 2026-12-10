package timetable;

/** Thrown when the plain array used to store entries is already full. */
public class TimetableFullException extends TimetableException {

    public TimetableFullException(int maxEntries) {
        super("Your timetable is full (max " + maxEntries + " entries). Delete one first.");
    }
}
