package tracker.track;

/**
 * One moment you want to be reminded at, relative to the due date.
 * Plain static ints so it can be stored in the item's int[] reminders.
 */
public class ReminderOption {

    public static final int NONE = 0;
    public static final int ON_TIME = 1;
    public static final int ONE_HOUR_BEFORE = 2;
    public static final int ONE_DAY_BEFORE = 3;
    public static final int THREE_DAYS_BEFORE = 4;
    public static final int ONE_WEEK_BEFORE = 5;

    public static String[] menu() {
        return new String[]{
                "0. No reminder",
                "1. Remind on time (at due date & time)",
                "2. Remind 1 hour before",
                "3. Remind 1 day before",
                "4. Remind 3 days before",
                "5. Remind 1 week before"
        };
    }

    public static String label(int option) {
        switch (option) {
            case NONE: return "No reminder";
            case ON_TIME: return "On time";
            case ONE_HOUR_BEFORE: return "1 hour before";
            case ONE_DAY_BEFORE: return "1 day before";
            case THREE_DAYS_BEFORE: return "3 days before";
            case ONE_WEEK_BEFORE: return "1 week before";
            default: return "Unknown reminder";
        }
    }

    /** Milliseconds before the due date this reminder fires. NONE fires nothing. */
    public static long offsetMillis(int option) {
        switch (option) {
            case ON_TIME: return 0;
            case ONE_HOUR_BEFORE: return 60L * 60 * 1000;
            case ONE_DAY_BEFORE: return 24L * 60 * 60 * 1000;
            case THREE_DAYS_BEFORE: return 3L * 24 * 60 * 60 * 1000;
            case ONE_WEEK_BEFORE: return 7L * 24 * 60 * 60 * 1000;
            default: return -1;
        }
    }
}
