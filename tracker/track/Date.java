package tracker.track;

import java.util.Calendar;

/**
 * A simple date & time value: year, month, day, hour, minute.
 * Written by hand instead of java.time so it compiles on old JDKs,
 * matching the rest of the project.
 */
public class Date {

    private final int year;
    private final int month;   // 1-12
    private final int day;     // 1-31
    private final int hour;    // 0-23
    private final int minute;  // 0-59

    private Date(int year, int month, int day, int hour, int minute) {
        this.year = year;
        this.month = month;
        this.day = day;
        this.hour = hour;
        this.minute = minute;
    }

    /**
     * Parses "YYYY-MM-DD HH:MM" (typed by hand) or "YYYY-MM-DDTHH:MM"
     * (from the browser date-time picker), e.g. "2026-12-03 14:30".
     * Returns null if the text does not match either format.
     */
    public static Date parse(String raw) {
        if (raw == null) {
            return null;
        }
        raw = raw.trim();
        if (raw.length() != 16 || raw.charAt(4) != '-' || raw.charAt(7) != '-'
                || raw.charAt(13) != ':') {
            return null;
        }
        char sep = raw.charAt(10);
        if (sep != ' ' && sep != 'T') {
            return null;
        }
        try {
            int year = Integer.parseInt(raw.substring(0, 4));
            int month = Integer.parseInt(raw.substring(5, 7));
            int day = Integer.parseInt(raw.substring(8, 10));
            int hour = Integer.parseInt(raw.substring(11, 13));
            int minute = Integer.parseInt(raw.substring(14, 16));
            if (month < 1 || month > 12 || day < 1 || day > 31
                    || hour < 0 || hour > 23 || minute < 0 || minute > 59) {
                return null;
            }
            return new Date(year, month, day, hour, minute);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Milliseconds since epoch, matching System.currentTimeMillis(). */
    public long toMillis() {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month - 1, day, hour, minute, 0);
        return c.getTimeInMillis();
    }

    public static Date fromMillis(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return new Date(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.HOUR_OF_DAY),
                c.get(Calendar.MINUTE));
    }

    public boolean isBefore(Date other) {
        return toMillis() < other.toMillis();
    }

    @Override
    public String toString() {
        return String.format("%04d-%02d-%02d %02d:%02d", year, month, day, hour, minute);
    }
}
