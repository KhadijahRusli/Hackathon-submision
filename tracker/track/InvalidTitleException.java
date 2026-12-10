package tracker.track;

/** Thrown when a task is given a blank or whitespace-only title. */
public class InvalidTitleException extends TrackerException {

    public InvalidTitleException() {
        super("Title cannot be empty. Nothing was changed.");
    }
}
