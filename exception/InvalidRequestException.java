package exception;

// Thrown when a request parameter is invalid (e.g., malformed query).
public class InvalidRequestException extends AppException {

    public InvalidRequestException(String message) {
        super(message);
    }

    @Override
    public String describe() {
        return "Invalid request: " + getMessage();
    }
}
