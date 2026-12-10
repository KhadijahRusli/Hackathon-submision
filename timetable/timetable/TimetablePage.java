package timetable;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import ui.Ui;

/**
 * The /schedule page - Ghibli-inspired weekly board.
 * - Week view as pastel day columns, plus an add form and day filter.
 * - Animated floating mascot (CSS-only fox) cheering the student on.
 * - Classes whose end time has passed today get an affirmation + sticker.
 * All validation failures come back as TimetableException subclasses and
 * are shown as gentle error messages on the page.
 */
public class TimetablePage {

    // The day currently filtered on, set by applyAction for the "day" action.
    // Cleared at the start of every request so the filter never leaks between pages.
    private static String filterDay = "";

    public static void handle(HttpExchange exchange) throws IOException {
        // Load this logged-in student's own schedule.
        Timetable.setUser(access.Access.getLoggedInId(exchange));
        filterDay = "";
        String[][] params = parseBody(exchange);
        String message = applyAction(params);

        String body = page(message == null ? "" : message);
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    /** Reads POST form data; falls back to the query string for GET. */
    private static String[][] parseBody(HttpExchange exchange) throws IOException {
        String raw;
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            raw = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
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
        int c = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == target) {
                c++;
            }
        }
        return c;
    }

    private static String getParam(String[][] pairs, String key) {
        for (String[] kv : pairs) {
            if (kv[0].equals(key)) {
                return kv[1];
            }
        }
        return null;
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

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Performs the requested action and returns the message to show. */
    private static String applyAction(String[][] params) {
        String action = getParam(params, "action");
        if (action == null) {
            return null;
        }
        switch (action) {
            case "add":    return doAdd(params);
            case "edit":   return doEdit(params);
            case "delete": return doDelete(params);
            case "day":    return doViewDay(params);
            default:       return "<span class=\"err\">Unknown action.</span>";
        }
    }

    private static String formValue(String[][] params, String key) {
        String v = getParam(params, key);
        return v == null ? "" : v.trim();
    }

    private static String doAdd(String[][] params) {
        String date = formValue(params, "date");
        String day = formValue(params, "day");
        if (date.isEmpty() && day.isEmpty()) {
            return "<span class=\"err\">Pick a date from the calendar, or choose a weekly day.</span>";
        }
        try {
            TimetableEntry e = Timetable.add(
                    formValue(params, "subjectName"),
                    formValue(params, "subjectCode"),
                    day,
                    formValue(params, "startTime"),
                    formValue(params, "endTime"),
                    formValue(params, "venue"),
                    formValue(params, "lecturer"),
                    date);
            return "<span class=\"ok\">Added class #" + e.getId() + ":</span> " + escape(e.toString());
        } catch (TimetableException e) {
            // InvalidDayException, InvalidDateException, InvalidTimeException (and its
            // child InvalidTimeRangeException), EntryNotFoundException, TimetableFullException
            return "<span class=\"err\">" + escape(e.getMessage()) + "</span>";
        }
    }

    private static String doEdit(String[][] params) {
        int id = parseInt(getParam(params, "id"));
        if (id < 0) {
            return "<span class=\"err\">Enter the id of the class to edit.</span>";
        }
        try {
            Timetable.edit(id,
                    formValue(params, "subjectName"),
                    formValue(params, "subjectCode"),
                    formValue(params, "day"),
                    formValue(params, "startTime"),
                    formValue(params, "endTime"),
                    formValue(params, "venue"),
                    formValue(params, "lecturer"),
                    formValue(params, "date"));
            return "<span class=\"ok\">Updated class #" + id + ".</span>";
        } catch (TimetableException e) {
            return "<span class=\"err\">" + escape(e.getMessage()) + "</span>";
        }
    }

    private static String doDelete(String[][] params) {
        int id = parseInt(getParam(params, "id"));
        if (id < 0) {
            return "<span class=\"err\">Enter the id of the class to delete.</span>";
        }
        try {
            Timetable.delete(id);
            return "<span class=\"ok\">Deleted class #" + id + ". One less thing to attend!</span>";
        } catch (TimetableException e) {
            return "<span class=\"err\">" + escape(e.getMessage()) + "</span>";
        }
    }

    private static String doViewDay(String[][] params) {
        String day = formValue(params, "day");
        try {
            Timetable.getByDay(day); // validates the day name
            filterDay = day;         // page() then lists ONLY this day
            return "";
        } catch (TimetableException e) {
            return "<span class=\"err\">" + escape(e.getMessage()) + "</span>";
        }
    }

    // ---------- affirmation helpers ----------

    private static final String[] AFFIRMATIONS = {
        "You showed up today - that already makes you amazing!",
        "Another class conquered. Your future self says thank you!",
        "Small steps every day. You are growing more than you know!",
        "You did it! Rest well - even the moon takes breaks.",
        "Learning happened here. Be proud of yourself!",
        "One class closer to your dreams. Keep shining!",
        "You survived the slides AND the lecturer. Legendary!"
    };

    private static final String[] STICKERS = { "✿", "★", "❀", "✧", "☕", "🌸", "🌱", "🦊" };

    /** A stable affirmation for a given entry id, so it doesn't reshuffle on refresh. */
    private static String affirmationFor(int id) {
        return AFFIRMATIONS[id % AFFIRMATIONS.length];
    }

    private static String stickerFor(int id) {
        return STICKERS[id % STICKERS.length];
    }

    // ---------- page rendering ----------

    private static String entryRow(TimetableEntry e, boolean showDate) {
        String dateHtml = showDate && !e.getDate().isEmpty()
                ? "<span class=\"clsDate\">" + escape(e.getDate()) + "</span>" : "";
        return """
                <div class="item">
                    <details>
                        <summary><span class="arrow">&#9654;</span>
                            <span class="clsTime">%s &ndash; %s</span>
                            <strong>%s</strong> <span class="clsCode">(%s)</span>
                            %s
                            <span class="clsId">#%d</span>
                        </summary>
                        <div class="itemBody">
                            <div class="clsMeta">%s &middot; Lecturer: %s</div>
                            <details class="editbox">
                                <summary class="editToggle">Edit this class</summary>
                                <form method="post" action="/schedule">
                                    <input type="hidden" name="action" value="edit">
                                    <input type="hidden" name="id" value="%d">
                                    <label class="field">Subject name (empty = keep)</label>
                                    <input type="text" name="subjectName" value="%s">
                                    <label class="field">Subject code</label>
                                    <input type="text" name="subjectCode" value="%s">
                                    <label class="field">Date (calendar - leave empty to keep)</label>
                                    <input type="date" name="date" value="%s">
                                    <label class="field">Start / End time (leave empty to keep)</label>
                                    <div class="timeRow">
                                        <input type="time" name="startTime" value="%s">
                                        <input type="time" name="endTime" value="%s">
                                    </div>
                                    <label class="field">Venue</label>
                                    <input type="text" name="venue" value="%s">
                                    <label class="field">Lecturer</label>
                                    <input type="text" name="lecturer" value="%s">
                                    <button class="btn-mini" type="submit" style="margin-top: 8px;">Save changes</button>
                                </form>
                            </details>
                            <form class="itemActions" method="post" action="/schedule">
                                <input type="hidden" name="action" value="delete">
                                <input type="hidden" name="id" value="%d">
                                <button class="btn-mini btnDelete" type="submit">Delete class</button>
                            </form>
                        </div>
                    </details>
                </div>
                """.formatted(
                Timetable.timeLabel(e.getStartTime()), Timetable.timeLabel(e.getEndTime()),
                escape(e.getSubjectName()), escape(e.getSubjectCode()),
                dateHtml, e.getId(),
                escape(e.getVenue()), escape(e.getLecturer()),
                e.getId(),
                escape(e.getSubjectName()), escape(e.getSubjectCode()),
                e.getDate(), e.getStartTime(), e.getEndTime(),
                escape(e.getVenue()), escape(e.getLecturer()),
                e.getId());
    }

    /** A class card for the weekly board columns (compact, no edit form). */
    private static String boardCard(TimetableEntry e) {
        String done = "";
        if (e.getEndTime().compareTo(nowTime()) <= 0) {
            done = "<div class=\"affirm\"><span class=\"sticker\">" + stickerFor(e.getId())
                    + "</span> " + escape(affirmationFor(e.getId())) + "</div>";
        }
        return """
                <div class="chipCard">
                    <div class="chipTime">%s &ndash; %s</div>
                    <div class="chipName">%s</div>
                    <div class="chipMeta">%s &middot; %s</div>
                    %s
                    <form method="post" action="/schedule" class="chipForm">
                        <input type="hidden" name="action" value="delete">
                        <input type="hidden" name="id" value="%d">
                        <button class="chipX" type="submit" title="Delete class">&times;</button>
                    </form>
                </div>
                """.formatted(
                Timetable.timeLabel(e.getStartTime()), Timetable.timeLabel(e.getEndTime()),
                escape(e.getSubjectName()), escape(e.getVenue()), escape(e.getLecturer()),
                done, e.getId());
    }

    /** Current server time as "HH:MM". */
    private static String nowTime() {
        java.time.LocalTime now = java.time.LocalTime.now();
        return String.format("%02d:%02d", now.getHour(), now.getMinute());
    }

    private static String todayName() {
        switch (java.time.LocalDate.now().getDayOfWeek()) {
            case MONDAY: return "Monday";
            case TUESDAY: return "Tuesday";
            case WEDNESDAY: return "Wednesday";
            case THURSDAY: return "Thursday";
            case FRIDAY: return "Friday";
            case SATURDAY: return "Saturday";
            default: return "Sunday";
        }
    }

    private static String dayOptions(String selected) {
        StringBuilder sb = new StringBuilder();
        sb.append("<option value=\"\"").append(selected.isEmpty() ? " selected" : "")
                .append(">Every day</option>");
        for (String d : Timetable.DAYS) {
            sb.append("<option value=\"").append(d).append("\"")
                    .append(d.equals(selected) ? " selected" : "").append(">")
                    .append(d).append("</option>");
        }
        return sb.toString();
    }

    /** CSS-only animated fox: bobs, wags its tail, blinks and speaks. */
    private static String mascot() {
        return """
                <div class="mascot" title="Buddy the fox believes in you!">
                    <div class="fox">
                        <div class="ear earL"></div>
                        <div class="ear earR"></div>
                        <div class="face">
                            <div class="eye eyeL"></div>
                            <div class="eye eyeR"></div>
                            <div class="nose"></div>
                            <div class="mouth"></div>
                            <div class="blush blushL"></div>
                            <div class="blush blushR"></div>
                        </div>
                        <div class="tail"></div>
                    </div>
                    <div class="speech" id="foxSay">You've got this! &#127807;</div>
                </div>
                <script>
                (function () {
                    var lines = [
                        "You've got this! \\uD83C\\uDF42",
                        "One class at a time! \\uD83C\\uDF4A",
                        "Breathe. You are doing great! \\u2728",
                        "Sniff sniff... success nearby! \\uD83E\\uDD8A"
                    ];
                    var i = 0, el = document.getElementById("foxSay");
                    if (el) {
                        setInterval(function () {
                            i = (i + 1) % lines.length;
                            el.style.opacity = 0;
                            setTimeout(function () {
                                el.textContent = lines[i];
                                el.style.opacity = 1;
                            }, 300);
                        }, 4000);
                    }
                })();
                </script>
                """;
    }

    private static String page(String message) {
        return page(message, filterDay);
    }

    private static String page(String message, String filterDay) {
        boolean filtering = filterDay != null && !filterDay.isEmpty();
        String today = todayName();

        StringBuilder boardHtml = new StringBuilder();
        for (String day : Timetable.DAYS) {
            boardHtml.append("<div class=\"dayCol")
                    .append(day.equals(today) ? " today" : "").append("\">")
                    .append("<div class=\"dayHead\">").append(day.substring(0, 3))
                    .append(day.equals(today)
                            ? "<span class=\"todayDot\" title=\"today\"></span>" : "")
                    .append("</div>");
            for (TimetableEntry e : Timetable.getEntries()) {
                if (e.getDay().equalsIgnoreCase(day)) {
                    boardHtml.append(boardCard(e));
                }
            }
            boardHtml.append("</div>");
        }

        // list under the header: everything, or just the requested day
        StringBuilder listHtml = new StringBuilder();
        if (filtering) {
            TimetableEntry[] list = null;
            try {
                list = Timetable.getByDay(filterDay);
            } catch (TimetableException ignored) {
            }
            listHtml.append("<div class=\"panel itemlist\">");
            listHtml.append("<div class=\"listTitle\">Classes on ").append(escape(filterDay))
                    .append(" <a class=\"clearLink\" href=\"/schedule\">show every day</a></div>");
            if (list == null || list.length == 0) {
                listHtml.append("<p class=\"lede\">No classes on ").append(escape(filterDay))
                        .append(" - enjoy the free day! \uD83C\uDF3F</p>");
            } else {
                for (TimetableEntry e : list) {
                    listHtml.append(entryRow(e, true));
                }
            }
            listHtml.append("</div>");
        } else {
            listHtml.append("<div class=\"panel itemlist\">");
            listHtml.append("<div class=\"listTitle\">All classes (")
                    .append(Timetable.getCount()).append(") - click one to edit</div>");
            if (Timetable.getCount() == 0) {
                listHtml.append("<p class=\"lede\">No classes yet. Add your first one below!</p>");
            } else {
                for (TimetableEntry e : Timetable.getEntries()) {
                    listHtml.append(entryRow(e, true));
                }
            }
            listHtml.append("</div>");
        }

        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="utf-8">
                    <title>StudyBuddy - Schedule</title>
                    <style>%s
                    /* ---- schedule page (Ghibli-inspired) ---- */
                    .hero { max-width: 1150px; }
                    .boardWrap { position: relative; z-index: 5; margin-top: 26px;
                                 background: rgba(255, 246, 235, 0.10); border: 1px solid rgba(255,255,255,0.28);
                                 border-radius: 14px; padding: 20px; backdrop-filter: blur(6px); }
                    .boardTitle { font-size: 15px; color: #ffe9d2; letter-spacing: 1px; margin: 0 0 14px; }
                    .weekBoard { display: grid; grid-template-columns: repeat(7, 1fr); gap: 12px; }
                    .dayCol { background: rgba(255,255,255,0.10); border: 1px solid rgba(255,255,255,0.22);
                              border-radius: 10px; padding: 10px; min-height: 130px; }
                    .dayCol.today { background: rgba(247,178,103,0.18); border-color: rgba(247,178,103,0.6); }
                    .dayHead { font-size: 13.5px; font-weight: 700; color: #ffe9d2; margin-bottom: 8px;
                               display: flex; align-items: center; gap: 6px; }
                    .todayDot { width: 8px; height: 8px; border-radius: 50%%; background: #f7b267;
                                box-shadow: 0 0 8px #f7b267; animation: pulse 1.6s infinite; }
                    @keyframes pulse { 0%%,100%% { opacity: 1; } 50%% { opacity: 0.35; } }
                    .chipCard { position: relative; background: #fff7ec; color: #4a3560; border-radius: 8px;
                                padding: 8px 10px 6px; margin-bottom: 8px; font-size: 12.5px;
                                box-shadow: 0 3px 8px rgba(20,10,50,0.25); }
                    .chipTime { font-size: 11px; font-weight: 700; color: #b3541e; }
                    .chipName { font-weight: 700; margin: 2px 0; }
                    .chipMeta { color: #7a6a92; font-size: 11px; }
                    .chipX { position: absolute; top: 4px; right: 6px; background: none; border: none;
                             color: #c98a6b; font-size: 14px; cursor: pointer; padding: 0 3px; }
                    .chipX:hover { color: #c62828; }
                    .affirm { margin-top: 6px; font-size: 11.5px; line-height: 1.45; color: #2e7d32;
                              background: #eaf7ea; border-radius: 6px; padding: 6px 8px; }
                    .sticker { font-size: 14px; margin-right: 4px; }
                    /* list + forms */
                    .schedule-grid { display: flex; flex-wrap: wrap; gap: 26px; margin-top: 26px; position: relative; z-index: 5; }
                    .card { padding: 22px; width: 340px; }
                    .card h2 { margin: 0 0 14px; font-size: 20px; color: #fff; }
                    .card label.field { display: block; margin: 10px 0 4px; font-size: 14px; color: #ede4ff; }
                    .card input[type=text], .card select {
                        font-size: 15px; padding: 10px; width: 100%%; letter-spacing: normal;
                        background: rgba(255,255,255,0.92); border: none; border-radius: 3px; color: #2b2350;
                    }
                    .itemlist { padding: 16px 20px; width: 100%%; max-width: 760px; }
                    .listTitle { font-size: 15px; color: #ffe9d2; margin-bottom: 12px; }
                    .clearLink { color: #f7b267; font-size: 12.5px; margin-left: 10px; text-decoration: none; }
                    .clearLink:hover { text-decoration: underline; }
                    .item { padding: 0; border: 1px solid rgba(255,255,255,0.18);
                            background: rgba(255,255,255,0.08); border-radius: 4px; margin-bottom: 12px; }
                    .item summary { cursor: pointer; padding: 14px 18px; color: #f3ecff; font-size: 15px;
                                    list-style: none; user-select: none; }
                    .item summary::-webkit-details-marker { display: none; }
                    .item summary:hover { background: rgba(255,255,255,0.10); border-radius: 4px; }
                    .item .arrow { display: inline-block; color: #f7b267; margin-right: 6px;
                                   transition: transform 0.15s ease; font-size: 13px; }
                    .item[open] .arrow { transform: rotate(90deg); }
                    .itemBody { padding: 2px 18px 14px; }
                    .clsTime { color: #ffd9a0; font-weight: 600; margin-right: 10px; }
                    .clsCode { color: #d3bfff; font-size: 13px; }
                    .clsId { float: right; color: #d3bfff; font-size: 12.5px; }
                    .clsMeta { margin-top: 8px; font-size: 13.5px; color: #d3bfff; }
                    .clsDate { display: inline-block; color: #ffd9a0; font-size: 12.5px;
                               background: rgba(247,178,103,0.25); border: 1px solid rgba(247,178,103,0.5);
                               border-radius: 10px; padding: 1px 9px; margin-left: 8px; }
                    .itemActions { margin-top: 8px; }
                    .btn-mini { background: rgba(255,255,255,0.16); color: #fff; font-size: 12.5px;
                                padding: 5px 12px; border: 1px solid rgba(255,255,255,0.35);
                                border-radius: 3px; cursor: pointer; }
                    .btn-mini:hover { background: rgba(255,255,255,0.28); }
                    .btnDelete { background: rgba(198,40,40,0.55); border-color: rgba(255,120,120,0.6); }
                    .btnDelete:hover { background: rgba(198,40,40,0.85); }
                    .editbox { margin-top: 12px; }
                    .editToggle { cursor: pointer; display: inline-block; font-size: 13px; color: #d3bfff;
                                  padding: 5px 0; list-style: none; user-select: none; }
                    .editToggle::-webkit-details-marker { display: none; }
                    .editToggle:hover { color: #fff; }
                    .editbox[open] .editToggle { color: #f7b267; }
                    .editbox form { margin-top: 8px; max-width: 420px; display: flex;
                                    flex-direction: column; gap: 4px; }
                    .editbox .field { font-size: 12.5px; color: #d3bfff; margin-top: 6px; }
                    .editbox input[type=text], .editbox input[type=date], .editbox input[type=time], .editbox select {
                        font-size: 14px; padding: 8px; width: 100%%; letter-spacing: normal;
                        background: rgba(255,255,255,0.92); border: none; border-radius: 3px; color: #2b2350; }
                    .editbox .btn-mini { align-self: flex-start; margin-top: 8px; padding: 7px 16px; }
                    .timeRow { display: flex; gap: 10px; }
                    .timeRow input { text-align: center; }
                    input[type=date], input[type=time] { letter-spacing: normal; }
                    .dayForm { display: flex; gap: 10px; align-items: center; margin-top: 20px; position: relative; z-index: 5; }
                    .dayForm select { font-size: 14px; padding: 9px 12px; border-radius: 3px; border: none;
                                      background: rgba(255,255,255,0.92); color: #2b2350; }
                    .msg { position: relative; z-index: 5; min-height: 24px; font-size: 15px; margin-top: 18px; max-width: 760px; }
                    .msg:empty { display: none; margin: 0; min-height: 0; }
                    .hint { font-size: 12.5px; color: #d3bfff; margin-top: 6px; }
                    /* ---- mascot fox ---- */
                    .mascot { position: fixed; right: 34px; bottom: 200px; z-index: 50;
                              display: flex; flex-direction: column; align-items: center;
                              animation: floaty 3.4s ease-in-out infinite; pointer-events: auto; }
                    @keyframes floaty { 0%%,100%% { transform: translateY(0); } 50%% { transform: translateY(-14px); } }
                    .fox { position: relative; width: 74px; height: 62px; }
                    .fox .face { position: absolute; bottom: 0; left: 5px; width: 64px; height: 52px;
                                 background: #f2925c; border-radius: 46%% 46%% 52%% 52%%; }
                    .fox .face::before { content: ""; position: absolute; bottom: 0; left: 10px; width: 44px;
                                         height: 26px; background: #fff3e6; border-radius: 50%% 50%% 46%% 46%%; }
                    .fox .ear { position: absolute; top: -12px; width: 0; height: 0;
                                border-left: 13px solid transparent; border-right: 13px solid transparent;
                                border-bottom: 22px solid #f2925c; }
                    .fox .earL { left: 2px; transform: rotate(-8deg); }
                    .fox .earR { right: 2px; transform: rotate(8deg); }
                    .fox .eye { position: absolute; top: 22px; width: 8px; height: 8px; background: #33203d;
                                border-radius: 50%%; animation: blink 4.2s infinite; }
                    .fox .eyeL { left: 20px; }
                    .fox .eyeR { right: 20px; }
                    @keyframes blink { 0%%, 92%%, 100%% { transform: scaleY(1); } 95%% { transform: scaleY(0.1); } }
                    .fox .nose { position: absolute; bottom: 18px; left: 50%%; transform: translateX(-50%%);
                                 width: 8px; height: 6px; background: #33203d; border-radius: 50%%; }
                    .fox .mouth { position: absolute; bottom: 10px; left: 50%%; transform: translateX(-50%%);
                                  width: 14px; height: 7px; border: 2px solid #33203d; border-top: none;
                                  border-radius: 0 0 12px 12px; }
                    .fox .blush { position: absolute; top: 32px; width: 9px; height: 5px; background: #ffb3a0;
                                  border-radius: 50%%; opacity: 0.85; }
                    .fox .blushL { left: 12px; }
                    .fox .blushR { right: 12px; }
                    .fox .tail { position: absolute; bottom: 2px; right: -22px; width: 26px; height: 16px;
                                 background: #f2925c; border-radius: 60%% 60%% 60%% 60%%; transform-origin: left center;
                                 animation: wag 1.1s ease-in-out infinite; }
                    .fox .tail::after { content: ""; position: absolute; right: 2px; top: 3px; width: 10px;
                                        height: 10px; background: #fff3e6; border-radius: 50%%; }
                    @keyframes wag { 0%%,100%% { transform: rotate(-14deg); } 50%% { transform: rotate(14deg); } }
                    .speech { margin-top: 10px; background: #fff7ec; color: #4a3560; font-size: 12.5px;
                              font-weight: 600; padding: 8px 14px; border-radius: 12px; white-space: nowrap;
                              box-shadow: 0 6px 18px rgba(20,10,50,0.35); transition: opacity 0.3s ease; }
                    .speech::before { content: ""; position: absolute; top: 64px; left: 50%%; margin-left: -6px;
                                      border: 6px solid transparent; border-bottom-color: #fff7ec; }
                    </style>
                </head>
                <body>
                    %s
                    %s
                    %s
                    <div class="hero" style="padding-bottom: 40px;">
                        <div class="kicker">
                            <svg width="22" height="22" viewBox="0 0 26 26" fill="none">
                                <path d="M2 21 L13 3 L24 21 H17.5 L13 12.5 L8.5 21 Z" fill="#f7b267"/>
                            </svg>
                            Know where to be, and when
                        </div>
                        <h1 class="display" style="font-size: clamp(44px, 6vw, 72px);">Schedule</h1>
                        <p class="lede">Your week on a pastel board. Classes that already finished today
                            earn you a little affirmation - collect them all!</p>
                        %s
                        <form class="dayForm" method="post" action="/schedule">
                            <label class="field" style="margin: 0;">Show one day:</label>
                            <select name="day">
                                %s
                            </select>
                            <input type="hidden" name="action" value="day">
                            <button class="btn-mini" type="submit">Show</button>
                        </form>
                        <div class="boardWrap">
                            <div class="boardTitle">THIS WEEK &middot; finished classes get a sticker</div>
                            <div class="weekBoard">
                                %s
                            </div>
                        </div>
                        <div class="schedule-grid">
                            %s

                            <form class="panel card" method="post" action="/schedule">
                                <h2>Add a class</h2>
                                <input type="hidden" name="action" value="add">
                                <label class="field">Subject name</label>
                                <input type="text" name="subjectName" placeholder="e.g. Programming Fundamentals" required>
                                <label class="field">Subject code</label>
                                <input type="text" name="subjectCode" placeholder="e.g. WIX1002" required>
                                <label class="field">Date (from the calendar)</label>
                                <input type="date" name="date">
                                <p class="hint">The day of week is filled in automatically from the date.</p>
                                <label class="field">Time (clock picker)</label>
                                <div class="timeRow">
                                    <input type="time" name="startTime" required>
                                    <input type="time" name="endTime" required>
                                </div>
                                <p class="hint">End must be after start. No date? Unpick it and just
                                    choose a day below for a weekly class.</p>
                                <label class="field">Or weekly day (used only without a date)</label>
                                <select name="day">
                                    <option value="">No fixed date - use this</option>
                                    %s
                                </select>
                                <label class="field">Venue</label>
                                <input type="text" name="venue" placeholder="e.g. DK1" required>
                                <label class="field">Lecturer</label>
                                <input type="text" name="lecturer" placeholder="e.g. Dr. Ali" required>
                                <button class="btn-white" type="submit" style="margin-top: 14px;">Add class</button>
                            </form>
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(Ui.style(), Ui.nav("/schedule", "/home", "Back"),
                Ui.scenery(), mascot(), message, dayOptions(""), boardHtml.toString(),
                listHtml.toString(), dayOptions(""));
    }
}
