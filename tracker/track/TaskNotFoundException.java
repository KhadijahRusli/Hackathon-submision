package tracker.track;

/** Thrown when an action refers to a task id that does not exist. */
public class TaskNotFoundException extends TrackerException {

    public TaskNotFoundException(int id) {
        super("No task with id " + id + " was found.");
    }
}
