package hacathon11;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fetches the latest news headlines from the Universiti Malaya website
 * (https://www.um.edu.my/news/indexnews.php) so the Update Board can show
 * real university announcements instead of manually typed ones.
 *
 * Uses plain HttpURLConnection and regex parsing - no external libraries.
 * Results are kept in PARALLEL PLAIN ARRAYS (no java.util collections),
 * honouring the project rule.
 */
public class UmNewsFetcher {

    private static final String NEWS_URL = "https://www.um.edu.my/news/indexnews.php";
    private static final String BASE_URL = "https://www.um.edu.my/news/";
    private static final int MAX_ITEMS = 12;

    // Parallel arrays filled by fetch() - title[i] / date[i] / link[i] belong together.
    private String[] titles = new String[MAX_ITEMS];
    private String[] dates = new String[MAX_ITEMS];
    private String[] links = new String[MAX_ITEMS];
    private int count = 0;
    private String error = "";

    /** Connects to the UM site and parses the news listing page. */
    public boolean fetch() {
        count = 0;
        error = "";
        String html;
        try {
            html = download(NEWS_URL);
        } catch (IOException e) {
            error = "Could not reach the Universiti Malaya website: " + e.getMessage();
            return false;
        }

        // Each headline looks like:
        // <h3 class="gdlr-core-blog-title ..."><a href="SLUG">TITLE</a></h3>
        Pattern headline = Pattern.compile(
                "<h3 class=\"gdlr-core-blog-title[^\"]*\"[^>]*><a href=\"([^\"]+)\">([^<]+)</a>");
        // Its date:
        // gdlr-core-blog-info-date"><i class="fa fa-calendar"></i>&nbsp;<a href="SLUG">DATE</a>
        Pattern dateP = Pattern.compile(
                "gdlr-core-blog-info-date\"><i class=\"fa fa-calendar\"></i>&nbsp;<a href=\"([^\"]+)\"[^>]*>([^<]+)</a>");

        Matcher hm = headline.matcher(html);
        String[] slugs = new String[MAX_ITEMS];
        while (hm.find() && count < MAX_ITEMS) {
            slugs[count] = hm.group(1);
            titles[count] = clean(hm.group(2));
            count++;
        }

        // Match each slug to its date (dates follow the same order as headlines).
        Matcher dm = dateP.matcher(html);
        int filled = 0;
        while (dm.find() && filled < count) {
            if (slugs[filled] != null && dm.group(1).equals(slugs[filled])) {
                dates[filled] = clean(dm.group(2));
                filled++;
            }
        }

        for (int i = 0; i < count; i++) {
            links[i] = BASE_URL + slugs[i];
            if (dates[i] == null) {
                dates[i] = "";
            }
        }
        if (count == 0) {
            error = "Reached the university website but found no headlines to import.";
            return false;
        }
        return true;
    }

    public int getCount()   { return count; }
    public String[] getTitles() { return titles; }
    public String[] getDates()  { return dates; }
    public String[] getLinks()  { return links; }
    public String getError()    { return error; }

    private static String clean(String s) {
        return s.replace("&rsquo;", "'").replace("&nbsp;", " ")
                .replace("&amp;", "&").replace("&mdash;", "-")
                .replace("&ldquo;", "\"").replace("&rdquo;", "\"")
                .replaceAll("\\s+", " ").trim();
    }

    private static String download(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(15000);
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (StudyBuddy student app)");
        int code = conn.getResponseCode();
        if (code != 200) {
            throw new IOException("HTTP " + code);
        }
        InputStream in = conn.getInputStream();
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] raw = new byte[8192];
        int n;
        while ((n = in.read(raw)) > 0) {
            buf.write(raw, 0, n);
        }
        in.close();
        return new String(buf.toByteArray(), StandardCharsets.UTF_8);
    }
}
