package timetable;

/**
 * ONE timetable slot (one subject class).
 * Holds the id, subject info, day and time, venue and lecturer.
 */
public class TimetableEntry {

    private final int id;
    private String subjectName;
    private String subjectCode;
    private String day;
    private String startTime;   // "HH:MM" 24-hour, already validated
    private String endTime;
    private String venue;
    private String lecturer;
    private String date;        // optional exact date "YYYY-MM-DD" from the calendar picker

    public TimetableEntry(int id, String subjectName, String subjectCode,
                          String day, String startTime, String endTime,
                          String venue, String lecturer) {
        this(id, subjectName, subjectCode, day, startTime, endTime, venue, lecturer, "");
    }

    public TimetableEntry(int id, String subjectName, String subjectCode,
                          String day, String startTime, String endTime,
                          String venue, String lecturer, String date) {
        this.id = id;
        this.subjectName = subjectName;
        this.subjectCode = subjectCode;
        this.day = day;
        this.startTime = startTime;
        this.endTime = endTime;
        this.venue = venue;
        this.lecturer = lecturer;
        this.date = date == null ? "" : date;
    }

    public int getId()             { return id; }
    public String getSubjectName() { return subjectName; }
    public String getSubjectCode() { return subjectCode; }
    public String getDay()         { return day; }
    public String getStartTime()   { return startTime; }
    public String getEndTime()     { return endTime; }
    public String getVenue()       { return venue; }
    public String getLecturer()    { return lecturer; }
    public String getDate()        { return date; }

    public void setSubjectName(String subjectName) { this.subjectName = subjectName; }
    public void setSubjectCode(String subjectCode) { this.subjectCode = subjectCode; }
    public void setDay(String day)                 { this.day = day; }
    public void setStartTime(String startTime)     { this.startTime = startTime; }
    public void setEndTime(String endTime)         { this.endTime = endTime; }
    public void setVenue(String venue)             { this.venue = venue; }
    public void setLecturer(String lecturer)       { this.lecturer = lecturer; }
    public void setDate(String date)               { this.date = date == null ? "" : date; }

    /** Short one-line summary used in page messages. */
    @Override
    public String toString() {
        String when = date.isEmpty() ? day : day + " " + date;
        return subjectName + " (" + subjectCode + ") - " + when + " "
                + startTime + "-" + endTime + " @ " + venue + " with " + lecturer;
    }

    /** Minutes since midnight, used to compare/overlap times. */
    public int startMinutes() {
        return Timetable.timeToMinutes(startTime);
    }

    public int endMinutes() {
        return Timetable.timeToMinutes(endTime);
    }
}
