package tracker.track;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

/**
 * Holds all tracked items. Pending (not crossed-out) items are listed first.
 * Data is saved per logged-in student to tracker_<id>.txt and reloaded
 * automatically, so each user's assignments/exams survive a restart.
 */
public class Tracker {

    private static final String SEP = "~%~";

    private TrackedItem[] items = new TrackedItem[0];

    // The student whose data this Tracker currently holds.
    private String userId = "";

    // Counter for renumbering tasks as they are loaded from the file.
    private int loadedId = 0;

    public TrackedItem add(TrackedItem item) {
        // Numbering stays 1,2,3,... in order: reuse the smallest free id,
        // so after deleting task i the next task gets number i again.
        int id = 1;
        boolean taken = true;
        while (taken) {
            taken = false;
            for (TrackedItem existing : items) {
                if (existing.getId() == id) {
                    taken = true;
                    id++;
                    break;
                }
            }
        }
        item.assignId(id);
        TrackedItem[] bigger = new TrackedItem[items.length + 1];
        System.arraycopy(items, 0, bigger, 0, items.length);
        bigger[items.length] = item;
        items = bigger;
        save();
        return item;
    }

    /**
     * Switches to this student's data: loads tracker_<id>.txt if present,
     * otherwise starts an empty board. Called once per request with the
     * logged-in ID.
     */
    public void setUser(String id) {
        if (id == null) {
            id = "";
        }
        if (id.equals(userId)) {
            return;   // already holding this student's data
        }
        userId = id;
        items = new TrackedItem[0];
        loadedId = 0;
        load();
    }

    private File dataFile() {
        return new File("tracker_" + userId + ".txt");
    }

    private void load() {
        File f = dataFile();
        if (!f.exists()) {
            return;
        }
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {
                TrackedItem item = fromLine(line);
                if (item != null) {
                    TrackedItem[] bigger = new TrackedItem[items.length + 1];
                    System.arraycopy(items, 0, bigger, 0, items.length);
                    bigger[items.length] = item;
                    items = bigger;
                }
            }
        } catch (IOException e) {
            System.out.println("Could not read " + f.getName() + ": " + e.getMessage());
        }
    }

    private void save() {
        saveNow();
    }

    /** Public so the page can persist edits made directly on items. */
    public void saveNow() {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(dataFile()))) {
            for (TrackedItem item : items) {
                bw.write(toLine(item));
                bw.newLine();
            }
        } catch (IOException e) {
            System.out.println("Could not write " + dataFile().getName() + ": " + e.getMessage());
        }
    }

    // One line per task:
    // type ~%~ title ~%~ due(toString) ~%~ crossed(0/1) ~%~ notes ~%~ rem1,rem2
    private String toLine(TrackedItem item) {
        StringBuilder rem = new StringBuilder();
        int[] reminders = item.getReminders();
        for (int i = 0; i < reminders.length; i++) {
            rem.append(reminders[i]);
            if (i < reminders.length - 1) {
                rem.append(",");
            }
        }
        String notes = item.getNotes().replace(SEP, " ").replace("\n", " ");
        return String.join(SEP, item.getTypeName(), item.getTitle().replace(SEP, " "),
                item.getDue().toString(), item.isCrossedOut() ? "1" : "0", notes, rem.toString());
    }

    private TrackedItem fromLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return null;
        }
        String[] parts = line.split(java.util.regex.Pattern.quote(SEP), 6);
        if (parts.length < 6) {
            return null;
        }
        Date due = Date.parse(parts[2].trim());
        if (due == null) {
            return null;
        }
        String[] remRaw = parts[5].trim().isEmpty() ? new String[0] : parts[5].split(",");
        int[] reminders = new int[remRaw.length];
        int n = 0;
        for (String r : remRaw) {
            try {
                reminders[n++] = Integer.parseInt(r.trim());
            } catch (NumberFormatException e) {
                // skip unreadable reminder
            }
        }
        int[] clean = new int[n];
        System.arraycopy(reminders, 0, clean, 0, n);

        String type = parts[0].trim();
        TrackedItem item;
        if ("Exam".equals(type)) {
            item = new Exam(parts[1], due, clean);
        } else if ("Tutorial".equals(type)) {
            item = new Tutorial(parts[1], due, clean);
        } else {
            item = new Assignment(parts[1], due, clean);
        }
        item.setNotes(parts[4]);
        if ("1".equals(parts[3].trim())) {
            item.crossOut();
        }
        // The line format does not store the id; renumber loaded tasks 1..count
        // in file order (the file was written in pending-first order anyway).
        item.assignId(++loadedId);
        return item;
    }

    public int getCount() {
        return items.length;
    }

    public TrackedItem findById(int id) {
        for (TrackedItem item : items) {
            if (item.getId() == id) {
                return item;
            }
        }
        return null;
    }

    /** Returns the task with this id, or throws if it does not exist. */
    public TrackedItem requireById(int id) throws TaskNotFoundException {
        TrackedItem item = findById(id);
        if (item == null) {
            throw new TaskNotFoundException(id);
        }
        return item;
    }

    public boolean crossOut(int id) throws TaskNotFoundException {
        requireById(id).crossOut();
        save();
        return true;
    }

    public boolean unCross(int id) throws TaskNotFoundException {
        requireById(id).unCross();
        save();
        return true;
    }

    /** Removes the item with this id entirely. Throws if not found. */
    public boolean delete(int id) throws TaskNotFoundException {
        for (int i = 0; i < items.length; i++) {
            if (items[i].getId() == id) {
                TrackedItem[] smaller = new TrackedItem[items.length - 1];
                System.arraycopy(items, 0, smaller, 0, i);
                System.arraycopy(items, i + 1, smaller, i, items.length - 1 - i);
                items = smaller;
                save();
                return true;
            }
        }
        throw new TaskNotFoundException(id);
    }

    /**
     * Renumbers the given (already sorted) pending ids to 1..count in that
     * order and reorders the internal array to match, crossed-out items
     * following at the end. Returns an explanation of the new order.
     */
    public String renumberByPriority(int[] orderedIds, int count, long now) {
        TrackedItem[] reordered = new TrackedItem[items.length];
        int idx = 0;
        for (int i = 0; i < count; i++) {
            TrackedItem item = findById(orderedIds[i]);
            if (item != null) {
                reordered[idx++] = item;
            }
        }
        for (TrackedItem item : items) {
            if (item.isCrossedOut()) {
                reordered[idx++] = item;
            }
        }
        // Any items not covered (defensive) keep relative order at the end
        for (TrackedItem item : items) {
            boolean included = false;
            for (int i = 0; i < idx; i++) {
                if (reordered[i] == item) {
                    included = true;
                    break;
                }
            }
            if (!included) {
                reordered[idx++] = item;
            }
        }

        items = new TrackedItem[idx];
        System.arraycopy(reordered, 0, items, 0, idx);

        save();   // persist the new priority order so it survives a restart

        StringBuilder order = new StringBuilder("New priority order: ");
        for (int i = 0; i < items.length; i++) {
            items[i].assignId(i + 1);
            if (!items[i].isCrossedOut()) {
                order.append("#").append(i + 1).append(" ").append(items[i].getTitle());
                if (items[i].isOverdue(now)) {
                    order.append(" (overdue)");
                }
                order.append(i < items.length - 1 ? " → " : "");
            }
        }
        return order.toString();
    }

    /**
     * Changes an item's type (assignment/tutorial/exam/other) by replacing it
     * with a new instance of the right class, keeping id, state and reminders.
     * Returns false if the id is unknown or the type name is invalid.
     */
    public boolean changeType(int id, String type) throws TaskNotFoundException {
        TrackedItem old = requireById(id);
        TrackedItem replacement;
        if ("assignment".equals(type)) {
            replacement = new Assignment(old.getTitle(), old.getDue(), old.getReminders());
        } else if ("tutorial".equals(type)) {
            replacement = new Tutorial(old.getTitle(), old.getDue(), old.getReminders());
        } else if ("exam".equals(type)) {
            replacement = new Exam(old.getTitle(), old.getDue(), old.getReminders());
        } else if ("other".equals(type)) {
            replacement = new Other(old.getTitle(), old.getDue(), old.getReminders());
        } else {
            throw new TaskNotFoundException(id);   // unknown type string
        }
        replacement.assignId(id);
        if (old.isCrossedOut()) {
            replacement.crossOut();
        }
        for (int i = 0; i < items.length; i++) {
            if (items[i].getId() == id) {
                items[i] = replacement;
                return true;
            }
        }
        return false;
    }

    /** Pending items first, crossed-out items last. */
    public String[] listAll() {
        TrackedItem[] ordered = itemsPendingFirst();
        String[] lines = new String[ordered.length];
        for (int i = 0; i < ordered.length; i++) {
            lines[i] = ordered[i].toString();
        }
        return lines;
    }

    /** All items, pending first. Used by the web page to render each item. */
    public TrackedItem[] getItems() {
        return itemsPendingFirst();
    }

    private TrackedItem[] itemsPendingFirst() {
        TrackedItem[] ordered = new TrackedItem[items.length];
        int i = 0;
        for (TrackedItem item : items) {
            if (!item.isCrossedOut()) {
                ordered[i++] = item;
            }
        }
        for (TrackedItem item : items) {
            if (item.isCrossedOut()) {
                ordered[i++] = item;
            }
        }
        return ordered;
    }

    /**
     * Returns reminder messages whose moment has arrived (within the
     * last 24 hours), so the page shows them without nagging forever.
     */
    public String[] collectDueReminders(long now) {
        String[] all = new String[items.length];
        int count = 0;
        for (TrackedItem item : items) {
            if (item.isCrossedOut()) {
                continue;   // finished work needs no reminders
            }
            long due = item.getDue().toMillis();
            for (int option : item.getReminders()) {
                long offset = ReminderOption.offsetMillis(option);
                if (offset < 0) {
                    continue;   // NONE or unknown
                }
                long fireAt = due - offset;
                if (fireAt <= now && now < fireAt + 24L * 60 * 60 * 1000) {
                    all[count++] = "!! " + item.getTypeName() + " \"" + item.getTitle()
                            + "\" is due at " + item.getDue() + " ("
                            + ReminderOption.label(option) + ")";
                }
            }
        }
        String[] messages = new String[count];
        System.arraycopy(all, 0, messages, 0, count);
        return messages;
    }
}
