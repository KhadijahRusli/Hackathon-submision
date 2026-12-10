package timetable;

/** Thrown when an action refers to an entry id that does not exist. */
public class EntryNotFoundException extends TimetableException {

    public EntryNotFoundException(int id) {
        super("No timetable entry with id " + id + " was found.");
    }
}
