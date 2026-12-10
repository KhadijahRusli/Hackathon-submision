package exception;

// Parent of all StudyBuddy custom exceptions.
// Subclasses override describe() so one catch block can
// handle them all polymorphically.
public abstract class AppException extends Exception {

    public AppException(String message) {
        super(message);
    }

    // Each subclass describes the situation in its own way.
    public abstract String describe();
}
