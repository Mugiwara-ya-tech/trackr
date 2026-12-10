import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class TrackrServer {
    private static final int PORT = Integer.parseInt(System.getenv().getOrDefault("PORT", "3000"));
    private static final Path PROJECT_DIRECTORY = locateProjectDirectory();
    private static final Path DATA_FILE = PROJECT_DIRECTORY.resolve("data").resolve("applications.csv");
    private static final Path WEB_ROOT = PROJECT_DIRECTORY.resolve("web");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final Tracker tracker = new Tracker(DATA_FILE);

    private static Path locateProjectDirectory() {
        Path workingDirectory = Path.of("").toAbsolutePath().normalize();
        for (Path candidate : List.of(workingDirectory, workingDirectory.resolve("java"))) {
            if (Files.isDirectory(candidate.resolve("web"))) return candidate;
        }
        throw new IllegalStateException("Could not find the Trackr web directory from " + workingDirectory);
    }

    public static void main(String[] args) throws Exception {
        tracker.load();
        tracker.save();
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", PORT), 0);
        server.createContext("/api/applications", TrackrServer::applications);
        server.createContext("/api/export.csv", exchange -> download(exchange, tracker.exportCsv(), "trackr-applications.csv", "text/csv"));
        server.createContext("/api/export.json", exchange -> download(exchange, tracker.exportJson(), "trackr-applications.json", "application/json"));
        server.createContext("/", TrackrServer::staticFile);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        System.out.println("Trackr Java server listening on http://0.0.0.0:" + PORT);
    }

    private static void applications(HttpExchange exchange) throws IOException {
        try {
            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();
            if ("GET".equals(method)) {
                send(exchange, 200, tracker.toJson(), "application/json");
                return;
            }
            if ("POST".equals(method)) {
                String body = readBody(exchange);
                Application application = new Application(
                        tracker.nextId(), value(body, "company", "Untitled"), value(body, "role", "Opportunity"),
                        value(body, "source", "Off-campus"), value(body, "portalUrl", ""), ApplicationStatus.APPLIED,
                        parseDate(value(body, "deadline", LocalDate.now().plusDays(14).toString())), LocalDate.now(), value(body, "referralStatus", "—")
                );
                tracker.add(application);
                tracker.save();
                send(exchange, 201, application.toJson(), "application/json");
                return;
            }
            if ("PUT".equals(method) && path.matches("/api/applications/\\d+")) {
                long id = Long.parseLong(path.substring(path.lastIndexOf('/') + 1));
                String status = value(readBody(exchange), "status", "APPLIED");
                Application updated = tracker.updateStatus(id, ApplicationStatus.from(status));
                if (updated == null) { send(exchange, 404, "{\"error\":\"Application not found\"}", "application/json"); return; }
                tracker.save();
                send(exchange, 200, updated.toJson(), "application/json");
                return;
            }
            send(exchange, 405, "{\"error\":\"Method not allowed\"}", "application/json");
        } catch (Exception exception) {
            send(exchange, 400, "{\"error\":\"" + json(exception.getMessage() == null ? "Invalid request" : exception.getMessage()) + "\"}", "application/json");
        }
    }

    private static void staticFile(HttpExchange exchange) throws IOException {
        String requested = exchange.getRequestURI().getPath();
        if (requested.equals("/health")) { send(exchange, 200, "ok", "text/plain"); return; }
        if (requested.equals("/")) requested = "/index.html";
        Path file = WEB_ROOT.resolve(requested.substring(1)).normalize();
        if (!file.startsWith(WEB_ROOT) || !Files.exists(file) || Files.isDirectory(file)) { send(exchange, 404, "Not found", "text/plain"); return; }
        String contentType = requested.endsWith(".css") ? "text/css" : requested.endsWith(".js") ? "text/javascript" : "text/html";
        byte[] bytes = Files.readAllBytes(file);
        exchange.getResponseHeaders().set("Content-Type", contentType + "; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-cache");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) { output.write(bytes); }
    }

    private static void download(HttpExchange exchange, String content, String filename, String contentType) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType + "; charset=utf-8");
        exchange.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"" + filename + "\"");
        send(exchange, 200, content, contentType);
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private static void send(HttpExchange exchange, int code, String body, String contentType) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType + "; charset=utf-8");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(code, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) { output.write(bytes); }
    }

    private static String value(String json, String key, String fallback) {
        Pattern pattern = Pattern.compile("\\\"" + Pattern.quote(key) + "\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"])*)\\\"", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(json);
        if (!matcher.find()) return fallback;
        return matcher.group(1).replace("\\\"", "\"").replace("\\\\", "\\");
    }

    private static LocalDate parseDate(String value) { try { return LocalDate.parse(value, DATE); } catch (Exception ignored) { return LocalDate.now().plusDays(14); } }
    private static String json(String value) { return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n"); }

    enum ApplicationStatus {
        APPLIED, OA_PENDING, INTERVIEW, REJECTED, OFFER, SAVED;
        static ApplicationStatus from(String value) {
            return switch (value.toUpperCase(Locale.ROOT).replace(' ', '_')) {
                case "OA_PENDING" -> OA_PENDING; case "INTERVIEW" -> INTERVIEW; case "REJECTED" -> REJECTED;
                case "OFFER" -> OFFER; case "SAVED" -> SAVED; default -> APPLIED;
            };
        }
    }

    record Application(long id, String company, String role, String source, String portalUrl,
                       ApplicationStatus status, LocalDate deadline, LocalDate lastUpdated, String referralStatus) {
        long daysUntil(LocalDate today) { return ChronoUnit.DAYS.between(today, deadline); }
        boolean dueWithin(LocalDate today, long days) { long remaining = daysUntil(today); return remaining >= 0 && remaining <= days; }
        boolean stale(LocalDate today) { return status != ApplicationStatus.REJECTED && status != ApplicationStatus.OFFER && ChronoUnit.DAYS.between(lastUpdated, today) >= 10; }
        Application withStatus(ApplicationStatus next) { return new Application(id, company, role, source, portalUrl, next, deadline, LocalDate.now(), referralStatus); }
        String toJson() { return "{\"id\":" + id + ",\"company\":\"" + json(company) + "\",\"role\":\"" + json(role) + "\",\"source\":\"" + json(source) + "\",\"portalUrl\":\"" + json(portalUrl) + "\",\"status\":\"" + status + "\",\"deadline\":\"" + deadline + "\",\"lastUpdated\":\"" + lastUpdated + "\",\"referralStatus\":\"" + json(referralStatus) + "\"}"; }
    }

    static final class Tracker {
        private final Path file;
        private final List<Application> applications = new ArrayList<>();
        private final AtomicLong ids = new AtomicLong(1);
        Tracker(Path file) { this.file = file; }
        long nextId() { return ids.getAndIncrement(); }
        void add(Application application) { applications.add(application); ids.updateAndGet(current -> Math.max(current, application.id() + 1)); }
        List<Application> all() { return List.copyOf(applications); }
        Application updateStatus(long id, ApplicationStatus status) { for (int i = 0; i < applications.size(); i++) if (applications.get(i).id() == id) { Application updated = applications.get(i).withStatus(status); applications.set(i, updated); return updated; } return null; }
        List<Application> upcoming(LocalDate today) { return applications.stream().filter(application -> application.dueWithin(today, 2)).sorted(Comparator.comparing(Application::deadline)).toList(); }
        List<Application> stale(LocalDate today) { return applications.stream().filter(application -> application.stale(today)).sorted(Comparator.comparing(Application::lastUpdated)).toList(); }
        double responseRate() { if (applications.isEmpty()) return 0; long responded = applications.stream().filter(a -> a.status() == ApplicationStatus.INTERVIEW || a.status() == ApplicationStatus.REJECTED || a.status() == ApplicationStatus.OFFER).count(); return Math.round((responded * 1000.0) / applications.size()) / 10.0; }
        String toJson() { LocalDate today = LocalDate.now(); String items = applications.stream().map(Application::toJson).collect(Collectors.joining(",")); return "{\"applications\":[" + items + "],\"meta\":{\"responseRate\":" + responseRate() + ",\"stale\":" + stale(today).size() + ",\"urgent\":" + upcoming(today).size() + "}}"; }
        String exportCsv() { String rows = applications.stream().sorted(Comparator.comparing(Application::deadline)).map(a -> String.join(",", String.valueOf(a.id()), csv(a.company()), csv(a.role()), csv(a.source()), csv(a.portalUrl()), a.status().toString(), a.deadline().toString(), a.lastUpdated().toString(), csv(a.referralStatus()))).collect(Collectors.joining("\n")); return "id,company,role,source,portalUrl,status,deadline,lastUpdated,referralStatus\n" + rows + "\n"; }
        String exportJson() { return applications.stream().map(Application::toJson).collect(Collectors.joining(",\n", "[\n", "\n]\n")); }
        void load() throws IOException {
            if (!Files.exists(file)) { seed(); save(); return; }
            for (String line : Files.readAllLines(file).stream().skip(1).toList()) {
                List<String> values = parseCsvLine(line);
                if (values.size() < 8) continue;
                boolean hasPortalUrl = values.size() >= 9;
                int statusIndex = hasPortalUrl ? 5 : 4;
                int deadlineIndex = hasPortalUrl ? 6 : 5;
                int updatedIndex = hasPortalUrl ? 7 : 6;
                int referralIndex = hasPortalUrl ? 8 : 7;
                add(new Application(Long.parseLong(values.get(0)), values.get(1), values.get(2), values.get(3), hasPortalUrl ? values.get(4) : "",
                        ApplicationStatus.from(values.get(statusIndex)), parseDate(values.get(deadlineIndex)), parseDate(values.get(updatedIndex)), values.get(referralIndex)));
            }
        }
        void save() throws IOException { Files.createDirectories(file.getParent()); Files.writeString(file, exportCsv()); }
        private void seed() { add(new Application(nextId(), "Atlassian", "Software Engineer Intern", "Referral", "https://atlassian.com", ApplicationStatus.INTERVIEW, LocalDate.now().plusDays(2), LocalDate.now().minusDays(3), "Priya S.")); add(new Application(nextId(), "Google", "STEP Intern — SWE", "Campus portal", "https://careers.google.com", ApplicationStatus.OA_PENDING, LocalDate.now(), LocalDate.now().minusDays(6), "—")); add(new Application(nextId(), "Razorpay", "Product Engineering Intern", "Off-campus", "https://razorpay.com/jobs", ApplicationStatus.APPLIED, LocalDate.now().plusDays(14), LocalDate.now().minusDays(13), "—")); add(new Application(nextId(), "Microsoft", "Explore Program", "Hackathon", "https://careers.microsoft.com", ApplicationStatus.APPLIED, LocalDate.now().plusDays(7), LocalDate.now().minusDays(15), "Arjun K.")); add(new Application(nextId(), "Zomato", "Backend Engineering Intern", "LinkedIn", "https://zomato.com/careers", ApplicationStatus.OFFER, LocalDate.now(), LocalDate.now().minusDays(4), "—")); add(new Application(nextId(), "Zepto", "SDE Intern", "Off-campus", "https://zepto.com/careers", ApplicationStatus.REJECTED, LocalDate.now().minusDays(5), LocalDate.now().minusDays(9), "—")); }
        private String csv(String value) { return "\"" + value.replace("\"", "\"\"") + "\""; }
        private List<String> parseCsvLine(String line) {
            List<String> values = new ArrayList<>();
            StringBuilder current = new StringBuilder();
            boolean quoted = false;
            for (int i = 0; i < line.length(); i++) {
                char character = line.charAt(i);
                if (character == '"') {
                    if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') { current.append('"'); i++; }
                    else quoted = !quoted;
                } else if (character == ',' && !quoted) { values.add(current.toString()); current.setLength(0); }
                else current.append(character);
            }
            values.add(current.toString());
            return values;
        }
    }
}
