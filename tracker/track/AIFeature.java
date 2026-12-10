package tracker.track;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * The AI feature. Three jobs:
 * 1. Sorts tasks by urgency / difficulty / expected duration and renumbers
 *    them so task #1 is the most urgent.
 * 2. Serves the per-task upload space (files, pictures, videos, documents)
 *    saved under uploads/<taskId>/.
 * 3. Answers about a task via the AI: assist, summarize, or a custom user
 *    request, then lists the requirements.
 */
public class AIFeature {

    private static final String API_URL = "https://api.ilmu.ai/anthropic/v1/messages";
    private static final String API_KEY = "sk-c677e4b21912c07ceff5be913562d73e0a2fe926c8308386";
    private static final String MODEL = "ilmu-glm-5.3-flash";

    private final Tracker tracker;
    private final File uploadRoot;

    public AIFeature(Tracker tracker, File uploadRoot) {
        this.tracker = tracker;
        this.uploadRoot = uploadRoot;
    }

    // ------------------------------------------------------------------
    // 1. AI priority sorting
    // ------------------------------------------------------------------

    /**
     * Asks the AI to rank all unfinished tasks by which to do first
     * (most urgent, most difficult / longest to complete first) and
     * renumbers the tasks so priority order = task number order.
     * Returns a human-readable explanation, or an error message.
     */
    public String sortByPriority(long now) {
        TrackedItem[] tasks = tracker.getItems();
        // Only unfinished tasks participate; finished ones keep their slots at the end
        int pendingCount = 0;
        for (TrackedItem t : tasks) {
            if (!t.isCrossedOut()) {
                pendingCount++;
            }
        }
        if (pendingCount < 2) {
            return "Need at least 2 unfinished tasks to sort by priority.";
        }

        StringBuilder listing = new StringBuilder();
        for (TrackedItem t : tasks) {
            if (t.isCrossedOut()) {
                continue;
            }
            listing.append("id=").append(t.getId())
                    .append(" | type=").append(t.getTypeName())
                    .append(" | title=").append(t.getTitle())
                    .append(" | due=").append(t.getDue())
                    .append(t.isOverdue(now) ? " | ALREADY_OVERDUE_by_" + t.overdueDuration(now) : "")
                    .append(t.getNotes().isEmpty() ? "" : " | notes=" + t.getNotes())
                    .append("\n");
        }

        String prompt = "You are a study-planning assistant. Here are a student's unfinished tasks "
                + "(current time " + Date.fromMillis(now) + "):\n" + listing + "\n"
                + "Rank them by which to do FIRST: consider urgency (nearest due date / overdue), "
                + "difficulty, and how long the work will take to complete. Reply with ONLY the ids "
                + "in priority order, separated by commas, nothing else. Example: 3,1,4,2";

        String answer = askAI(prompt);
        if (answer.startsWith("AI error:")) {
            return answer;
        }

        // Parse the ids the AI returned
        int[] order = new int[pendingCount];
        int count = 0;
        for (String part : answer.replaceAll("[^0-9,]", "").split(",")) {
            part = part.trim();
            if (!part.isEmpty()) {
                int id = Integer.parseInt(part);
                if (tracker.findById(id) != null && !tracker.findById(id).isCrossedOut()) {
                    order[count++] = id;
                }
            }
        }
        if (count < pendingCount) {
            // AI missed some tasks; append any not yet included, in current order
            for (TrackedItem t : tasks) {
                if (t.isCrossedOut()) {
                    continue;
                }
                boolean included = false;
                for (int i = 0; i < count; i++) {
                    if (order[i] == t.getId()) {
                        included = true;
                        break;
                    }
                }
                if (!included && count < order.length) {
                    order[count++] = t.getId();
                }
            }
        }

        String explanation = tracker.renumberByPriority(order, count, now);
        return explanation;
    }

    // ------------------------------------------------------------------
    // 2. Upload space per task
    // ------------------------------------------------------------------

    /** Saves an uploaded file under uploads/<taskId>/<filename>. */
    public File saveUpload(int taskId, String filename, InputStream content)
            throws IOException, TrackerException {
        if (tracker.findById(taskId) == null) {
            throw new TaskNotFoundException(taskId);
        }
        if (filename == null || filename.trim().isEmpty()) {
            throw new InvalidUploadException("The file has no name, so it was not saved.");
        }
        if (filename.length() > 200) {
            throw new InvalidUploadException("The file name is too long (max 200 characters).");
        }
        File dir = new File(uploadRoot, String.valueOf(taskId));
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Could not create upload folder");
        }
        // keep the name safe for the filesystem
        String safe = filename.replaceAll("[^A-Za-z0-9._ \\-()\\[\\]]", "_");
        File out = new File(dir, safe);
        long written = 0;
        try (FileOutputStream fos = new FileOutputStream(out)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = content.read(buf)) > 0) {
                fos.write(buf, 0, n);
                written += n;
            }
        }
        if (written == 0) {
            out.delete();
            throw new InvalidUploadException("The file is empty, so it was not saved.");
        }
        return out;
    }

    public String[] listUploads(int taskId) {
        File dir = new File(uploadRoot, String.valueOf(taskId));
        File[] files = dir.listFiles();
        if (files == null || files.length == 0) {
            return new String[0];
        }
        String[] names = new String[files.length];
        for (int i = 0; i < files.length; i++) {
            names[i] = files[i].getName() + " (" + (files[i].length() / 1024 + 1) + " KB)";
        }
        return names;
    }

    public File getUploadFile(int taskId, String filename) {
        String safe = filename.replaceAll("[^A-Za-z0-9._ \\-()\\[\\]]", "_");
        File f = new File(uploadRoot, taskId + File.separator + safe);
        return f.exists() ? f : null;
    }

    // ------------------------------------------------------------------
    // 3. AI analysis of a task (assist / summarize / custom request)
    // ------------------------------------------------------------------

    /** mode: "assist", "summarize", or anything else = treated as the user's own request. */
    public String analyzeTask(int taskId, String mode, String userRequest) {
        TrackedItem item;
        try {
            item = tracker.requireById(taskId);
        } catch (TrackerException e) {
            return "<span class=\"err\">" + e.getMessage() + "</span>";
        }

        StringBuilder context = new StringBuilder();
        context.append("Task: ").append(item.getTypeName())
                .append(" \"").append(item.getTitle()).append("\"\n")
                .append("Due: ").append(item.getDue()).append("\n")
                .append("Notes: ").append(item.getNotes().isEmpty() ? "(none)" : item.getNotes()).append("\n");

        // Give the AI the text of small text-like attachments
        for (File f : new File(uploadRoot, String.valueOf(taskId)).listFiles()) {
            String name = f.getName().toLowerCase();
            if (f.length() > 0 && f.length() < 64 * 1024
                    && (name.endsWith(".txt") || name.endsWith(".md") || name.endsWith(".csv"))) {
                try {
                    context.append("Attachment \"").append(f.getName()).append("\":\n")
                            .append(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8))
                            .append("\n");
                } catch (IOException ignored) {
                }
            } else if (f.length() > 0) {
                context.append("Attachment: ").append(f.getName())
                        .append(" (").append(f.length() / 1024).append(" KB)\n");
            }
        }

        String instruction;
        if ("assist".equals(mode)) {
            instruction = "Assist the student with this task: break it into concrete steps, "
                    + "give practical tips, and estimate how long it will take.";
        } else if ("summarize".equals(mode)) {
            instruction = "Summarize this task in a few sentences: what it is, what is needed, "
                    + "and what the deadline pressure looks like.";
        } else {
            instruction = "The student asks: \"" + userRequest + "\". Answer it for this task.";
        }

        String answer = askAI(instruction + "\n\n" + context + "\n"
                + "End your answer with a section titled 'Requirements' listing what the student "
                + "needs to have or do (bullet list). Use plain text with - for bullets, no markdown headers.");
        return answer;
    }

    // ------------------------------------------------------------------
    // AI client (plain HttpURLConnection, Anthropic messages API)
    // ------------------------------------------------------------------

    private String askAI(String prompt) {
        try {
            String json = "{\"model\":\"" + MODEL + "\",\"max_tokens\":1200,\"messages\":["
                    + "{\"role\":\"user\",\"content\":\"" + escapeJson(prompt) + "\"}]}";

            HttpURLConnection conn = (HttpURLConnection) new URL(API_URL).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(60000);
            conn.setRequestProperty("x-api-key", API_KEY);
            conn.setRequestProperty("anthropic-version", "2023-06-01");
            conn.setRequestProperty("content-type", "application/json");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(json.getBytes(StandardCharsets.UTF_8));
            }

            InputStream in = conn.getResponseCode() < 400
                    ? conn.getInputStream() : conn.getErrorStream();
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] raw = new byte[4096];
            int n;
            while ((n = in.read(raw)) > 0) {
                buf.write(raw, 0, n);
            }
            String body = new String(buf.toByteArray(), StandardCharsets.UTF_8);

            // Pull the text out of {"content":[{"type":"text","text":"..."}]}
            String marker = "\"text\":\"";
            int start = body.indexOf(marker);
            if (start < 0) {
                return "AI error: unexpected response: " + body;
            }
            start += marker.length();
            StringBuilder text = new StringBuilder();
            for (int i = start; i < body.length(); i++) {
                char c = body.charAt(i);
                if (c == '"' && body.charAt(i - 1) != '\\') {
                    break;
                }
                text.append(c);
            }
            return unescapeJson(text.toString());
        } catch (Exception e) {
            return "AI error: " + e.getMessage();
        }
    }

    private static String escapeJson(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    private static String unescapeJson(String s) {
        return s.replace("\\n", "\n").replace("\\\"", "\"")
                .replace("\\/", "/").replace("\\\\", "\\");
    }
}
