package tracker.track;

/**
 * A piece of school work the user wants to track: an assignment,
 * a tutorial or an exam. Crossed-out items are finished work.
 */
public abstract class TrackedItem {

    private String title;
    private Date due;
    private boolean crossedOut;
    private int[] reminders;   // holds ReminderOption values
    private String notes;      // free-text notes the user writes

    private int id;   // assigned by Tracker when added

    protected TrackedItem(String title, Date due, int[] reminders) {
        this.title = title;
        this.due = due;
        this.crossedOut = false;
        this.id = 0;
        this.notes = "";
        this.reminders = reminders == null ? new int[0] : reminders;
    }

    /** Called by Tracker to give the item its sequential id. */
    void assignId(int id) {
        this.id = id;
    }

    public void setTitle(String title) throws InvalidTitleException {
        if (title == null || title.trim().isEmpty()) {
            throw new InvalidTitleException();
        }
        this.title = title.trim();
    }

    public void setDue(Date due) throws InvalidDueDateException {
        if (due == null) {
            throw new InvalidDueDateException();
        }
        this.due = due;
    }

    public String getNotes() {
        return notes == null ? "" : notes;
    }

    public void setNotes(String notes) {
        this.notes = notes == null ? "" : notes;
    }

    public String getTypeName() {
        // Assignment -> Assignment, Exam -> Exam, Tutorial -> Tutorial
        String cls = getClass().getSimpleName();
        return cls;
    }

    public String getTitle() {
        return title;
    }

    public Date getDue() {
        return due;
    }

    public boolean isCrossedOut() {
        return crossedOut;
    }

    public void crossOut() {
        crossedOut = true;
    }

    public void unCross() {
        crossedOut = false;
    }

    public int getId() {
        return id;
    }

    public int[] getReminders() {
        return reminders;
    }

    /** Adds a reminder option; 0 (none) clears all others. */
    public void addReminder(int option) throws InvalidReminderException {
        if (option < ReminderOption.NONE || option > ReminderOption.ONE_WEEK_BEFORE) {
            throw new InvalidReminderException(option);
        }
        if (option == ReminderOption.NONE) {
            // Choosing "No reminder" clears all others
            reminders = new int[0];
            return;
        }
        for (int r : reminders) {
            if (r == option) {
                return;
            }
        }
        int[] bigger = new int[reminders.length + 1];
        System.arraycopy(reminders, 0, bigger, 0, reminders.length);
        bigger[reminders.length] = option;
        reminders = bigger;
    }

    /** Removes a reminder option. Removing NONE clears everything. */
    public void removeReminder(int option) throws InvalidReminderException {
        if (option < ReminderOption.NONE || option > ReminderOption.ONE_WEEK_BEFORE) {
            throw new InvalidReminderException(option);
        }
        if (option == ReminderOption.NONE) {
            reminders = new int[0];
            return;
        }
        int count = 0;
        for (int r : reminders) {
            if (r != option) {
                count++;
            }
        }
        int[] smaller = new int[count];
        int i = 0;
        for (int r : reminders) {
            if (r != option) {
                smaller[i++] = r;
            }
        }
        reminders = smaller;
    }

    public boolean isOverdue(long now) {
        return !crossedOut && due.toMillis() < now;
    }

    /** How long past the due date this unfinished task has been dragged, e.g. "2 days, 3 hours". */
    public String overdueDuration(long now) {
        long ms = now - due.toMillis();
        long minutes = ms / (60L * 1000);
        long days = minutes / (24L * 60);
        long hours = (minutes % (24L * 60)) / 60;
        minutes = minutes % 60;
        StringBuilder sb = new StringBuilder();
        if (days > 0) {
            sb.append(days).append(days == 1 ? " day" : " days");
        }
        if (hours > 0) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(hours).append(hours == 1 ? " hour" : " hours");
        }
        if (sb.length() == 0 || days == 0) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(minutes).append(minutes == 1 ? " minute" : " minutes");
        }
        return sb.toString();
    }

    public String remindersAsString() {
        if (reminders.length == 0) {
            return "No reminder";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < reminders.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(ReminderOption.label(reminders[i]));
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return "[" + (crossedOut ? "X" : " ") + "] #" + id + " " + getTypeName()
                + ": " + title + " (due " + due + ") Reminders: " + remindersAsString();
    }
}
