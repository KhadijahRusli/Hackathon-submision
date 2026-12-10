package hacathon11;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import ui.Ui;

/**
 * Web front end for the Update Board feature.
 * Reuses UpdateBoard / UpdatePost and their custom exceptions
 * (UpdateException, EmptyFieldException, UpdateNotFoundException,
 * AttachmentException) from the console version - no collections,
 * plain arrays only.
 */
public class UpdateWeb {

    private static final UpdateBoard board = new UpdateBoard();
    private static String sortModeParam = "latest";

    // GET /update            -> list + forms
    // GET /update?action=... -> perform an action, then re-render
    public static void handle(HttpExchange exchange) throws IOException {
        // Load this logged-in student's own update board.
        board.setUser(access.Access.getLoggedInId(exchange));

        String query = exchange.getRequestURI().getQuery();
        String currentId = access.Access.getLoggedInId(exchange);
        String message = "";
        String error = "";

        if (query != null && !query.isEmpty()) {
            String action = param(query, "action");
            try {
                message = perform(action, query, currentId);
            } catch (EmptyFieldException e) {
                error = e.getMessage();
            } catch (UpdateNotFoundException e) {
                error = e.getMessage();
            } catch (AttachmentException e) {
                error = e.getMessage();
            } catch (UpdateException e) {
                // polymorphic fallback for any future UpdateException subclass
                error = e.getMessage();
            }
        }

        String body = page(message, error);
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    // Runs one action; throws the feature's custom exceptions on bad input.
    private static String perform(String action, String query, String currentId) throws UpdateException {
        if (action == null) {
            return "";
        }
        switch (action) {
            case "pull": {
                // Import the latest headlines from the Universiti Malaya website.
                UmNewsFetcher news = new UmNewsFetcher();
                if (!news.fetch()) {
                    throw new UpdateException(news.getError());
                }
                int added = 0;
                for (int i = 0; i < news.getCount(); i++) {
                    String title = news.getTitles()[i];
                    if (!board.hasTitle(title)) {
                        board.addUpdate(title, "University", news.getDates()[i]
                                + (news.getLinks()[i].isEmpty() ? "" : " | " + news.getLinks()[i]),
                                "UM website");
                        added++;
                    }
                }
                return added == 0
                        ? "Already up to date - no new announcements on the university site."
                        : "Imported " + added + " announcement(s) from um.edu.my.";
            }            case "add": {
                String title = param(query, "title");
                String category = param(query, "category");
                String details = param(query, "details");
                String author = currentId == null || currentId.isEmpty() ? "student" : currentId;
                UpdatePost p = board.addUpdate(title, category, details, author);
                return "Added update " + p.getId() + ".";
            }
            case "edit": {
                String id = param(query, "id");
                String value = param(query, "value");
                int field = Integer.parseInt(param(query, "field"));
                board.editUpdate(id, field, value);
                return "Update " + id + " edited.";
            }
            case "minimize": {
                UpdatePost p = board.findById(param(query, "id"));
                if (p == null) {
                    throw new UpdateNotFoundException(param(query, "id"));
                }
                p.setMinimized(!p.isMinimized());
                board.save();
                return p.getId() + " is now " + (p.isMinimized() ? "minimized" : "expanded") + ".";
            }
            case "sort": {
                sortModeParam = "oldest".equals(param(query, "mode")) ? "oldest" : "latest";
                return "Sorted " + sortModeParam + " first.";
            }
            case "delete": {
                board.deleteUpdate(param(query, "id"));
                return "Update deleted.";
            }
            default:
                return "";
        }
    }

    private static String param(String query, String key) {
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv[0].equals(key) && kv.length == 2 && !kv[1].isEmpty()) {
                return java.net.URLDecoder.decode(kv[1], StandardCharsets.UTF_8).trim();
            }
        }
        return "";
    }    private static int sortMode() {
        return "oldest".equals(sortModeParam) ? UpdateBoard.SORT_OLDEST : UpdateBoard.SORT_LATEST;
    }

    private static String page(String message, String error) {
        StringBuilder cards = new StringBuilder();
        UpdatePost[] list = board.getSorted(sortMode());
        for (int i = 0; i < list.length; i++) {
            cards.append(card(list[i], i + 1));
        }
        if (list.length == 0) {
            cards.append("<p class=\"lede\">No updates yet — post the first one!</p>");
        }

        String notice = message.isEmpty() ? ""
                : "<div class=\"notice ok-msg\">" + esc(message) + "</div>";
        String problem = error.isEmpty() ? ""
                : "<div class=\"notice err-msg\">" + esc(error) + "</div>";

        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="utf-8">
                    <title>StudyBuddy - Updates</title>
                    <style>%s</style>
                    <style>
                        body { font-family: "Comic Sans MS", "Segoe UI", cursive, sans-serif; }
                        .notice { padding: 12px 20px; max-width: 520px; font-weight: 600;
                                  border-radius: 14px; }
                        .ok-msg  { background: #c8e6c9; color: #2e5b33; }
                        .err-msg { background: #ffd6da; color: #8e2c37; }
                        .cards { display: flex; flex-direction: column; gap: 16px; max-width: 640px; }
                        .upost { background: #fdf6ec; color: #5b5350; border-radius: 18px;
                                 border: 2px solid #f3d9b1; padding: 18px 22px;
                                 box-shadow: 0 4px 14px rgba(90,58,140,0.15); }
                        .upost:nth-child(3n+1) { background: #fdf1f4; border-color: #f6c6d3; }
                        .upost:nth-child(3n+2) { background: #eef3fb; border-color: #c9d8f0; }
                        .upost:nth-child(3n)   { background: #edf7ef; border-color: #bfe3c8; }
                        .upost h3 { margin: 0 0 4px; color: #6b4f8a; font-size: 20px; }
                        .upost .snippet { color: #8a8078; font-size: 14px; font-style: italic;
                                          margin: 4px 0 2px; }
                        .upost .meta { color: #a89bbf; font-size: 13px; margin-bottom: 8px; }
                        .upost .files { color: #d98f4e; font-size: 13px; }
                        .rowform { display: inline-flex; gap: 6px; margin: 4px 4px 0 0; }
                        .mini { font-size: 12px; padding: 5px 12px; background: #e8dcf5; color: #5b4a7d;
                                border: none; border-radius: 999px; cursor: pointer;
                                font-family: inherit; text-decoration: none; display: inline-block; }
                        .mini:hover { background: #d9c6ef; }
                        .sticker { position: fixed; right: 34px; bottom: 90px; z-index: 50;
                                   background: #ffe9a8; color: #7a5b16; padding: 16px 20px;
                                   border-radius: 22px 22px 4px 22px; font-size: 15px;
                                   font-weight: 700; transform: rotate(-4deg);
                                   box-shadow: 0 10px 24px rgba(90,58,140,0.28);
                                   border: 2px solid #f2d478; }
                        .addpanel { margin-top: 30px; max-width: 520px; }
                        .addpanel input { width: 100%%; margin-bottom: 10px; text-align: left; letter-spacing: normal; }
                        .toolbar { display: flex; gap: 12px; margin: 8px 0 22px; }
                    </style>
                </head>
                <body>
                    %s
                    %s
                    <div class="sticker">You've got this! &#127775;</div>
                    <div class="hero" style="max-width: 700px;">
                        <div class="kicker">Campus &amp; study news board</div>
                        <h1 class="display" style="font-size: clamp(44px, 5vw, 72px);">Updates</h1>
                        %s
                        %s
                        <div class="toolbar">
                            <a class="mini" href="/update?action=pull">📥 Pull from university website</a>
                            <a class="mini" href="/update?action=sort&amp;mode=latest">Sort: latest first</a>
                            <a class="mini" href="/update?action=sort&amp;mode=oldest">Sort: oldest first</a>
                        </div>
                        <div class="cards">%s</div>
                        <div class="panel addpanel" style="padding: 26px;">
                            <h3 style="margin: 0 0 14px; font-family: Georgia, serif;">Post a new update</h3>
                            <form method="get" action="/update">
                                <input type="hidden" name="action" value="add">
                                <input name="title" placeholder="Title" required>
                                <input name="category" placeholder="Category (Study, Campus, Clubs)" required>
                                <input name="details" placeholder="Details (optional)">
                                <button class="btn-white" type="submit">Post update</button>
                            </form>
                        </div>
                        <a class="btn-cta" href="/home" style="margin-top: 26px;">Back to Home
                            <svg width="14" height="14" viewBox="0 0 14 14" fill="none">
                                <path d="M1 7h11M8 3l4 4-4 4" stroke="#2b2350" stroke-width="2"/>
                            </svg>
                        </a>
                    </div>
                </body>
                </html>
                """.formatted(Ui.style(), Ui.nav("update", "/home", "Exit"), Ui.scenery(),
                notice, problem, cards.toString());
    }

    // One update card: minimized shows only the title line, expanded shows
    // every field plus per-field edit forms (mirrors the console feature).
    private static String card(UpdatePost p, int num) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"upost\">");
        sb.append("<h3>").append(esc(p.getTitle())).append("</h3>");
        sb.append("<div class=\"meta\">#").append(num).append(" &middot; ").append(esc(p.getId()))
          .append(" &middot; ").append(esc(p.getCategory()))
          .append(" &middot; posted ").append(esc(p.getCreatedRaw()))
          .append(" &middot; by ").append(esc(p.getAuthor()))
          .append(p.isMinimized() ? " &middot; [MIN]" : " &middot; [EXP]").append("</div>");
        if (p.isMinimized()) {
            // Minimized: title + a short detail snippet only
            String details = p.getDetails() == null ? "" : p.getDetails().trim();
            if (!details.isEmpty()) {
                String snippet = details.length() > 60
                        ? details.substring(0, 57) + "..." : details;
                sb.append("<div class=\"snippet\">").append(esc(snippet)).append("</div>");
            }
        } else {
            String details = p.getDetails() == null ? "" : p.getDetails();
            // University imports carry "date | link" in details; show date, make link clickable.
            if (details.contains(" | http")) {
                int cut = details.indexOf(" | http");
                String when = details.substring(0, cut).trim();
                String url = details.substring(cut + 3).trim();
                sb.append("<p style=\"margin: 4px 0;\">");
                if (!when.isEmpty()) {
                    sb.append(esc(when)).append(" — ");
                }
                sb.append("<a href=\"").append(esc(url)).append("\" target=\"_blank\" ")
                  .append("style=\"color:#f7b267;\">read on um.edu.my ↗</a></p>");
            } else {
                sb.append("<p style=\"margin: 4px 0;\">").append(esc(details)).append("</p>");
            }
            sb.append("<div class=\"meta\">Last modified: ").append(esc(p.getLastModifiedRaw())).append("</div>");
            String[] att = p.getAttachments();
            if (att.length > 0) {
                sb.append("<div class=\"files\">📎 ");
                for (int i = 0; i < att.length; i++) {
                    sb.append(esc(new java.io.File(att[i]).getName()));
                    if (i < att.length - 1) {
                        sb.append(", ");
                    }
                }
                sb.append("</div>");
            }
        }
        // per-field edit: field number 1..4 matches UpdatePost.setField
        String[] fields = {"title", "category", "details", "author"};
        for (int f = 0; f < fields.length; f++) {
            if (p.isMinimized() && f != 0) {
                continue;
            }
            sb.append("<form class=\"rowform\" method=\"get\" action=\"/update\">")
              .append("<input type=\"hidden\" name=\"action\" value=\"edit\">")
              .append("<input type=\"hidden\" name=\"id\" value=\"").append(esc(p.getId())).append("\">")
              .append("<input type=\"hidden\" name=\"field\" value=\"").append(f + 1).append("\">")
              .append("<input class=\"mini\" name=\"value\" placeholder=\"new ").append(fields[f]).append("\">")
              .append("<button class=\"mini\" type=\"submit\">edit ").append(fields[f]).append("</button>")
              .append("</form>");
        }
        sb.append("<a class=\"mini\" href=\"/update?action=minimize&amp;id=").append(esc(p.getId())).append("\">")
          .append(p.isMinimized() ? "expand" : "minimize").append("</a>");
        sb.append("<a class=\"mini\" href=\"/update?action=delete&amp;id=").append(esc(p.getId()))
          .append("\" onclick=\"return confirm('Delete this update?')\">delete</a>");
        sb.append("</div>");
        return sb.toString();
    }

    private static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
