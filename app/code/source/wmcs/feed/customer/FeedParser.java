package wmcs.feed.customer;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Core logic for the customer feed: pipe-delimited rows in, a JSON document out.
 * Deliberately free of any webMethods import so it can be compiled and tested on its own.
 * The Integration Server Java service (ParseCustomerFeedService) wraps this class with IData.
 *
 * Row format: id|name|email|balance|status
 *   id      digits only
 *   name    not empty
 *   email   one @ with a dot in the domain
 *   balance decimal, may be negative
 *   status  ACTIVE, SUSPENDED or CLOSED
 */
public final class FeedParser {

    private FeedParser() { }

    public static final class Reject {
        public final int line;
        public final String raw;
        public final String reason;
        Reject(int line, String raw, String reason) { this.line = line; this.raw = raw; this.reason = reason; }
    }

    public static List<Reject> rejects = new ArrayList<Reject>();

    public static String parse(String content) {
        rejects = new ArrayList<Reject>();
        StringBuilder accepted = new StringBuilder();
        int acceptedCount = 0;
        String[] lines = content.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String raw = lines[i].replace("\r", "").trim();
            if (raw.isEmpty()) continue;
            int lineNo = i + 1;
            String[] f = raw.split("\\|", -1);
            String reason = validate(f);
            if (reason != null) { rejects.add(new Reject(lineNo, raw, reason)); continue; }
            if (acceptedCount > 0) accepted.append(',');
            accepted.append('{')
                .append("\"id\":").append(f[0].trim()).append(',')
                .append("\"name\":\"").append(esc(f[1].trim())).append("\",")
                .append("\"email\":\"").append(esc(f[2].trim())).append("\",")
                .append("\"balance\":").append(new BigDecimal(f[3].trim()).toPlainString()).append(',')
                .append("\"status\":\"").append(esc(f[4].trim().toUpperCase())).append("\"")
                .append('}');
            acceptedCount++;
        }
        StringBuilder rejected = new StringBuilder();
        for (int i = 0; i < rejects.size(); i++) {
            Reject r = rejects.get(i);
            if (i > 0) rejected.append(',');
            rejected.append('{')
                .append("\"line\":").append(r.line).append(',')
                .append("\"raw\":\"").append(esc(r.raw)).append("\",")
                .append("\"reason\":\"").append(esc(r.reason)).append("\"")
                .append('}');
        }
        return "{\"accepted\":[" + accepted + "],\"rejected\":[" + rejected + "],"
            + "\"counts\":{\"accepted\":" + acceptedCount + ",\"rejected\":" + rejects.size() + "}}";
    }

    private static String validate(String[] f) {
        if (f.length != 5) return "expected 5 fields, got " + f.length;
        if (!f[0].trim().matches("\\d+")) return "id is not numeric";
        if (f[1].trim().isEmpty()) return "name is empty";
        String email = f[2].trim();
        int at = email.indexOf('@');
        if (at <= 0 || email.indexOf('@', at + 1) >= 0) return "email has no single @";
        if (email.indexOf('.', at) < 0) return "email domain has no dot";
        try { new BigDecimal(f[3].trim()); } catch (RuntimeException e) { return "balance is not a decimal"; }
        String status = f[4].trim().toUpperCase();
        if (!status.equals("ACTIVE") && !status.equals("SUSPENDED") && !status.equals("CLOSED")) return "status is not ACTIVE, SUSPENDED or CLOSED";
        return null;
    }

    private static String esc(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c);
            }
        }
        return b.toString();
    }

    /** Self-test: java FeedParser.java <file> prints the JSON, or exits 1 on a broken self-check. */
    public static void main(String[] args) throws IOException {
        if (args.length == 0) { System.out.println("usage: FeedParser <feed-file>"); System.exit(2); }
        Path p = Paths.get(args[0]);
        String content = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
        String json = parse(content);
        System.out.println(json);
        if (args.length > 1) {
            String expected = new String(Files.readAllBytes(Paths.get(args[1])), StandardCharsets.UTF_8).trim();
            if (!expected.equals(json.trim())) { System.err.println("SELFTEST FAILED: output does not match " + args[1]); System.exit(1); }
            System.err.println("SELFTEST PASSED");
        }
    }
}
