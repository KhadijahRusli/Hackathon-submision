package tracker.track;

/**
 * Base class of all custom exceptions in the tracker feature.
 * Checked, so callers must decide how to handle failures.
 */
public abstract class TrackerException extends Exception {

    public TrackerException(String message) {
        super(message);
    }
}
