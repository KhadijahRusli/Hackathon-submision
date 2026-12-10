package ui;

// Shared look & feel for all StudyBuddy pages.
// Every page calls style() + nav(...) + scenery() so the
// StudyBuddy logo and design are consistent site-wide.
public class Ui {

    public static String style() {
        return """
                * { box-sizing: border-box; }
                body {
                    margin: 0;
                    font-family: "Segoe UI", Arial, sans-serif;
                    color: #fff;
                    min-height: 100vh;
                    display: flex;
                    flex-direction: column;
                    position: relative;
                    overflow-x: hidden;
                    background: linear-gradient(165deg, #241a4f 0%, #4b2a8f 38%, #8d4494 60%, #d96f4b 80%, #f7b267 100%);
                    background-attachment: fixed;
                }
                .navbar {
                    display: flex;
                    align-items: center;
                    padding: 26px 56px;
                    position: relative;
                    z-index: 5;
                }
                .logo {
                    display: flex;
                    align-items: center;
                    gap: 12px;
                    font-size: 24px;
                    font-weight: 700;
                    letter-spacing: 0.5px;
                    color: #fff;
                    text-decoration: none;
                }
                .logo svg { display: block; }
                .navlinks {
                    margin-left: auto;
                    display: flex;
                    gap: 46px;
                }
                .navlinks a {
                    color: #ede4ff;
                    text-decoration: none;
                    font-size: 16px;
                    transition: color 0.15s ease;
                }
                .navlinks a:hover { color: #fff; }
                .navlinks a.active { color: #fff; font-weight: 600; }
                .btn-outline {
                    margin-left: 60px;
                    padding: 11px 36px;
                    border: 1.5px solid rgba(255,255,255,0.85);
                    background: transparent;
                    color: #fff;
                    font-size: 16px;
                    cursor: pointer;
                    text-decoration: none;
                    transition: background 0.15s ease;
                }
                .btn-outline:hover { background: rgba(255,255,255,0.14); }
                .hero {
                    flex: 1;
                    display: flex;
                    flex-direction: column;
                    justify-content: center;
                    padding: 20px 56px 140px;
                    max-width: 820px;
                    position: relative;
                    z-index: 5;
                }
                .kicker {
                    display: flex;
                    align-items: center;
                    gap: 14px;
                    color: #d3bfff;
                    font-size: 17px;
                }
                .display {
                    font-family: Georgia, "Times New Roman", serif;
                    font-size: clamp(64px, 9vw, 124px);
                    line-height: 0.95;
                    margin: 24px 0 18px;
                    color: #fff;
                }
                .lede {
                    color: #f3ecff;
                    font-size: 15.5px;
                    line-height: 1.65;
                    max-width: 430px;
                }
                .btn-cta {
                    display: inline-flex;
                    align-items: center;
                    gap: 14px;
                    background: #fff;
                    color: #2b2350;
                    font-size: 16px;
                    font-weight: 600;
                    padding: 15px 36px;
                    margin-top: 40px;
                    width: max-content;
                    text-decoration: none;
                    transition: transform 0.15s ease;
                }
                .btn-cta:hover { transform: translateX(3px); }
                .panel {
                    position: relative;
                    z-index: 5;
                    background: rgba(255,255,255,0.08);
                    border: 1px solid rgba(255,255,255,0.25);
                    border-radius: 4px;
                    backdrop-filter: blur(6px);
                    box-shadow: 0 20px 60px rgba(20,10,50,0.35);
                }
                .menu {
                    display: flex;
                    flex-direction: column;
                    gap: 12px;
                    min-width: 320px;
                }
                .menu a {
                    display: block;
                    padding: 14px 22px;
                    color: #f3ecff;
                    text-decoration: none;
                    font-size: 16.5px;
                    font-weight: 600;
                    background: rgba(255,255,255,0.10);
                    border: 1px solid rgba(255,255,255,0.18);
                    transition: background 0.15s ease;
                }
                .menu a:hover { background: rgba(255,255,255,0.24); color: #fff; }
                .menu a.exit:hover { background: rgba(198,40,40,0.75); border-color: transparent; }
                input {
                    font-size: 18px;
                    padding: 13px;
                    width: 240px;
                    text-align: center;
                    letter-spacing: 3px;
                    background: rgba(255,255,255,0.92);
                    border: none;
                    border-radius: 3px;
                    color: #2b2350;
                }
                input:focus { outline: 2px solid #f7b267; }
                .btn-white {
                    background: #fff;
                    color: #2b2350;
                    font-size: 15px;
                    font-weight: 600;
                    padding: 12px 30px;
                    border: none;
                    cursor: pointer;
                    text-decoration: none;
                }
                .btn-ghost {
                    background: transparent;
                    color: #fff;
                    font-size: 15px;
                    padding: 12px 30px;
                    border: 1.5px solid rgba(255,255,255,0.8);
                    cursor: pointer;
                    text-decoration: none;
                }
                .ok  { color: #b9f6ca; font-weight: bold; }
                .err { color: #ffcdd2; font-weight: bold; }
                .scenery {
                    position: fixed;
                    bottom: 0;
                    left: 0;
                    width: 100%;
                    height: 68vh;
                    z-index: 1;
                    pointer-events: none;
                }
                #toast {
                    position: fixed;
                    top: 30px;
                    left: 50%;
                    transform: translateX(-50%);
                    background: #2b2350;
                    color: #fff;
                    padding: 14px 28px;
                    border-radius: 10px;
                    font-size: 16px;
                    box-shadow: 0 8px 24px rgba(0,0,0,0.35);
                    z-index: 999;
                }
                """;
    }

    // Navbar with the StudyBuddy logo - used on every page.
    // active: which link is highlighted ("", "study", "schedule", "update", "trackers")
    public static String nav(String active, String actionHref, String actionLabel) {
        return """
                <div class="navbar">
                    <a class="logo" href="/">
                        <svg width="26" height="26" viewBox="0 0 26 26" fill="none">
                            <path d="M2 21 L13 3 L24 21 H17.5 L13 12.5 L8.5 21 Z" fill="#f7b267"/>
                            <path d="M6.5 21 H12 V16 H9.5 Z" fill="#fff" opacity="0.9"/>
                        </svg>
                        StudyBuddy
                    </a>
                    <div class="navlinks">
                        %s
                        %s
                        %s
                    </div>
                    <a class="btn-outline" href="%s">%s</a>
                </div>
                """.formatted(
                navLink("/schedule", "Schedule", active),
                navLink("/update", "Update", active),
                navLink("/trackers", "Trackers", active),
                actionHref, actionLabel);
    }

    private static String navLink(String path, String label, String active) {
        String cls = path.equals(active) ? " class=\"active\"" : "";
        return "<a href=\"" + path + "\"" + cls + ">" + label + "</a>";
    }

    // Dusk mountain scenery drawn across the bottom of every page.
    public static String scenery() {
        return """
                <svg class="scenery" viewBox="0 0 1440 560" preserveAspectRatio="xMidYMax slice">
                    <circle cx="1010" cy="150" r="130" fill="url(#sun)"/>
                    <defs>
                        <radialGradient id="sun">
                            <stop offset="0%" stop-color="#ffd9a0" stop-opacity="0.95"/>
                            <stop offset="100%" stop-color="#ffd9a0" stop-opacity="0"/>
                        </radialGradient>
                    </defs>
                    <polygon points="0,340 260,180 470,320 640,240 820,360 1020,260 1240,380 1440,300 1440,560 0,560"
                             fill="#5a3a8c" opacity="0.85"/>
                    <polygon points="0,430 200,300 430,420 680,330 900,440 1150,350 1440,450 1440,560 0,560"
                             fill="#3c2a6e"/>
                    <polygon points="0,510 260,420 520,500 820,430 1120,510 1440,450 1440,560 0,560"
                             fill="#241a4f"/>
                    <rect x="0" y="528" width="1440" height="32" fill="#1a1238"/>
                </svg>
                """;
    }
}
