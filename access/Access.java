package access;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import ui.Ui;

public class Access {

    // Returns the logged-in student ID stored in the session cookie,
    // or null if the browser is not logged in. Features use this to
    // load/save each user's own data files.
    public static String getLoggedInId(HttpExchange exchange) {
        String cookies = exchange.getRequestHeaders().getFirst("Cookie");
        if (cookies == null) {
            return null;
        }
        for (String c : cookies.split("; ")) {
            if (c.startsWith("studybuddy=")) {
                String id = c.substring("studybuddy=".length()).trim();
                return id.isEmpty() ? null : id;
            }
        }
        return null;
    }

    // Kept for compatibility: logged in = a usable ID in the cookie.
    public static boolean isLoggedIn(HttpExchange exchange) {
        return getLoggedInId(exchange) != null;
    }

    // Sends the user to the login page. Call when isLoggedIn() is false.
    public static void redirectToLogin(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Location", "/login");
        exchange.sendResponseHeaders(302, -1);
    }

    // Handles the /login page: shows the form, then checks the entered ID.
    public static void handle(HttpExchange exchange) throws IOException {
        String query = exchange.getRequestURI().getQuery();
        String id = query == null ? "" : getValue(query, "id");

        String body;
        if (id.isEmpty()) {
            body = loginPage("", "");
        } else if (id.matches("\\d{8}")) {
            // remember WHO is logged in: the cookie carries the student ID,
            // then go to schedule
            data.DataStore.save("LOGIN | id=" + id);
            exchange.getResponseHeaders().add("Set-Cookie", "studybuddy=" + id + "; Path=/");
            exchange.getResponseHeaders().set("Location", "/schedule");
            exchange.sendResponseHeaders(302, -1);
            return;
        } else {
            body = loginPage(id, "<p class='err'>Login failed! Please enter exactly 8 integers.</p>");
        }

        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String getValue(String query, String key) {
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2 && kv[0].equals(key)) {
                return URLDecoder.decode(kv[1], StandardCharsets.UTF_8);
            }
        }
        return "";
    }

    private static String loginPage(String value, String message) {
        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="utf-8">
                    <title>StudyBuddy - Log in</title>
                    <style>%s</style>
                </head>
                <body>
                    %s
                    %s
                    <div class="hero">
                        <div class="panel" style="padding: 46px 56px; width: max-content; align-self: center; margin: auto;">
                            <h1 style="font-family: Georgia, serif; font-size: 34px; margin: 0 0 6px;">Log in</h1>
                            <p style="color: #d3bfff; margin: 0 0 24px;">Enter your 8-digit ID</p>
                            %s
                            <form method="get" action="/login" style="display: flex; flex-direction: column; gap: 18px;">
                                <input name="id" value="%s" maxlength="8" placeholder="12345678" autofocus>
                                <div style="display: flex; gap: 12px;">
                                    <button class="btn-white" type="submit">Log in</button>
                                    <button class="btn-ghost" type="button" onclick="window.location.href='/'">Back to main</button>
                                </div>
                            </form>
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(Ui.style(), Ui.nav("", "/login", "Log in"), Ui.scenery(), message, value);
    }
}
