package home;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class Farewell {

    // Shown for a few seconds after the user clicks Exit, then the page
    // automatically returns to the main page with the welcome-back toast.
    public static void handle(HttpExchange exchange) throws IOException {
        String body = """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="utf-8">
                    <title>StudyBuddy - Thank You</title>
                    <meta http-equiv="refresh" content="6;url=/?from=exit">
                    <style>
                        body {
                            margin: 0;
                            font-family: "Segoe UI", Arial, sans-serif;
                            background: linear-gradient(135deg, #667eea, #764ba2);
                            height: 100vh;
                            display: flex;
                            align-items: center;
                            justify-content: center;
                            overflow: hidden;
                        }
                        .card {
                            background: rgba(255,255,255,0.95);
                            border-radius: 24px;
                            padding: 50px 70px;
                            text-align: center;
                            box-shadow: 0 20px 50px rgba(0,0,0,0.3);
                            animation: pop-in 0.7s ease-out;
                        }
                        @keyframes pop-in {
                            0%   { transform: scale(0.6); opacity: 0; }
                            70%  { transform: scale(1.06); }
                            100% { transform: scale(1); opacity: 1; }
                        }

                        /* animated graduate: emoji student + bouncing tassel cap */
                        .student {
                            font-size: 90px;
                            display: inline-block;
                            animation: wave 1.6s ease-in-out infinite;
                        }
                        .cap {
                            font-size: 70px;
                            display: inline-block;
                            margin-left: -18px;
                            transform-origin: bottom left;
                            animation: cap-bounce 1.6s ease-in-out infinite;
                        }
                        @keyframes wave {
                            0%, 100% { transform: rotate(0deg); }
                            50%      { transform: rotate(-8deg); }
                        }
                        @keyframes cap-bounce {
                            0%, 100% { transform: translateY(0) rotate(0deg); }
                            50%      { transform: translateY(-14px) rotate(12deg); }
                        }

                        /* interactive gradient headline */
                        h1 {
                            font-size: 40px;
                            margin: 18px 0 8px;
                            background: linear-gradient(90deg, #667eea, #c62828, #2e7d32, #667eea);
                            background-size: 300% 100%;
                            -webkit-background-clip: text;
                            background-clip: text;
                            color: transparent;
                            animation: shine 4s linear infinite;
                        }
                        @keyframes shine {
                            to { background-position: 300% 0; }
                        }

                        /* typewriter supportive message */
                        .msg {
                            font-size: 19px;
                            color: #444;
                            white-space: nowrap;
                            overflow: hidden;
                            border-right: 3px solid #667eea;
                            width: 0;
                            max-width: 100%;
                            margin: 20px auto 0;
                            animation: typing 3s steps(38) 0.5s forwards, caret 0.8s step-end infinite;
                        }
                        @keyframes typing {
                            to { width: 100%; }
                        }
                        @keyframes caret {
                            50% { border-color: transparent; }
                        }

                        /* floating decorative shapes */
                        .shape {
                            position: fixed;
                            opacity: 0.6;
                            animation: float 5s ease-in-out infinite;
                            z-index: -1;
                        }
                        .circle { width: 60px; height: 60px; border-radius: 50%; background: #ffd54f; }
                        .square { width: 50px; height: 50px; background: #81c784; border-radius: 10px; }
                        .triangle {
                            width: 0; height: 0;
                            border-left: 30px solid transparent;
                            border-right: 30px solid transparent;
                            border-bottom: 52px solid #ff8a65;
                        }
                        @keyframes float {
                            0%, 100% { transform: translateY(0) rotate(0deg); }
                            50%      { transform: translateY(-40px) rotate(20deg); }
                        }

                        .back {
                            margin-top: 28px;
                            color: #888;
                            font-size: 14px;
                        }
                        .back a {
                            color: #4b3f9e;
                            font-weight: bold;
                            text-decoration: none;
                        }
                    </style>
                </head>
                <body>
                    <div class="shape circle"  style="top: 15%; left: 12%; animation-delay: 0s;"></div>
                    <div class="shape square"  style="top: 70%; left: 18%; animation-delay: 1.2s;"></div>
                    <div class="shape triangle" style="top: 20%; right: 14%; animation-delay: 0.6s;"></div>
                    <div class="shape circle"  style="top: 75%; right: 20%; animation-delay: 1.8s; width: 40px; height: 40px; background: #4fc3f7;"></div>

                    <div class="card">
                        <span class="student">🧑‍🎓</span><span class="cap">🎓</span>
                        <h1>Thank You for Using StudyBuddy!</h1>
                        <p class="msg">Every study session makes you stronger. See you soon!</p>
                        <p class="back">Taking you back to the main page... <a href="/?from=exit">Go now</a></p>
                    </div>
                </body>
                </html>
                """;

        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
