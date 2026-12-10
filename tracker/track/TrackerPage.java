package tracker.track;

import com.sun.net.httpserver.HttpExchange;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import ui.Ui;

/**
 * The /trackers page. Everything the console menu did is now a form:
 * add work, cross out / uncross, check reminders, edit reminders.
 * Items are kept in memory for the running server session.
 */
public class TrackerPage {

    private static final Tracker tracker = new Tracker();
    private static final AIFeature ai = new AIFeature(tracker,
            new File("uploads").getAbsoluteFile());

    // Loads this request's student data into the shared tracker.
    private static void setUserFrom(HttpExchange exchange) {
        tracker.setUser(access.Access.getLoggedInId(exchange));
    }

    public static void handle(HttpExchange exchange) throws IOException {
        // Switch the tracker to this logged-in student's data (loads their file).
        setUserFrom(exchange);

        String contentType = exchange.getRequestHeaders().getFirst("Content-Type") == null
                ? "" : exchange.getRequestHeaders().getFirst("Content-Type");

        String message = "";
        if (contentType.startsWith("multipart/form-data")) {
            message = handleMultipart(exchange, contentType);
        } else {
            String[][] params = parseBody(exchange);
            String action = getParam(params, "action");
            if ("file".equals(action)) {
                serveFile(exchange, params);
                return;
            }
            message = applyAction(params);
        }
        if (message == null) {
            message = "";
        }

        String body = page(message);
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    /** Parses multipart/form-data (file uploads + fields) and performs the action. */
    private static String handleMultipart(HttpExchange exchange, String contentType) throws IOException {
        String boundaryMarker = "boundary=";
        int bIdx = contentType.indexOf(boundaryMarker);
        if (bIdx < 0) {
            return "<span class=\"err\">Bad upload request.</span>";
        }
        String boundary = "--" + contentType.substring(bIdx + boundaryMarker.length()).trim();
        byte[] raw = exchange.getRequestBody().readAllBytes();
        String[] parts = new String(raw, StandardCharsets.ISO_8859_1).split(java.util.regex.Pattern.quote(boundary));

        String action = null, idStr = null, mode = null, request = null, filename = null;
        byte[] fileData = null;

        for (String part : parts) {
            if (part.isEmpty() || part.equals("--\r\n")) {
                continue;
            }
            int headerEnd = part.indexOf("\r\n\r\n");
            if (headerEnd < 0) {
                continue;
            }
            String headers = part.substring(0, headerEnd);
            String bodyPart = part.substring(headerEnd + 4);
            if (bodyPart.endsWith("\r\n")) {
                bodyPart = bodyPart.substring(0, bodyPart.length() - 2);
            }

            String name = extractFormName(headers);
            if (name == null) {
                continue;
            }
            String fileHeader = "filename=\"";
            int fIdx = headers.indexOf(fileHeader);
            if (fIdx >= 0) {
                int fEnd = headers.indexOf("\"", fIdx + fileHeader.length());
                filename = headers.substring(fIdx + fileHeader.length(),
                        fEnd > fIdx ? fEnd : headers.length());
                // decode any URL-safe fallback chars used by the browser
                filename = URLDecoder.decode(filename.replace("+", "%2B"), StandardCharsets.UTF_8);
                fileData = bodyPart.getBytes(StandardCharsets.ISO_8859_1);
            } else if ("action".equals(name)) {
                action = bodyPart;
            } else if ("id".equals(name)) {
                idStr = bodyPart;
            } else if ("mode".equals(name)) {
                mode = bodyPart;
            } else if ("request".equals(name)) {
                request = bodyPart;
            }
        }

        if ("upload".equals(action)) {
            int id = parseInt(idStr);
            if (fileData == null || filename == null || filename.isEmpty()) {
                return "<span class=\"err\">Choose a file to upload.</span>";
            }
            try {
                ai.saveUpload(id, filename, new java.io.ByteArrayInputStream(fileData));
                return "<span class=\"ok\">Uploaded \"" + escape(filename) + "\" to task #" + id + ".</span>";
            } catch (TrackerException | IOException e) {
                return "<span class=\"err\">" + escape(e.getMessage()) + "</span>";
            }
        }
        if ("aiAsk".equals(action)) {
            return doAIAsk(new String[][]{
                    {"id", idStr == null ? "" : idStr},
                    {"mode", mode == null ? "" : mode},
                    {"request", request == null ? "" : request}});
        }
        return "<span class=\"err\">Unknown upload action.</span>";
    }

    private static String extractFormName(String headers) {
        String key = "name=\"";
        int idx = headers.indexOf(key);
        if (idx < 0) {
            return null;
        }
        int end = headers.indexOf("\"", idx + key.length());
        return end > idx ? headers.substring(idx + key.length(), end) : null;
    }

    /** Sends a stored upload back to the browser. */
    private static void serveFile(HttpExchange exchange, String[][] params) throws IOException {
        int id = parseInt(getParam(params, "id"));
        String name = getParam(params, "name");
        File file = name == null ? null : ai.getUploadFile(id, name);
        if (file == null) {
            exchange.sendResponseHeaders(404, -1);
            return;
        }
        String lower = name.toLowerCase();
        String mime = lower.endsWith(".png") ? "image/png"
                : lower.endsWith(".jpg") || lower.endsWith(".jpeg") ? "image/jpeg"
                : lower.endsWith(".gif") ? "image/gif"
                : lower.endsWith(".mp4") ? "video/mp4"
                : lower.endsWith(".pdf") ? "application/pdf"
                : "application/octet-stream";
        exchange.getResponseHeaders().set("Content-Type", mime);
        exchange.sendResponseHeaders(200, file.length());
        try (InputStream in = new FileInputStream(file); OutputStream os = exchange.getResponseBody()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
            }
        }
    }

    /** Reads POST form data; falls back to the query string for GET. */
    private static String[][] parseBody(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String raw;
        if ("POST".equalsIgnoreCase(method)) {
            byte[] bytes = exchange.getRequestBody().readAllBytes();
            raw = new String(bytes, StandardCharsets.UTF_8);
        } else {
            raw = exchange.getRequestURI().getQuery();
        }
        if (raw == null || raw.isEmpty()) {
            return new String[0][];
        }
        String[][] pairs = new String[countChars(raw, '&') + 1][];
        int n = 0;
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            String key = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String value = kv.length == 2 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            pairs[n++] = new String[]{key, value};
        }
        String[][] result = new String[n][];
        System.arraycopy(pairs, 0, result, 0, n);
        return result;
    }

    private static int countChars(String text, char target) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == target) {
                count++;
            }
        }
        return count;
    }

    /** Looks up a form value in the key/value pair array. */
    private static String getParam(String[][] pairs, String key) {
        for (String[] kv : pairs) {
            if (kv[0].equals(key)) {
                return kv[1];
            }
        }
        return null;
    }

    /** Performs the requested action and returns the message to show, or null. */
    private static String applyAction(String[][] params) {
        String action = getParam(params, "action");
        if (action == null) {
            return null;
        }
        switch (action) {
            case "add": return doAdd(params);
            case "cross": return doCross(params, true);
            case "uncross": return doCross(params, false);
            case "delete": return doDelete(params);
            case "editTask": return doEditTask(params);
            case "aiSort": return ai.sortByPriority(System.currentTimeMillis());
            case "aiAsk": return doAIAsk(params);
            case "reminders": return doShowReminders();
            case "edit": return doEditReminders(params);
            default: return "Unknown action.";
        }
    }

    private static String doAdd(String[][] params) {
        String type = getParam(params, "type");
        String title = getParam(params, "title");
        title = title == null ? "" : title.trim();
        Date due = Date.parse(getParam(params, "due"));

        if (type == null) {
            return "<span class=\"err\">Pick a type (assignment / tutorial / exam).</span>";
        }
        if (title.isEmpty()) {
            return "<span class=\"err\">Title cannot be empty. Nothing was added.</span>";
        }
        if (due == null) {
            return "<span class=\"err\">Bad due date format. Use YYYY-MM-DD HH:MM, e.g. 2026-12-03 14:30.</span>";
        }

        int[] picked = new int[ReminderOption.ONE_WEEK_BEFORE]; // max ON_TIME..ONE_WEEK_BEFORE
        int count = 0;
        for (int opt = ReminderOption.ON_TIME; opt <= ReminderOption.ONE_WEEK_BEFORE; opt++) {
            if (getParam(params, "rem" + opt) != null) {
                picked[count++] = opt;
            }
        }
        int[] chosen = new int[count];
        System.arraycopy(picked, 0, chosen, 0, count);

        TrackedItem item;
        switch (type) {
            case "assignment": item = tracker.add(new Assignment(title, due, chosen)); break;
            case "tutorial": item = tracker.add(new Tutorial(title, due, chosen)); break;
            case "exam": item = tracker.add(new Exam(title, due, chosen)); break;
            case "other": item = tracker.add(new Other(title, due, chosen)); break;
            default: return "<span class=\"err\">Unknown type. Nothing was added.</span>";
        }
        return "<span class=\"ok\">Added:</span> " + escape(item.toString());
    }

    private static String doCross(String[][] params, boolean markDone) {
        int id = parseInt(getParam(params, "id"));
        if (id < 0) {
            return "<span class=\"err\">Enter the id of the work.</span>";
        }
        try {
            if (markDone) {
                tracker.crossOut(id);
            } else {
                tracker.unCross(id);
            }
            return "<span class=\"ok\">" + (markDone
                    ? "Crossed out! Well done, one less thing to worry about."
                    : "Re-opened. Back on your plate!") + "</span>";
        } catch (TrackerException e) {
            return "<span class=\"err\">" + escape(e.getMessage()) + "</span>";
        }
    }

    private static String doDelete(String[][] params) {
        int id = parseInt(getParam(params, "id"));
        if (id < 0) {
            return "<span class=\"err\">Enter the id of the work.</span>";
        }
        try {
            tracker.delete(id);
            return "<span class=\"ok\">Deleted task #" + id + ".</span>";
        } catch (TrackerException e) {
            return "<span class=\"err\">" + escape(e.getMessage()) + "</span>";
        }
    }

    private static String doEditTask(String[][] params) {
        int id = parseInt(getParam(params, "id"));
        TrackedItem item;
        try {
            item = tracker.requireById(id);
        } catch (TrackerException e) {
            return "<span class=\"err\">" + escape(e.getMessage()) + "</span>";
        }

        // Title
        String title = getParam(params, "title");
        if (title != null && !title.trim().isEmpty()) {
            try {
                item.setTitle(title);
            } catch (InvalidTitleException e) {
                return "<span class=\"err\">" + escape(e.getMessage()) + "</span>";
            }
        }

        // Due date (browser picker sends YYYY-MM-DDTHH:MM)
        String dueRaw = getParam(params, "due");
        if (dueRaw != null && !dueRaw.trim().isEmpty()) {
            Date due = Date.parse(dueRaw);
            if (due == null) {
                return "<span class=\"err\">Bad due date format. Nothing was changed.</span>";
            }
            try {
                item.setDue(due);
            } catch (InvalidDueDateException e) {
                return "<span class=\"err\">" + escape(e.getMessage()) + "</span>";
            }
        }

        // Type (only rebuilt when actually different)
        String type = getParam(params, "type");
        if (type != null && !type.isEmpty()) {
            String current = item.getClass().getSimpleName().toLowerCase();
            try {
                if (!current.equals(type) && !tracker.changeType(id, type)) {
                    return "<span class=\"err\">Unknown type. Nothing was changed.</span>";
                }
            } catch (TaskNotFoundException e) {
                return "<span class=\"err\">" + escape(e.getMessage()) + "</span>";
            }
        }

        // Notes
        String notes = getParam(params, "notes");
        if (notes != null) {
            item.setNotes(notes.trim());
        }

        tracker.saveNow();
        return "<span class=\"ok\">Task #" + id + " updated.</span>";
    }

    private static String doAIAsk(String[][] params) {
        int id = parseInt(getParam(params, "id"));
        String mode = getParam(params, "mode");
        String request = getParam(params, "request");
        return ai.analyzeTask(id, mode, request == null ? "" : request);
    }

    private static String doShowReminders() {
        long now = System.currentTimeMillis();
        String[] messages = tracker.collectDueReminders(now);
        if (messages.length == 0) {
            return "No reminders due right now.";
        }
        StringBuilder sb = new StringBuilder("<span class=\"ok\">POP-UP REMINDERS</span><br>");
        for (String m : messages) {
            sb.append(escape(m)).append("<br>");
        }
        return sb.toString();
    }

    private static String doEditReminders(String[][] params) {
        int id = parseInt(getParam(params, "id"));
        TrackedItem item;
        try {
            item = tracker.requireById(id);
        } catch (TrackerException e) {
            return "<span class=\"err\">" + escape(e.getMessage()) + "</span>";
        }
        String mode = getParam(params, "mode");
        int opt = parseInt(getParam(params, "reminder"));
        try {
            if ("add".equals(mode)) {
                item.addReminder(opt);
            } else if ("remove".equals(mode)) {
                item.removeReminder(opt);
            } else {
                return "<span class=\"err\">Choose add or remove.</span>";
            }
        } catch (InvalidReminderException e) {
            return "<span class=\"err\">" + escape(e.getMessage()) + "</span>";
        }
        tracker.saveNow();
        return "<span class=\"ok\">Reminders now:</span> " + escape(item.remindersAsString());
    }

    private static int parseInt(String raw) {
        if (raw == null) {
            return -1;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** One list entry: item text + cross out/uncross button + editable reminder chips. */
    private static String itemRow(TrackedItem item) {
        // Variety pastel card background - cycles by id so each task gets
        // its own color but the same task always keeps the same color.
        String[] pastels = {"pastelPink", "pastelPeach", "pastelBlue",
                "pastelYellow", "pastelLavender", "pastelMint"};
        String pastel = pastels[(item.getId() - 1) % pastels.length];

        String status = item.isCrossedOut()
                ? "<span class=\"done\">✓ done</span>"
                : "<span class=\"pending\">● to do</span>";

        // Unfinished work past its due date shows how long it has been dragged.
        String overdue = "";
        if (item.isOverdue(System.currentTimeMillis())) {
            overdue = "<span class=\"overdue\">overdue " + item.overdueDuration(System.currentTimeMillis()) + "</span>";
        }

        // Exam countdown: live days/hours/minutes until the exam starts.
        String countdown = "";
        if ("exam".equalsIgnoreCase(item.getTypeName()) && !item.isCrossedOut()) {
            long left = item.getDue().toMillis() - System.currentTimeMillis();
            if (left > 0) {
                long d = left / (24L * 60 * 60 * 1000);
                long h = (left / (60L * 60 * 1000)) % 24;
                long m = (left / (60L * 1000)) % 60;
                countdown = "<div class=\"countdown\">⏳ <b>" + d + "d " + h + "h " + m + "m</b> until exam</div>";
            } else {
                countdown = "<div class=\"countdown now\">🎓 Exam time!</div>";
            }
        }

        String toggleLabel = item.isCrossedOut() ? "Uncross" : "Done!";
        String toggleAction = item.isCrossedOut() ? "uncross" : "cross";
        String toggle = "<form class=\"inlineform\" method=\"post\" action=\"/trackers\">"
                + "<input type=\"hidden\" name=\"action\" value=\"" + toggleAction + "\">"
                + "<input type=\"hidden\" name=\"id\" value=\"" + item.getId() + "\">"
                + "<button class=\"btn-mini\" type=\"submit\">" + toggleLabel + "</button></form>";

        String deleteButton = "";
        if (item.isCrossedOut()) {
            deleteButton = "<form class=\"inlineform\" method=\"post\" action=\"/trackers\" "
                    + "onsubmit=\"return confirm('Delete task #" + item.getId() + " permanently?')\">"
                    + "<input type=\"hidden\" name=\"action\" value=\"delete\">"
                    + "<input type=\"hidden\" name=\"id\" value=\"" + item.getId() + "\">"
                    + "<button class=\"btn-mini btnDelete\" type=\"submit\">Delete</button></form>";
        }

        StringBuilder reminders = new StringBuilder();
        int[] opts = item.getReminders();
        if (opts.length == 0) {
            reminders.append("<span class=\"noRem\">No reminder</span>");
        }
        for (int opt : opts) {
            reminders.append("<span class=\"chip\">").append(ReminderOption.label(opt))
                    .append("<form class=\"chipform\" method=\"post\" action=\"/trackers\">")
                    .append("<input type=\"hidden\" name=\"action\" value=\"edit\">")
                    .append("<input type=\"hidden\" name=\"id\" value=\"").append(item.getId()).append("\">")
                    .append("<input type=\"hidden\" name=\"mode\" value=\"remove\">")
                    .append("<input type=\"hidden\" name=\"reminder\" value=\"").append(opt).append("\">")
                    .append("<button class=\"chipX\" type=\"submit\" title=\"Remove this reminder\">×</button>")
                    .append("</form></span>");
        }
        // Inline add-reminder dropdown
        StringBuilder options = new StringBuilder();
        for (int opt = ReminderOption.ON_TIME; opt <= ReminderOption.ONE_WEEK_BEFORE; opt++) {
            boolean already = false;
            for (int existing : opts) {
                if (existing == opt) {
                    already = true;
                    break;
                }
            }
            if (!already) {
                options.append("<option value=\"").append(opt).append("\">")
                        .append(ReminderOption.label(opt)).append("</option>");
            }
        }
        String addForm = "<form class=\"inlineform\" method=\"post\" action=\"/trackers\">"
                + "<input type=\"hidden\" name=\"action\" value=\"edit\">"
                + "<input type=\"hidden\" name=\"id\" value=\"" + item.getId() + "\">"
                + "<input type=\"hidden\" name=\"mode\" value=\"add\">"
                + "<select name=\"reminder\" class=\"remSelect\"><option value=\"\">+ reminder…</option>" + options + "</select>"
                + "<button class=\"btn-mini\" type=\"submit\">Add</button></form>";

        // Editable details: title, due date, type and notes
        String typeName = item.getClass().getSimpleName().toLowerCase();
        String editForm = "<details class=\"editbox\"><summary class=\"editToggle\">✎ Edit task</summary>"
                + "<form method=\"post\" action=\"/trackers\">"
                + "<input type=\"hidden\" name=\"action\" value=\"editTask\">"
                + "<input type=\"hidden\" name=\"id\" value=\"" + item.getId() + "\">"
                + "<label class=\"field\">Title</label>"
                + "<input type=\"text\" name=\"title\" value=\"" + escape(item.getTitle()) + "\">"
                + "<label class=\"field\">Due date &amp; time</label>"
                + "<input type=\"datetime-local\" name=\"due\" value=\"" + item.getDue() + "\">"
                + "<label class=\"field\">Type</label>"
                + "<select name=\"type\">"
                + selectOption("assignment", typeName) + selectOption("tutorial", typeName)
                + selectOption("exam", typeName) + selectOption("other", typeName)
                + "</select>"
                + "<label class=\"field\">Notes</label>"
                + "<textarea name=\"notes\" rows=\"3\" placeholder=\"Write any notes here…\">"
                + escape(item.getNotes()) + "</textarea>"
                + "<button class=\"btn-mini\" type=\"submit\">Save changes</button>"
                + "</form></details>";

        String notesHtml = "";
        if (!item.getNotes().isEmpty()) {
            notesHtml = "<div class=\"notes\">📝 " + escape(item.getNotes()).replace("\n", "<br>") + "</div>";
        }

        // Upload space: files, pictures, videos, documents
        String[] uploads = ai.listUploads(item.getId());
        StringBuilder uploadHtml = new StringBuilder("<details class=\"editbox\"><summary class=\"editToggle\">📎 Files ("
                + uploads.length + ")</summary><div class=\"uploadBox\">");
        for (String u : uploads) {
            int space = u.lastIndexOf(" (");
            String realName = space > 0 ? u.substring(0, space) : u;
            String icon = realName.toLowerCase().matches(".*\\.(png|jpg|jpeg|gif)") ? "🖼 "
                    : realName.toLowerCase().endsWith(".mp4") ? "🎬 " : "📄 ";
            uploadHtml.append("<div class=\"uprow\"><a class=\"uplink\" href=\"/trackers?action=file&id=")
                    .append(item.getId()).append("&name=")
                    .append(java.net.URLEncoder.encode(realName, StandardCharsets.UTF_8))
                    .append("\">").append(icon).append(escape(u)).append("</a></div>");
        }
        uploadHtml.append("<form method=\"post\" action=\"/trackers\" enctype=\"multipart/form-data\" class=\"upForm\">")
                .append("<input type=\"hidden\" name=\"action\" value=\"upload\">")
                .append("<input type=\"hidden\" name=\"id\" value=\"").append(item.getId()).append("\">")
                .append("<input type=\"file\" name=\"file\" class=\"fileInput\" required>")
                .append("<button class=\"btn-mini\" type=\"submit\">Upload</button>")
                .append("</form></div></details>");

        // AI panel: assist / summarize / custom request
        String aiHtml = "<details class=\"editbox\"><summary class=\"editToggle\">✨ AI assistant</summary>"
                + "<div class=\"aiBox\">"
                + "<form method=\"post\" action=\"/trackers\" enctype=\"multipart/form-data\" class=\"aiForm\">"
                + "<input type=\"hidden\" name=\"action\" value=\"aiAsk\">"
                + "<input type=\"hidden\" name=\"id\" value=\"" + item.getId() + "\">"
                + "<button class=\"btn-mini\" type=\"submit\" name=\"mode\" value=\"assist\">Assist me</button>"
                + "<button class=\"btn-mini\" type=\"submit\" name=\"mode\" value=\"summarize\">Summarize</button>"
                + "<input type=\"text\" name=\"request\" class=\"aiRequest\" placeholder=\"Or type your own request…\">"
                + "<button class=\"btn-mini\" type=\"submit\">Ask AI</button>"
                + "</form></div></details>";

        String icon = "exam".equalsIgnoreCase(item.getTypeName()) ? "🎓"
                : "assignment".equalsIgnoreCase(item.getTypeName()) ? "📄"
                : "tutorial".equalsIgnoreCase(item.getTypeName()) ? "📘" : "📌";

        return "<details class=\"item " + pastel + (item.isCrossedOut() ? " crossed" : "") + "\">"
                + "<summary>"
                + "<span class=\"taskHead\">"
                + "<span class=\"taskIcon\">" + icon + "</span>"
                + "<span class=\"taskTitle\">" + escape(item.getTitle()) + "</span>"
                + "</span>"
                + "<span class=\"taskMeta\">"
                + "<span class=\"taskType\">" + item.getTypeName() + " · #" + item.getId() + "</span>"
                + "<span class=\"due\">due " + item.getDue() + "</span> " + status
                + (overdue.isEmpty() ? "" : " " + overdue)
                + "</span>"
                + "</summary>"
                + countdown
                + "<div class=\"itemBody\">"
                + "<div class=\"itemActions\">" + toggle + deleteButton + "</div>"
                + "<div class=\"itemRems\">" + reminders + addForm + "</div>"
                + notesHtml
                + uploadHtml
                + aiHtml
                + editForm
                + "</div>"
                + "</details>";
    }

    /** Builds one <option>, marking the currently selected value. */
    private static String selectOption(String value, String selected) {
        String sel = value.equals(selected) ? " selected" : "";
        String label = value.substring(0, 1).toUpperCase() + value.substring(1);
        return "<option value=\"" + value + "\"" + sel + ">" + label + "</option>";
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String reminderCheckbox(int option) {
        return "<label class=\"remcheck\"><input type=\"checkbox\" name=\"rem" + option
                + "\" value=\"1\" style=\"width:auto\"> " + ReminderOption.label(option) + "</label>";
    }

    private static String page(String message) {
        StringBuilder listHtml = new StringBuilder();
        if (tracker.getCount() == 0) {
            listHtml.append("<p class=\"lede\">No tracked work yet. Add some below!</p>");
        } else {
            listHtml.append("<div class=\"taskgrid\">");
            TrackedItem[] ordered = tracker.getItems();
            for (TrackedItem item : ordered) {
                listHtml.append(itemRow(item));
            }
            listHtml.append("</div>");
        }

        // AI answers (sorting results, assistant replies) render as a
        // collapsible panel; ordinary short messages stay as plain text.
        String aiPanel;
        if (message.contains("\n") || message.contains("priority order")
                || message.contains("Requirements") || message.contains("AI error")) {
            aiPanel = "<details class=\"aiResult\" open>"
                    + "<summary class=\"aiToggle\">✨ AI result"
                    + "<span class=\"aiHint\"> (click to minimize)</span></summary>"
                    + "<div class=\"msg aiAnswer\">" + message + "</div>"
                    + "</details>";
        } else {
            aiPanel = "<div class=\"msg\">" + message + "</div>";
        }

        StringBuilder reminderChecks = new StringBuilder();
        for (int opt = ReminderOption.ON_TIME; opt <= ReminderOption.ONE_WEEK_BEFORE; opt++) {
            reminderChecks.append(reminderCheckbox(opt));
        }

        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="utf-8">
                    <title>StudyBuddy - Trackers</title>
                    <style>%s
                    .tracker-grid { display: flex; flex-wrap: wrap; gap: 26px; margin-top: 24px; position: relative; z-index: 5; }
                    .card { padding: 22px; width: 340px; background: #fff !important; border: none;
                            border-radius: 14px; box-shadow: 0 6px 18px rgba(20,10,50,0.35); }
                    .card h2 { margin: 0 0 14px; font-size: 20px; color: #f7b267;
                               font-family: Georgia, serif; }
                    .card label.field { display: block; margin: 10px 0 4px; font-size: 13px; color: #c2571f; font-weight: 700; }
                    .card input[type=text], .card select {
                        font-size: 15px; padding: 10px; width: 100%%; letter-spacing: normal;
                        background: #fff; border: 1px solid rgba(84,74,120,0.25); border-radius: 8px; color: #2b2350;
                    }
                    .card .btn-white { background: #f7b267 !important; color: #2b2350 !important;
                                       border-radius: 8px; margin-top: 14px; font-weight: 700; }
                    .card .hint { color: #a05a2c !important; }
                    .remcheck { display: inline-flex; align-items: center; gap: 6px; font-size: 13px; color: #e8632c; margin: 6px 10px 0 0; font-weight: 700; }
                    /* ---- Task cards: pastel sticky-note style, masonry grid ---- */
                    .taskgrid { display: grid; grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
                                gap: 18px; margin-top: 20px; position: relative; z-index: 5; align-items: start; }
                    .item { padding: 0; border: none; border-radius: 14px; overflow: hidden;
                            box-shadow: 0 6px 18px rgba(43,35,80,0.18); }
                    .pastelPink    { background: #ffe3ec; }
                    .pastelPeach   { background: #ffe8d6; }
                    .pastelBlue    { background: #dceaff; }
                    .pastelYellow  { background: #fff6c9; }
                    .pastelLavender{ background: #eee0ff; }
                    .pastelMint    { background: #ddf5e3; }
                    .item.crossed { opacity: 0.55; }
                    .item summary { cursor: pointer; padding: 14px 16px 8px; color: #2b2350; font-size: 15px;
                                    list-style: none; user-select: none; }
                    .item summary::-webkit-details-marker { display: none; }
                    .item summary:hover { filter: brightness(0.97); }
                    .taskHead { display: flex; align-items: center; gap: 10px; }
                    .taskIcon { font-size: 22px; }
                    .taskTitle { font-weight: 700; font-size: 15.5px; flex: 1;
                                 font-family: Georgia, "Times New Roman", serif; }
                    .taskMeta { display: block; font-size: 12px; color: #6b5f8c; margin-top: 5px; }
                    .taskType { background: rgba(255,255,255,0.75); border-radius: 10px;
                                padding: 2px 9px; margin-right: 6px; color: #544a78; font-weight: 600; }
                    .item .due { color: #6b5f8c; font-size: 12.5px; }
                    .done { color: #2e7d54; font-size: 12px; font-weight: bold; }
                    .pending { color: #c2571f; font-size: 12px; font-weight: bold; }
                    .overdue { color: #b3261e; font-size: 11.5px; font-weight: bold;
                               background: #ffd7d2; border-radius: 10px; padding: 2px 10px; }
                    .countdown { margin: 0 16px 8px; background: rgba(255,255,255,0.65);
                                 border: 1.5px dashed #e0a13a; border-radius: 10px; padding: 7px 12px;
                                 font-size: 13.5px; color: #2b2350; }
                    .countdown.now { background: #fff0b3; border-color: #c2571f; }
                    .countdown b { color: #2b2350; font-size: 14.5px; }
                    .itemBody { padding: 2px 16px 14px; }
                    .item.crossed summary { text-decoration: line-through; }
                    .itemActions { margin-top: 8px; }
                    .itemRems { margin-top: 8px; display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
                    .inlineform { display: inline-block; margin-right: 8px; }
                    .btn-mini { background: rgba(255,255,255,0.75); color: #2b2350; font-size: 12.5px;
                                padding: 5px 12px; border: 1px solid rgba(84,74,120,0.3);
                                border-radius: 8px; cursor: pointer; font-weight: 600; }
                    .btn-mini:hover { background: #fff; }
                    .btnDelete { background: #ffd7d2; border-color: rgba(179,38,30,0.4); color: #b3261e; }
                    .btnDelete:hover { background: #ffc4bd; }
                    .chip { display: inline-flex; align-items: center; gap: 4px; background: rgba(255,255,255,0.8);
                            border: 1px solid rgba(84,74,120,0.25); color: #544a78; font-size: 12px;
                            padding: 3px 6px 3px 10px; border-radius: 12px; }
                    .chipform { display: inline-block; margin: 0; }
                    .chipX { background: none; border: none; color: #544a78; font-size: 14px;
                             cursor: pointer; padding: 0 4px; line-height: 1; }
                    .chipX:hover { color: #b3261e; }
                    .remSelect { font-size: 12.5px; padding: 5px 8px; border-radius: 8px; border: 1px solid rgba(84,74,120,0.3);
                                 background: #fff; color: #2b2350; width: auto; }
                    .noRem { color: #6b5f8c; font-size: 12.5px; margin-right: 8px; }
                    .notes { margin-top: 8px; font-size: 13px; color: #2b2350;
                             background: rgba(255,255,255,0.65); border-left: 3px solid #e0a13a;
                             padding: 8px 12px; border-radius: 0 8px 8px 0; max-width: 480px; }
                    .editbox { margin-top: 12px; }
                    .editToggle { cursor: pointer; display: inline-block; font-size: 13px; color: #544a78;
                                  padding: 5px 0; list-style: none; user-select: none; font-weight: 600; }
                    .editToggle::-webkit-details-marker { display: none; }
                    .editToggle:hover { color: #2b2350; }
                    .editbox[open] .editToggle { color: #c2571f; }
                    .editbox form { margin-top: 8px; max-width: 420px; display: flex;
                                    flex-direction: column; gap: 4px; }
                    .editbox .field { font-size: 12.5px; color: #544a78; margin-top: 6px; font-weight: 600; }
                    .editbox input[type=text], .editbox input[type=datetime-local], .editbox select {
                        font-size: 14px; padding: 8px; width: 100%%; letter-spacing: normal;
                        background: #fff; border: 1px solid rgba(84,74,120,0.25); border-radius: 8px; color: #2b2350; }
                    .editbox textarea { font-size: 14px; padding: 8px; width: 100%%;
                        background: #fff; border: 1px solid rgba(84,74,120,0.25); border-radius: 8px;
                        color: #2b2350; font-family: "Segoe UI", Arial, sans-serif; resize: vertical; }
                    .editbox .btn-mini { align-self: flex-start; margin-top: 8px; padding: 7px 16px; }
                    .uploadBox, .aiBox { padding: 6px 0; }
                    .uprow { margin: 4px 0; }
                    .uplink { color: #f3ecff; font-size: 13px; text-decoration: none; }
                    .uplink:hover { color: #f7b267; }
                    .upForm, .aiForm { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; margin-top: 8px; }
                    .fileInput { font-size: 12.5px; color: #ede4ff; width: auto; padding: 6px; background: transparent; }
                    .fileInput::file-selector-button { background: rgba(255,255,255,0.16); color: #fff;
                        border: 1px solid rgba(255,255,255,0.35); padding: 5px 12px; border-radius: 3px;
                        cursor: pointer; margin-right: 8px; }
                    .aiRequest { flex: 1; min-width: 160px; font-size: 13px; padding: 8px; letter-spacing: normal;
                        background: rgba(255,255,255,0.92); border: none; border-radius: 3px; color: #2b2350; }
                    .aiAnswer { white-space: pre-wrap; font-size: 13.5px; line-height: 1.6; color: #f3ecff;
                        background: rgba(255,255,255,0.10); border: 1px solid rgba(247,178,103,0.4);
                        border-radius: 4px; padding: 12px 16px; margin-top: 10px; max-width: 700px; }
                    .aiResult { position: relative; z-index: 5; margin-top: 18px; max-width: 760px; }
                    .aiToggle { cursor: pointer; display: inline-block; font-size: 15px; font-weight: 600;
                                color: #f7b267; list-style: none; user-select: none; padding: 4px 0; }
                    .aiToggle::-webkit-details-marker { display: none; }
                    .aiToggle:hover { color: #ffd9a0; }
                    .aiHint { font-size: 11.5px; font-weight: normal; color: #d3bfff; }
                    .aiResult .msg { margin-top: 8px; }
                    .msg { position: relative; z-index: 5; min-height: 24px; font-size: 15px; margin-top: 18px; max-width: 760px; }
                    .msg:empty { display: none; margin: 0; min-height: 0; }
                    .hint { font-size: 12.5px; color: #a05a2c; margin-top: 6px; }
                    </style>
                </head>
                <body>
                    %s
                    %s
                    <div class="hero" style="padding-bottom: 40px; max-width: 900px;">
                        <div class="kicker">
                            <svg width="22" height="22" viewBox="0 0 26 26" fill="none">
                                <path d="M2 21 L13 3 L24 21 H17.5 L13 12.5 L8.5 21 Z" fill="#f7b267"/>
                            </svg>
                            Track every assignment, tutorial and exam
                        </div>
                        <h1 class="display" style="font-size: clamp(44px, 6vw, 72px);">Trackers</h1>
                        %s
                        %s
                        <form method="post" action="/trackers" style="margin: 14px 0;">
                            <input type="hidden" name="action" value="aiSort">
                            <button class="btn-cta" type="submit" style="margin-top: 0; padding: 12px 28px;">✨ AI sort by priority</button>
                        </form>
                        <div class="tracker-grid">
                            <form class="panel card" method="post" action="/trackers">
                                <h2>Add work</h2>
                                <input type="hidden" name="action" value="add">
                                <label class="field">Type</label>
                                <select name="type">
                                    <option value="assignment">Assignment</option>
                                    <option value="tutorial">Tutorial</option>
                                    <option value="exam">Exam</option>
                                    <option value="other">Other</option>
                                </select>
                                <label class="field">Title</label>
                                <input type="text" name="title" placeholder="e.g. CS2040 Lab 4" required>
                                <label class="field">Due date &amp; time</label>
                                <input type="datetime-local" name="due" required>
                                <p class="hint">Pick the date and time from the calendar that opens.</p>
                                <label class="field">Reminders</label>
                                %s
                                <button class="btn-white" type="submit" style="margin-top: 14px;">Add</button>
                            </form>

                            <form class="panel card" method="post" action="/trackers">
                                <h2>Check reminders now</h2>
                                <p class="hint">Shows any reminder that is due (it stays visible for a day).</p>
                                <input type="hidden" name="action" value="reminders">
                                <button class="btn-white" type="submit" style="margin-top: 14px;">Check now</button>
                            </form>
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(Ui.style(), Ui.nav("/trackers", "/home", "Back"),
                Ui.scenery(), aiPanel, listHtml, reminderChecks);
    }
}
