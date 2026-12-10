package exception;

// Validates query strings and throws AppException subclasses on
// invalid situations. Plain arrays only - no java.util collections.
public class RequestValidator {

    // A small allow-list of parameters each page is allowed to receive.
    private static final String[] ALLOWED_KEYS = {"id", "from", "q"};

    // Parses "key=value&key=value" into parallel arrays and validates it.
    // Returns the values in the same order as the keys found.
    // A missing query is fine - pages like the main landing page have
    // no parameters - so an empty query yields an empty result.
    public static String[] validate(String query) throws AppException {
        if (query == null || query.isEmpty()) {
            return new String[0];
        }

        String[] pairs = query.split("&");
        String[] keys = new String[pairs.length];
        String[] values = new String[pairs.length];
        int count = 0;

        for (int i = 0; i < pairs.length; i++) {
            String[] kv = pairs[i].split("=", 2);
            String key = kv[0].trim();

            if (key.isEmpty()) {
                throw new InvalidRequestException("empty parameter name in query");
            }
            if (!isAllowed(key)) {
                throw new InvalidRequestException("unknown parameter '" + key + "'");
            }
            if (kv.length < 2 || kv[1].trim().isEmpty()) {
                throw new MissingRequestException(key);
            }

            keys[count] = key;
            values[count] = kv[1];
            count++;
        }

        // Trim the arrays down to the exact number of entries (plain arrays only).
        String[] result = new String[count];
        for (int i = 0; i < count; i++) {
            result[i] = values[i];
        }
        return result;
    }

    private static boolean isAllowed(String key) {
        for (int i = 0; i < ALLOWED_KEYS.length; i++) {
            if (ALLOWED_KEYS[i].equals(key)) {
                return true;
            }
        }
        return false;
    }
}
