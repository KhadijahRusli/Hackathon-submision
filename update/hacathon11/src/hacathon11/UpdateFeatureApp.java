package hacathon11;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Scanner;

/**
 * UPDATE FEATURE for studyBuddy.
 *
 * Rules honoured:
 *  - Plain arrays ONLY, no java.util collections (no ArrayList / HashMap / etc.)
 *  - Each update's info is easy to edit (per-field edit menu)
 *  - Updates can be MINIMIZED (collapsed to one line) or expanded (full view)
 *  - Sort by LATEST or OLDEST
 *  - Attach files: documents and pictures (copied into "attachments" folder)
 *  - Creative console UI (boxes, banners, icons, colour tags)
 *
 * Drop-in integration: in CommunityApp add a menu constant, e.g.
 *   private static final int MENU_UPDATES = 8;
 * and in run()'s switch:
 *   case MENU_UPDATES: new UpdateFeatureApp().run(); break;
 */
public class UpdateFeatureApp {

    private static final int ACT_VIEW_ALL = 1;
    private static final int ACT_ADD_UPDATE = 2;
    private static final int ACT_EDIT_UPDATE = 3;
    private static final int ACT_TOGGLE_MINIMIZE = 4;
    private static final int ACT_SORT = 5;
    private static final int ACT_ATTACH_FILE = 6;
    private static final int ACT_OPEN_ATTACHMENT = 7;
    private static final int ACT_DELETE_UPDATE = 8;
    private static final int ACT_EXIT = 9;

    private final UpdateBoard board = new UpdateBoard();
    private final Scanner scanner = new Scanner(System.in);
    private int sortMode = UpdateBoard.SORT_LATEST;

    public static void main(String[] args) {
        new UpdateFeatureApp().run();
    }

    public void run() {
        printBanner();
        boolean running = true;
        while (running) {
            printMenu();
            int choice = readInt("  Select: ");
            System.out.println();
            switch (choice) {
                case ACT_VIEW_ALL: handleViewAll(); break;
                case ACT_ADD_UPDATE: handleAddUpdate(); break;
                case ACT_EDIT_UPDATE: handleEditUpdate(); break;
                case ACT_TOGGLE_MINIMIZE: handleToggleMinimize(); break;
                case ACT_SORT: handleSort(); break;
                case ACT_ATTACH_FILE: handleAttachFile(); break;
                case ACT_OPEN_ATTACHMENT: handleOpenAttachment(); break;
                case ACT_DELETE_UPDATE: handleDeleteUpdate(); break;
                case ACT_EXIT:
                    running = false;
                    System.out.println("  * Updates saved. Goodbye! *");
                    break;
                default:
                    System.out.println("  !! Invalid option, please try again.");
            }
            System.out.println();
        }
    }

    // ---------------------------------------------------------------- UI

    private void printBanner() {
        System.out.println("  ======================================================");
        System.out.println("  ||  \\  /  |  |   ____  _   _ _   _ _____ ____       ||");
        System.out.println("  ||   \\/   |  |  |  _ \\| | | | \\ | |_   _|  _ \\      ||");
        System.out.println("  ||   ||   |  |  | |_) | | | |  \\| | | | | |_) |     ||");
        System.out.println("  ||   ||   |  |  |  _ <| |_| | |\\  | | | |  __/      ||");
        System.out.println("  ||   ||   |__|  |_| \\_\\\\___/|_| \\_| |_| |_|         ||");
        System.out.println("  ||        ~ studyBuddy Update Board ~                ||");
        System.out.println("  ======================================================");
    }

    private void printMenu() {
        System.out.println("  +==================== UPDATE MENU ===================+");
        System.out.println("  |  " + ACT_VIEW_ALL + ". View all updates          "
                + ACT_ADD_UPDATE + ". Add new update        |");
        System.out.println("  |  " + ACT_EDIT_UPDATE + ". Edit an update            "
                + ACT_TOGGLE_MINIMIZE + ". Minimize / expand     |");
        System.out.println("  |  " + ACT_SORT + ". Sort (current: " + sortLabel() + ")"
                + pad(19 - sortLabel().length()) + ACT_ATTACH_FILE + ". Attach a file        |");
        System.out.println("  |  " + ACT_OPEN_ATTACHMENT + ". Open attachment           "
                + ACT_DELETE_UPDATE + ". Delete an update      |");
        System.out.println("  |  " + ACT_EXIT + ". Exit & save                                       |");
        System.out.println("  +====================================================+");
    }

    private String sortLabel() {
        return sortMode == UpdateBoard.SORT_LATEST ? "LATEST" : "OLDEST";
    }

    private String pad(int n) {
        if (n < 1) {
            n = 1;
        }
        String s = "";
        for (int i = 0; i < n; i++) {
            s += " ";
        }
        return s;
    }

    // ------------------------------------------------------- handlers

    private void handleViewAll() {
        UpdatePost[] list = board.getSorted(sortMode);
        if (list.length == 0) {
            System.out.println("  (no updates yet - pick " + ACT_ADD_UPDATE + " to post the first one!)");
            return;
        }
        System.out.println("  Showing " + list.length + " update(s), sorted " + sortLabel()
                + " first. [MIN] = minimized.");
        for (int i = 0; i < list.length; i++) {
            printCard(list[i], i + 1);
        }
    }

    /**
     * Creative "card" view. A minimized update collapses to a single
     * title line; an expanded one shows every field in a pretty box.
     */
    private void printCard(UpdatePost p, int num) {
        String edge = "  +" + repeat('-', 54) + "+";
        System.out.println(edge);
        System.out.println("  | #" + pad2(num) + "  " + p.getTypeTag() + "  " + p.getStatusTag()
                + "  ID:" + p.getId() + "                    |");
        System.out.println("  | " + fit(p.getTitle(), 52) + " |");
        if (!p.isMinimized()) {
            System.out.println("  |" + repeat('-', 56) + "|");
            System.out.println("  | Category : " + fit(p.getCategory(), 44) + " |");
            System.out.println("  | Details  : " + fit(p.getDetails(), 44) + " |");
            System.out.println("  | Posted   : " + fit(p.getCreatedRaw() + " by " + p.getAuthor(), 44) + " |");
            System.out.println("  | Updated  : " + fit(p.getLastModifiedRaw(), 44) + " |");
            String[] att = p.getAttachments();
            if (att.length == 0) {
                System.out.println("  | Files    : (none)                                   |");
            } else {
                for (int i = 0; i < att.length; i++) {
                    System.out.println("  | File " + (i + 1) + "    : " + fit(iconFor(att[i]) + " " + att[i], 44) + " |");
                }
            }
        }
        System.out.println(edge);
    }

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private String iconFor(String fileName) {
        String lower = fileName.toLowerCase();
        if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                || lower.endsWith(".gif") || lower.endsWith(".bmp")) {
            return "[PIC]";
        }
        if (lower.endsWith(".pdf") || lower.endsWith(".doc") || lower.endsWith(".docx")
                || lower.endsWith(".txt") || lower.endsWith(".ppt") || lower.endsWith(".pptx")
                || lower.endsWith(".xls") || lower.endsWith(".xlsx")) {
            return "[DOC]";
        }
        return "[FILE]";
    }

    private String repeat(char c, int n) {
        String s = "";
        for (int i = 0; i < n; i++) {
            s += c;
        }
        return s;
    }

    private String pad2(int n) {
        return n < 10 ? n + " " : String.valueOf(n);
    }

    /** Truncate long text so cards stay in a neat box shape. */
    private String fit(String s, int width) {
        if (s == null) {
            s = "";
        }
        if (s.length() > width) {
            return s.substring(0, width - 3) + "...";
        }
        String out = s;
        while (out.length() < width) {
            out += " ";
        }
        return out;
    }

    private void handleAddUpdate() {
        System.out.println("  --- New Update ---");
        String title = readLine("  Title: ");
        if (title.isEmpty()) {
            System.out.println("  !! Title cannot be empty. Cancelled.");
            return;
        }
        String category = readLine("  Category (e.g. Study, Campus, Clubs): ");
        if (category.isEmpty()) {
            System.out.println("  !! Category cannot be empty. Cancelled.");
            return;
        }
        String details = readLine("  Details (one line): ");
        String author = readLine("  Your ID (blank = S001): ");
        if (author.isEmpty()) {
            author = "S001";
        }
        UpdatePost created = null;
        try {
            created = board.addUpdate(title, category, details, author);
            System.out.println("  >> Added & saved: " + created.getId() + " - " + created.getTitle());
        } catch (EmptyFieldException e) {
            System.out.println("  !! " + e.getMessage() + " Cancelled.");
            return;
        }
        String wantFile = readLine("  Attach a file now? (y/N): ");
        if (wantFile.equalsIgnoreCase("y")) {
            attachTo(created);
        }
    }

    private void handleEditUpdate() {
        UpdatePost p = pickUpdate("edit");
        if (p == null) {
            return;
        }
        boolean editing = true;
        while (editing) {
            System.out.println("  +------------- EDIT " + p.getId() + " -------------+");
            System.out.println("  | 1. Title      : " + fit(p.getTitle(), 34) + "|");
            System.out.println("  | 2. Category   : " + fit(p.getCategory(), 34) + "|");
            System.out.println("  | 3. Details    : " + fit(p.getDetails(), 34) + "|");
            System.out.println("  | 4. Author     : " + fit(p.getAuthor(), 34) + "|");
            System.out.println("  | 5. Done editing                        |");
            System.out.println("  +----------------------------------------+");
            int c = readInt("  Edit which field? ");
            if (c == 5) {
                editing = false;
            } else if (c >= 1 && c <= 4) {
                String label = (c == 1) ? "New title" : (c == 2) ? "New category"
                        : (c == 3) ? "New details" : "New author";
                String val = readLine("  " + label + " (blank = keep): ");
                if (!val.isEmpty()) {
                    try {
                        board.editUpdate(p.getId(), c, val);
                        System.out.println("  >> Field updated.");
                    } catch (UpdateException e) {
                        System.out.println("  !! " + e.getMessage());
                    }
                }
            } else {
                System.out.println("  !! Invalid choice.");
            }
        }
    }

    private void handleToggleMinimize() {
        UpdatePost p = pickUpdate("minimize / expand");
        if (p == null) {
            return;
        }
        p.setMinimized(!p.isMinimized());
        board.save();
        System.out.println("  >> " + p.getId() + " is now " + (p.isMinimized() ? "[MIN] minimized" : "[EXP] expanded") + ".");
    }

    private void handleSort() {
        System.out.println("  1. Latest first   2. Oldest first");
        int c = readInt("  Sort by: ");
        sortMode = (c == 2) ? UpdateBoard.SORT_OLDEST : UpdateBoard.SORT_LATEST;
        System.out.println("  >> Will display " + sortLabel() + " first.");
    }

    private void handleAttachFile() {
        UpdatePost p = pickUpdate("attach a file to");
        if (p == null) {
            return;
        }
        attachTo(p);
    }

    private void attachTo(UpdatePost p) {
        String path = readLine("  Full file path (document or picture): ");
        if (path.isEmpty()) {
            System.out.println("  !! Cancelled.");
            return;
        }
        try {
            String result = board.attachFile(p.getId(), path);
            System.out.println("  " + result);
        } catch (UpdateException e) {
            System.out.println("  !! " + e.getMessage());
        }
    }

    private void handleOpenAttachment() {
        UpdatePost p = pickUpdate("open a file from");
        if (p == null) {
            return;
        }
        String[] att = p.getAttachments();
        if (att.length == 0) {
            System.out.println("  !! No attachments on this update.");
            return;
        }
        for (int i = 0; i < att.length; i++) {
            System.out.println("  " + (i + 1) + ". " + iconFor(att[i]) + " " + att[i]);
        }
        int c = readInt("  Open which file? ");
        if (c >= 1 && c <= att.length) {
            System.out.println("  " + board.openAttachment(p.getId(), att[c - 1]));
        } else {
            System.out.println("  !! Invalid choice.");
        }
    }

    private void handleDeleteUpdate() {
        UpdatePost p = pickUpdate("delete");
        if (p == null) {
            return;
        }
        String sure = readLine("  Really delete \"" + p.getTitle() + "\"? (y/N): ");
        if (sure.equalsIgnoreCase("y")) {
            try {
                board.deleteUpdate(p.getId());
                System.out.println("  >> Deleted.");
            } catch (UpdateNotFoundException e) {
                System.out.println("  !! " + e.getMessage());
            }
        } else {
            System.out.println("  Cancelled.");
        }
    }

    private UpdatePost pickUpdate(String purpose) {
        UpdatePost[] list = board.getSorted(sortMode);
        if (list.length == 0) {
            System.out.println("  !! No updates to " + purpose + ".");
            return null;
        }
        handleViewAll();
        String id = readLine("  Enter ID of update to " + purpose + " (e.g. U001): ").toUpperCase();
        UpdatePost p = board.findById(id);
        if (p == null) {
            System.out.println("  !! No update found with ID " + id);
            return null;
        }
        return p;
    }

    // ------------------------------------------------------- input helpers

    private String readLine(String prompt) {
        System.out.print(prompt);
        String line = scanner.nextLine();
        return line == null ? "" : line.trim();
    }

    private int readInt(String prompt) {
        while (true) {
            String raw = readLine(prompt);
            try {
                return Integer.parseInt(raw);
            } catch (NumberFormatException e) {
                System.out.println("  Please enter a number.");
            }
        }
    }
}

// ============================ UpdatePost ============================

class UpdatePost {

    public static final String SEP = "~%~"; // safe separator: won't appear in text

    private final String id;
    private String title;
    private String category;
    private String details;
    private String author;
    private final String createdDateTime; // yyyy-MM-dd HH:mm
    private String lastModified;          // yyyy-MM-dd HH:mm
    private boolean minimized;
    private String[] attachments; // stored as copies inside attachments/ folder
    private int attCount;

    public UpdatePost(String id, String title, String category, String details,
                      String author, String createdDateTime, String lastModified,
                      boolean minimized, String[] attachments, int attCount) {
        this.id = id;
        this.title = title;
        this.category = category;
        this.details = details;
        this.author = author;
        this.createdDateTime = createdDateTime;
        this.lastModified = lastModified;
        this.minimized = minimized;
        this.attachments = new String[attachments.length == 0 ? 4 : attachments.length];
        attCount = 0;
        for (int i = 0; i < attachments.length; i++) {
            if (attachments[i] != null && !attachments[i].isEmpty()) {
                this.attachments[attCount++] = attachments[i];
            }
        }
        this.attCount = attCount;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getCategory() { return category; }
    public String getDetails() { return details; }
    public String getAuthor() { return author; }
    public LocalDateTime getCreatedDateTime() {
        return LocalDateTime.parse(createdDateTime.replace(' ', 'T'));
    }
    public String getCreatedRaw() { return createdDateTime; }
    public String getLastModifiedRaw() { return lastModified; }
    public boolean isMinimized() { return minimized; }
    public int getAttachmentCount() { return attCount; }

    public void setField(int field, String value) {
        if (field == 1) {
            title = value;
        } else if (field == 2) {
            category = value;
        } else if (field == 3) {
            details = value;
        } else if (field == 4) {
            author = value;
        }
        lastModified = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }

    public void setMinimized(boolean m) {
        minimized = m;
    }

    public void addAttachment(String name) {
        if (attCount == attachments.length) {
            String[] bigger = new String[attachments.length + attachments.length / 2 + 1];
            for (int i = 0; i < attCount; i++) {
                bigger[i] = attachments[i];
            }
            attachments = bigger;
        }
        attachments[attCount++] = name;
    }

    public String[] getAttachments() {
        String[] out = new String[attCount];
        for (int i = 0; i < attCount; i++) {
            out[i] = attachments[i];
        }
        return out;
    }

    /** Sort key: created timestamp string sorts lexicographically == chronologically. */
    public String getSortKey() {
        return createdDateTime;
    }    public String getTypeTag() {
        return attCount > 0 ? "[HAS-FILE]" : "[TEXT]";
    }

    public String getStatusTag() {
        return minimized ? "[MIN]" : "[EXP]";
    }

    public String toLine() {
        String att = "";
        for (int i = 0; i < attCount; i++) {
            att += attachments[i] + (i < attCount - 1 ? ";" : "");
        }
        return String.join(SEP, id, title.replace(SEP, " "), category.replace(SEP, " "),
                details.replace(SEP, " "), author, createdDateTime, lastModified,
                minimized ? "1" : "0", att);
    }

    public static UpdatePost fromLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return null;
        }
        String[] parts = line.split(SEP.replace("|", "\\|").replace("~", "\\~").replace("%", "\\%"), 9);
        if (parts.length < 9) {
            return null;
        }
        String[] att = new String[4];
        int n = 0;
        if (!parts[8].trim().isEmpty()) {
            String[] files = parts[8].split(";");
            att = new String[files.length];
            for (int i = 0; i < files.length; i++) {
                att[i] = files[i].trim();
            }
            n = files.length;
        }
        try {
            return new UpdatePost(parts[0], parts[1], parts[2], parts[3], parts[4],
                    parts[5], parts[6], "1".equals(parts[7].trim()), att, n);
        } catch (Exception e) {
            return null;
        }
    }
}

// ============================ UpdateBoard ============================

// ============================ Custom Exceptions ============================

/** Base exception for everything that goes wrong in the Updates feature. */
class UpdateException extends Exception {

    public UpdateException(String message) {
        super(message);
    }
}

/** Thrown when a required field (title, category, ...) is null, empty or blank. */
class EmptyFieldException extends UpdateException {

    private final String fieldName;

    public EmptyFieldException(String fieldName) {
        super("Field '" + fieldName + "' cannot be empty.");
        this.fieldName = fieldName;
    }

    public String getFieldName() {
        return fieldName;
    }
}

/** Thrown when an update ID (e.g. U001) does not exist on the board. */
class UpdateNotFoundException extends UpdateException {

    private final String id;

    public UpdateNotFoundException(String id) {
        super("No update found with ID: " + id);
        this.id = id;
    }

    public String getId() {
        return id;
    }
}

/** Thrown when an attachment file does not exist, is a folder, or fails to copy. */
class AttachmentException extends UpdateException {

    private final String filePath;

    public AttachmentException(String filePath, String reason) {
        super("Attachment problem with '" + filePath + "': " + reason);
        this.filePath = filePath;
    }

    public String getFilePath() {
        return filePath;
    }
}

class UpdateBoard {    public static final int SORT_LATEST = 0;
    public static final int SORT_OLDEST = 1;

    private static final String ATTACH_DIR = "attachments";
    private static final String SEP = UpdatePost.SEP;

    private UpdatePost[] updates;
    private int count;
    private String userId = "";

    public UpdateBoard() {
        updates = new UpdatePost[10];
        count = 0;
    }

    /**
     * Switches to this student's data: loads updates_<id>.txt if present,
     * otherwise seeds the shared starter board. Call once per request.
     */
    public void setUser(String id) {
        if (id == null) {
            id = "";
        }
        if (id.equals(userId)) {
            return;
        }
        userId = id;
        updates = new UpdatePost[10];
        count = 0;
        load();
    }

    private File dataFile() {
        return new File("updates_" + userId + ".txt");
    }

    public UpdatePost addUpdate(String title, String category, String details, String author)
            throws EmptyFieldException {
        if (title == null || title.trim().isEmpty()) {
            throw new EmptyFieldException("title");
        }
        if (category == null || category.trim().isEmpty()) {
            throw new EmptyFieldException("category");
        }
        if (count == updates.length) {
            grow();
        }
        String nextId = String.format("U%03d", count + 1);
        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        UpdatePost p = new UpdatePost(nextId, title.trim(), category.trim(), details, author, now, now, false, new String[0], 0);
        updates[count++] = p;
        save();
        return p;
    }

    public boolean editUpdate(String id, int field, String value) throws UpdateException {
        if (value == null || value.trim().isEmpty()) {
            throw new EmptyFieldException("edited value");
        }
        UpdatePost p = findById(id);
        if (p == null) {
            throw new UpdateNotFoundException(id);
        }
        p.setField(field, value.trim());
        save();
        return true;
    }

    public boolean deleteUpdate(String id) throws UpdateNotFoundException {
        int idx = -1;
        for (int i = 0; i < count; i++) {
            if (updates[i].getId().equalsIgnoreCase(id)) {
                idx = i;
                break;
            }
        }
        if (idx < 0) {
            throw new UpdateNotFoundException(id);
        }
        for (int i = idx; i < count - 1; i++) {
            updates[i] = updates[i + 1];
        }
        updates[count - 1] = null;
        count--;
        save();
        return true;
    }

    public String attachFile(String id, String sourcePath) throws UpdateException {
        UpdatePost p = findById(id);
        if (p == null) {
            throw new UpdateNotFoundException(id);
        }
        if (sourcePath == null || sourcePath.trim().isEmpty()) {
            throw new AttachmentException("", "path is empty");
        }
        File src = new File(sourcePath.trim());
        if (!src.exists() || !src.isFile()) {
            throw new AttachmentException(sourcePath.trim(), "file does not exist");
        }
        File dir = new File(ATTACH_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        String safeName = System.currentTimeMillis() + "_" + src.getName();
        File dest = new File(dir, safeName);
        boolean copied = copyFile(src, dest);
        if (!copied) {
            throw new AttachmentException(src.getName(), "could not copy into " + ATTACH_DIR + "/");
        }
        p.addAttachment(dest.getPath());
        p.setField(0, p.getTitle()); // touch lastModified via setField (title unchanged)
        save();
        return ">> Attached " + iconGuess(src.getName()) + " " + src.getName()
                + " to " + id + " (copy kept in " + ATTACH_DIR + "/).";
    }

    private String iconGuess(String name) {
        String lower = name.toLowerCase();
        if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                || lower.endsWith(".gif") || lower.endsWith(".bmp")) {
            return "[PIC]";
        }
        return "[DOC]";
    }

    public String openAttachment(String id, String storedPath) {
        UpdatePost p = findById(id);
        if (p == null) {
            return "!! No update with ID " + id;
        }
        File f = new File(storedPath);
        if (!f.exists()) {
            return "!! Stored file missing: " + storedPath;
        }
        try {
            java.awt.Desktop.getDesktop().open(f);
            return ">> Opened " + f.getName();
        } catch (Exception e) {
            return "!! Cannot open on this system: " + e.getMessage();
        }
    }

    public UpdatePost findById(String id) {
        for (int i = 0; i < count; i++) {
            if (updates[i].getId().equalsIgnoreCase(id)) {
                return updates[i];
            }
        }
        return null;
    }

    /** True when an update with this exact title is already on the board. */
    public boolean hasTitle(String title) {
        if (title == null) {
            return false;
        }
        for (int i = 0; i < count; i++) {
            if (updates[i].getTitle().equalsIgnoreCase(title.trim())) {
                return true;
            }
        }
        return false;
    }

    /** Selection sort (plain array, no collections). Stable sortMode. */
    public UpdatePost[] getSorted(int sortMode) {
        UpdatePost[] arr = new UpdatePost[count];
        for (int i = 0; i < count; i++) {
            arr[i] = updates[i];
        }
        for (int i = 0; i < arr.length - 1; i++) {
            int best = i;
            for (int j = i + 1; j < arr.length; j++) {
                int cmp = arr[j].getSortKey().compareTo(arr[best].getSortKey());
                boolean takeJ = (sortMode == SORT_OLDEST) ? (cmp < 0) : (cmp > 0);
                if (takeJ) {
                    best = j;
                }
            }
            UpdatePost tmp = arr[i];
            arr[i] = arr[best];
            arr[best] = tmp;
        }
        return arr;
    }

    private void grow() {
        int newSize = updates.length + updates.length / 2;
        if (newSize <= updates.length) {
            newSize = updates.length + 1;
        }
        UpdatePost[] bigger = new UpdatePost[newSize];
        for (int i = 0; i < count; i++) {
            bigger[i] = updates[i];
        }
        updates = bigger;
    }

    private void load() {
        File f = dataFile();
        if (!f.exists()) {
            seedDefaults();
            save();
            return;
        }
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {
                UpdatePost p = UpdatePost.fromLine(line);
                if (p != null) {
                    if (count == updates.length) {
                        grow();
                    }
                    updates[count++] = p;
                }
            }
        } catch (IOException e) {
            System.out.println("Could not read " + f.getName() + ": " + e.getMessage());
        }
    }

    private void seedDefaults() {
        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        updates[count++] = new UpdatePost("U001", "Midterm revision week starts",
                "Study", "Free past-year papers at the resource room.", "S001", now, now, false, new String[0], 0);
        updates[count++] = new UpdatePost("U002", "Campus library extended hours",
                "Campus", "Open until 11pm during exam season.", "S002", now, now, true, new String[0], 0);
        updates[count++] = new UpdatePost("U003", "Photography club photoshoot meetup",
                "Clubs", "Bring your own camera; meeting at the lake.", "S003", now, now, false, new String[0], 0);
    }

    public void save() {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(dataFile()))) {
            for (int i = 0; i < count; i++) {
                bw.write(updates[i].toLine());
                bw.newLine();
            }
        } catch (IOException e) {
            System.out.println("Could not write " + dataFile().getName() + ": " + e.getMessage());
        }
    }

    private boolean copyFile(File src, File dest) {
        try (java.io.FileInputStream in = new java.io.FileInputStream(src);
             java.io.FileOutputStream out = new java.io.FileOutputStream(dest)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return true;
        } catch (IOException e) {
            System.out.println("Copy failed: " + e.getMessage());
            return false;
        }
    }
}
