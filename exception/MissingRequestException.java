package exception;

// Thrown when a required request parameter is missing entirely.
public class MissingRequestException extends AppException {

    private final String parameter;

    public MissingRequestException(String parameter) {
        super("Missing parameter: " + parameter);
        this.parameter = parameter;
    }

    public String getParameter() {
        return parameter;
    }

    @Override
    public String describe() {
        return "Missing required parameter '" + parameter + "'.";
    }
}
