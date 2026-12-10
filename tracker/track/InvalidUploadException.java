package tracker.track;

/** Thrown when an uploaded file is empty or has an unusable name. */
public class InvalidUploadException extends TrackerException {

    public InvalidUploadException(String reason) {
        super(reason);
    }
}
