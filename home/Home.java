package home;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import ui.Ui;

public class Home {

    // Shown after a successful login. Each menu item links to a page
    // that will be implemented in its own class later.
    public static void handle(HttpExchange exchange) throws IOException {
        String body = page(exchange.getRequestURI().getQuery());

        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String page(String query) {
        // "from=exit" means the user clicked Exit on the home menu,
        // so we greet them back with a floating message.
        String toast = "from=exit".equals(query)
                ? "<div id=\"toast\">You are back at the main page</div>"
                : "";

        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="utf-8">
                    <title>StudyBuddy - Home</title>
                    <style>%s</style>
                </head>
                <body>
                    %s
                    %s
                    %s
                    <div class="hero">
                        <div class="kicker">
                            <svg width="22" height="22" viewBox="0 0 26 26" fill="none">
                                <path d="M2 21 L13 3 L24 21 H17.5 L13 12.5 L8.5 21 Z" fill="#f7b267"/>
                            </svg>
                            Welcome back. Where would you like to go today?
                        </div>
                        <h1 class="display" style="font-size: clamp(48px, 6vw, 80px);">Study Space</h1>
                        <p class="lede">Pick a section below — your schedule,
                            updates and trackers are all in one place.</p>
                        <div class="panel menu" style="padding: 26px; margin-top: 10px;">
                            <a href="/schedule">Schedule</a>
                            <a href="/update">Update</a>
                            <a href="/trackers">Trackers</a>
                            <a class="exit" href="/farewell">Exit</a>
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(Ui.style(), toast, Ui.nav("", "/", "Exit"), Ui.scenery());
    }
}
