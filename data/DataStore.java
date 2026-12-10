package data;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Saves and reads plain text data in data/store.txt.
// Every record is one line, so schedules, trackers and logins
// can all be stored here with a prefix, e.g. "LOGIN | 12345678 | ...".
// Plain arrays only - no java.util collections.
public class DataStore {

    private static final String FILE_PATH = "data" + File.separator + "store.txt";
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // Appends one line to the txt file (creates it if missing).
    public static void save(String record) {
        try {
            File dir = new File("data");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            try (BufferedWriter bw = new BufferedWriter(new FileWriter(FILE_PATH, true))) {
                bw.write(record + " | " + LocalDateTime.now().format(TIME));
                bw.newLine();
            }
        } catch (IOException e) {
            System.out.println("Could not save data: " + e.getMessage());
        }
    }

    // Reads every saved line into a plain array (empty array if the
    // file doesn't exist yet). Caller can use .length as the counter.
    public static String[] loadAll() {
        File f = new File(FILE_PATH);
        if (!f.exists()) {
            return new String[0];
        }
        String[] lines = new String[16];
        int count = 0;
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (count == lines.length) {
                    String[] bigger = new String[lines.length * 2];
                    for (int i = 0; i < lines.length; i++) {
                        bigger[i] = lines[i];
                    }
                    lines = bigger;
                }
                lines[count++] = line;
            }
        } catch (IOException e) {
            System.out.println("Could not read data: " + e.getMessage());
        }
        String[] exact = new String[count];
        for (int i = 0; i < count; i++) {
            exact[i] = lines[i];
        }
        return exact;
    }

    // Returns only the lines starting with the given prefix,
    // e.g. loadByType("LOGIN"), in a plain array.
    public static String[] loadByType(String prefix) {
        String[] all = loadAll();
        String[] matched = new String[all.length];
        int count = 0;
        for (int i = 0; i < all.length; i++) {
            if (all[i].startsWith(prefix)) {
                matched[count++] = all[i];
            }
        }
        String[] exact = new String[count];
        for (int i = 0; i < count; i++) {
            exact[i] = matched[i];
        }
        return exact;
    }
}
