package main;

import access.Access;
import home.Home;
import ui.Ui;
import exception.AppException;
import exception.InvalidRequestException;
import exception.MissingRequestException;
import exception.RequestValidator;
import com.sun.net.httpserver.HttpServer;
import java.awt.Desktop;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;

public class Main {

    private static final String PRODUCT_NAME = "StudyBuddy";
    private static final int PORT = 8000;

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/", exchange -> {
            String page;
            try {
                // Throws MissingRequestException / InvalidRequestException on bad input
                RequestValidator.validate(exchange.getRequestURI().getQuery());
                boolean fromExit = "exit".equals(getQueryParam(exchange.getRequestURI().getQuery(), "from"));
                String toast = fromExit ? "<div id=\"toast\">You are back at the main page</div>" : "";
                page = page(toast);
            } catch (MissingRequestException e) {
                // Most specific first: a parameter is missing entirely
                page = errorPage("Nothing to see here", e.describe());
            } catch (InvalidRequestException e) {
                // Parent is caught through its child - same hierarchy, different message
                page = errorPage("Hold on", e.describe());
            } catch (AppException e) {
                // Polymorphic fallback: any future AppException subclass is handled here too.
                // describe() runs the subclass's own override at runtime.
                page = errorPage("Something went wrong", e.describe());
            }
            byte[] body = page.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        server.createContext("/login", Access::handle);
        server.createContext("/home", exchange -> {
            if (!Access.isLoggedIn(exchange)) {
                Access.redirectToLogin(exchange);
                return;
            }
            Home.handle(exchange);
        });
        server.createContext("/farewell", exchange -> {
            if (!Access.isLoggedIn(exchange)) {
                Access.redirectToLogin(exchange);
                return;
            }
            home.Farewell.handle(exchange);
        });
        server.createContext("/trackers", exchange -> {
            // requires the user to be logged in first
            if (!Access.isLoggedIn(exchange)) {
                Access.redirectToLogin(exchange);
                return;
            }
            tracker.track.TrackerPage.handle(exchange);
        });
        server.createContext("/schedule", exchange -> {
            if (!Access.isLoggedIn(exchange)) {
                Access.redirectToLogin(exchange);
                return;
            }
            timetable.TimetablePage.handle(exchange);
        });
        server.createContext("/update", exchange -> {
            if (!Access.isLoggedIn(exchange)) {
                Access.redirectToLogin(exchange);
                return;
            }
            hacathon11.UpdateWeb.handle(exchange);
        });
        server.start();
        System.out.println(PRODUCT_NAME + " is running at http://localhost:" + PORT);
        System.out.println("Press Ctrl+C in this window to stop the server.");

        openInChrome("http://localhost:" + PORT);
    }

    private static void openInChrome(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
                return;
            }
        } catch (Exception ignored) {
        }
        try {
            new ProcessBuilder("cmd", "/c", "start", "chrome", url).start();
        } catch (Exception e) {
            System.out.println("Could not open Chrome automatically. Please open: " + url);
        }
    }

    private static String getQueryParam(String query, String key) {
        if (query == null) {
            return null;
        }
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv[0].equals(key)) {
                return kv.length == 2 ? kv[1] : "";
            }
        }
        return null;
    }

    private static String errorPage(String title, String detail) {
        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="utf-8">
                    <title>StudyBuddy - Error</title>
                    <style>%s</style>
                </head>
                <body>
                    %s
                    <div class="hero">
                        <div class="kicker">Something needs your attention</div>
                        <h1 class="display" style="font-size: clamp(44px, 5vw, 72px);">%s</h1>
                        <p class="lede">%s</p>
                        <a class="btn-cta" href="/">Back to main page
                            <svg width="14" height="14" viewBox="0 0 14 14" fill="none">
                                <path d="M1 7h11M8 3l4 4-4 4" stroke="#2b2350" stroke-width="2"/>
                            </svg>
                        </a>
                    </div>
                </body>
                </html>
                """.formatted(Ui.style(), Ui.nav("", "/", "Home"), Ui.scenery(), title, detail);
    }

    private static String comingSoon(String path) {
        String title = path.substring(1, 2).toUpperCase() + path.substring(2);
        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="utf-8">
                    <title>StudyBuddy - %s</title>
                    <style>%s</style>
                </head>
                <body>
                    %s
                    <div class="hero">
                        <div class="kicker">Under construction</div>
                        <h1 class="display" style="font-size: clamp(48px, 6vw, 84px);">%s</h1>
                        <p class="lede">This section is coming soon. Keep studying — it will be ready before you know it.</p>
                        <a class="btn-cta" href="/schedule">Back to Schedule
                            <svg width="14" height="14" viewBox="0 0 14 14" fill="none">
                                <path d="M1 7h11M8 3l4 4-4 4" stroke="#2b2350" stroke-width="2"/>
                            </svg>
                        </a>
                    </div>
                </body>
                </html>
                """.formatted(title, Ui.style(), Ui.nav(path, "/home", "Back"), Ui.scenery(), title);
    }

    private static String page(String toast) {
        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="utf-8">
                    <title>StudyBuddy</title>
                    <style>%s</style>
                </head>
                <body>
                    %s
                    %s
                    <div class="hero">
                        <div class="kicker">
                            <svg width="22" height="22" viewBox="0 0 26 26" fill="none">
                                <path d="M2 21 L13 3 L24 21 H17.5 L13 12.5 L8.5 21 Z" fill="#f7b267"/>
                            </svg>
                            Journey to better grades. Journey with StudyBuddy
                        </div>
                        <h1 class="display">STUDY<br>BUDDY</h1>
                        <p class="lede">Away from the chaos of scattered notes and deadlined
                            panic lies a calmer way to learn. StudyBuddy brings your study
                            assists, schedule, updates and trackers together in one place.</p>
                        <a class="btn-cta" href="/login">Start the journey
                            <svg width="14" height="14" viewBox="0 0 14 14" fill="none">
                                <path d="M1 7h11M8 3l4 4-4 4" stroke="#2b2350" stroke-width="2"/>
                            </svg>
                        </a>
                    </div>
                    <script>
                        function exitApp() {
                            if (confirm("Exit StudyBuddy?")) {
                                window.location.href = "/?from=exit";
                            }
                        }
                    </script>
                </body>
                </html>
                """.formatted(Ui.style(), toast, Ui.nav("", "/login", "Log in"), Ui.scenery());
    }
}
