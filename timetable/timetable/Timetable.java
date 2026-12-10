package timetable;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

/**
 * Stores timetable entries in a PLAIN ARRAY (no java.util collections).
 * Provides add / view / edit / delete plus the validation helpers that
 * throw the custom exceptions. Data is saved per logged-in student to
 * timetable_<id>.txt, so each user's schedule survives a restart.
 *
 * To change how many entries fit, edit MAX_ENTRIES below - nothing else
 * in the feature needs touching.
 */
public class Timetable {

    public static final int MAX_ENTRIES = 100;

    private static final String SEP = "~%~";

    private static TimetableEntry[] entries = new TimetableEntry[MAX_ENTRIES];
    private static int count = 0;
    private static int nextId = 1;
    private static String userId = "";

    private Timetable() { } // static class, no instances

    /**
     * Switches to this student's data: loads timetable_<id>.txt if present,
     * otherwise starts an empty schedule. Call once per request.
     */
    public static void setUser(String id) {
        if (id == null) {
            id = "";
        }
        if (id.equals(userId)) {
            return;
        }
        userId = id;
        entries = new TimetableEntry[MAX_ENTRIES];
        count = 0;
        nextId = 1;
        load();
    }

    private static File dataFile() {
        return new File("timetable_" + userId + ".txt");
    }

    private static void load() {
        File f = dataFile();
        if (!f.exists()) {
            return;
        }
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {
                TimetableEntry e = fromLine(line);
                if (e != null) {
                    if (count >= MAX_ENTRIES) {
                        break;
                    }
                    entries[count++] = e;
                    if (e.getId() >= nextId) {
                        nextId = e.getId() + 1;
                    }
                }
            }
        } catch (IOException e) {
            System.out.println("Could not read " + f.getName() + ": " + e.getMessage());
        }
    }

    /** Writes the current entries to timetable_<id>.txt. */
    public static void save() {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(dataFile()))) {
            for (int i = 0; i < count; i++) {
                TimetableEntry e = entries[i];
                bw.write(String.join(SEP,
                        String.valueOf(e.getId()),
                        e.getSubjectName().replace(SEP, " "),
                        e.getSubjectCode().replace(SEP, " "),
                        e.getDay(),
                        e.getStartTime(),
                        e.getEndTime(),
                        e.getVenue().replace(SEP, " "),
                        e.getLecturer().replace(SEP, " "),
                        e.getDate()));
                bw.newLine();
            }
        } catch (IOException e) {
            System.out.println("Could not write " + dataFile().getName() + ": " + e.getMessage());
        }
    }

    private static TimetableEntry fromLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return null;
        }
        String[] parts = line.split(java.util.regex.Pattern.quote(SEP), 9);
        if (parts.length < 9) {
            return null;
        }
        try {
            return new TimetableEntry(Integer.parseInt(parts[0].trim()),
                    parts[1], parts[2], parts[3], parts[4], parts[5], parts[6], parts[7], parts[8]);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ---------- ADD ----------
    // date is optional ("YYYY-MM-DD" from the calendar picker, or "" for a weekly class).
    // When a date is given, the day name is taken FROM the date so they always agree.
    public static TimetableEntry add(String subjectName, String subjectCode,
                                     String day, String startTime, String endTime,
                                     String venue, String lecturer, String date) throws TimetableException {
        validateTime(startTime);
        validateTime(endTime);
        if (timeToMinutes(endTime) <= timeToMinutes(startTime)) {
            throw new InvalidTimeRangeException(startTime, endTime);
        }
        if (date != null && !date.isEmpty()) {
            validateDate(date);
            day = dayFromDate(date);   // calendar wins over the day dropdown
        } else {
            validateDay(day);
        }
        if (count >= MAX_ENTRIES) {
            throw new TimetableFullException(MAX_ENTRIES);
        }
        TimetableEntry e = new TimetableEntry(nextId++, subjectName, subjectCode,
                day, startTime, endTime, venue, lecturer,
                date == null ? "" : date);
        entries[count++] = e;
        save();
        return e;
    }

    // ---------- LOOKUP ----------
    public static TimetableEntry findById(int id) {
        for (int i = 0; i < count; i++) {
            if (entries[i].getId() == id) {
                return entries[i];
            }
        }
        return null;
    }

    /** Returns the entry with this id, or throws if it does not exist. */
    public static TimetableEntry requireById(int id) throws EntryNotFoundException {
        TimetableEntry e = findById(id);
        if (e == null) {
            throw new EntryNotFoundException(id);
        }
        return e;
    }

    // ---------- EDIT ----------
    // Empty string means "keep the current value", same rule as the form.
    public static void edit(int id, String subjectName, String subjectCode,
                            String day, String startTime, String endTime,
                            String venue, String lecturer, String date) throws TimetableException {
        TimetableEntry e = requireById(id);
        if (!startTime.isEmpty()) {
            validateTime(startTime);
            e.setStartTime(startTime);
        }
        if (!endTime.isEmpty()) {
            validateTime(endTime);
            e.setEndTime(endTime);
        }
        // after applying both times, the range must still make sense
        if (timeToMinutes(e.getEndTime()) <= timeToMinutes(e.getStartTime())) {
            throw new InvalidTimeRangeException(e.getStartTime(), e.getEndTime());
        }
        if (!date.isEmpty()) {
            validateDate(date);
            e.setDate(date);
            e.setDay(dayFromDate(date));
        } else if (!day.isEmpty()) {
            validateDay(day);
            e.setDay(day);
        }
        if (!subjectName.isEmpty()) e.setSubjectName(subjectName);
        if (!subjectCode.isEmpty()) e.setSubjectCode(subjectCode);
        if (!venue.isEmpty())       e.setVenue(venue);
        if (!lecturer.isEmpty())    e.setLecturer(lecturer);
        save();
    }

    // ---------- DELETE ----------
    public static void delete(int id) throws EntryNotFoundException {
        for (int i = 0; i < count; i++) {
            if (entries[i].getId() == id) {
                for (int j = i; j < count - 1; j++) {
                    entries[j] = entries[j + 1]; // shift everything left
                }
                entries[count - 1] = null;
                count--;
                save();
                return;
            }
        }
        throw new EntryNotFoundException(id);
    }

    // ---------- VIEW ----------
    public static int getCount() {
        return count;
    }

    /** Returns a NEW array holding only the entries currently in use. */
    public static TimetableEntry[] getEntries() {
        TimetableEntry[] used = new TimetableEntry[count];
        for (int i = 0; i < count; i++) {
            used[i] = entries[i];
        }
        return used;
    }

    /** Entries of one day only, in a new plain array. */
    public static TimetableEntry[] getByDay(String day) throws InvalidDayException {
        validateDay(day);
        int found = 0;
        for (int i = 0; i < count; i++) {
            if (entries[i].getDay().equalsIgnoreCase(day)) {
                found++;
            }
        }
        TimetableEntry[] result = new TimetableEntry[found];
        int n = 0;
        for (int i = 0; i < count; i++) {
            if (entries[i].getDay().equalsIgnoreCase(day)) {
                result[n++] = entries[i];
            }
        }
        return result;
    }

    // ---------- VALIDATION (throws the custom exceptions) ----------
    public static void validateDay(String day) throws InvalidDayException {
        for (String valid : DAYS) {
            if (valid.equalsIgnoreCase(day)) {
                return;
            }
        }
        throw new InvalidDayException(day);
    }

    public static void validateTime(String time) throws InvalidTimeException {
        if (time == null || time.length() != 5 || time.charAt(2) != ':') {
            throw new InvalidTimeException(time);
        }
        for (int i = 0; i < 5; i++) {
            if (i == 2) continue;
            char c = time.charAt(i);
            if (c < '0' || c > '9') {
                throw new InvalidTimeException(time);
            }
        }
        int hour = Integer.parseInt(time.substring(0, 2));
        int minute = Integer.parseInt(time.substring(3, 5));
        if (hour > 23 || minute > 59) {
            throw new InvalidTimeException(time);
        }
    }

    /** Validates a "YYYY-MM-DD" date from the calendar picker. */
    public static void validateDate(String date) throws InvalidDateException {
        if (date == null || date.length() != 10 || date.charAt(4) != '-' || date.charAt(7) != '-') {
            throw new InvalidDateException(date);
        }
        for (int i = 0; i < 10; i++) {
            if (i == 4 || i == 7) continue;
            char c = date.charAt(i);
            if (c < '0' || c > '9') {
                throw new InvalidDateException(date);
            }
        }
        int year = Integer.parseInt(date.substring(0, 4));
        int month = Integer.parseInt(date.substring(5, 7));
        int dayOfMonth = Integer.parseInt(date.substring(8, 10));
        if (month < 1 || month > 12 || dayOfMonth < 1 || dayOfMonth > 31) {
            throw new InvalidDateException(date);
        }
        // length-of-month check, including leap years
        int[] monthLen = {31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};
        if (month == 2 && ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0)) {
            monthLen[1] = 29;
        }
        if (dayOfMonth > monthLen[month - 1]) {
            throw new InvalidDateException(date);
        }
    }

    /** "2026-12-07" -> "Monday". Uses the same formula as java.time but on plain ints. */
    public static String dayFromDate(String date) {
        int year = Integer.parseInt(date.substring(0, 4));
        int month = Integer.parseInt(date.substring(5, 7));
        int dayOfMonth = Integer.parseInt(date.substring(8, 10));
        // Zeller-like congruence: Jan/Feb count as months 13/14 of the previous year
        if (month < 3) {
            month += 12;
            year--;
        }
        int k = year % 100;
        int j = year / 100;
        int h = (dayOfMonth + 13 * (month + 1) / 5 + k + k / 4 + j / 4 + 5 * j) % 7;
        // h: 0=Saturday .. 6=Friday
        int index = (h + 5) % 7; // 0=Monday .. 6=Sunday
        return DAYS[index];
    }

    /** "09:30" -> 570 minutes since midnight. Assumes validateTime passed. */
    public static int timeToMinutes(String time) {
        return Integer.parseInt(time.substring(0, 2)) * 60
                + Integer.parseInt(time.substring(3, 5));
    }

    /** "09:30" -> "9.30am" style label shown on the page. */
    public static String timeLabel(String time) {
        int hour = Integer.parseInt(time.substring(0, 2));
        int minute = Integer.parseInt(time.substring(3, 5));
        String suffix = hour < 12 ? "am" : "pm";
        int display = hour % 12 == 0 ? 12 : hour % 12;
        return display + (minute == 0 ? "" : "." + String.format("%02d", minute)) + suffix;
    }

    public static final String[] DAYS = {"Monday", "Tuesday", "Wednesday",
            "Thursday", "Friday", "Saturday", "Sunday"};
}
