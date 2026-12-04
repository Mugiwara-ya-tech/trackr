package com.trackr.service;

import com.trackr.model.Application;
import com.trackr.model.ApplicationStatus;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class ApplicationTracker {
    private final List<Application> applications = new ArrayList<>();

    public void add(Application application) {
        applications.add(application);
    }

    public List<Application> all() {
        return List.copyOf(applications);
    }

    public List<Application> byStatus(ApplicationStatus status) {
        return applications.stream()
                .filter(application -> application.status() == status)
                .sorted(Comparator.comparing(Application::deadline))
                .toList();
    }

    public List<Application> upcomingDeadlines(LocalDate today, long withinDays) {
        return applications.stream()
                .filter(application -> application.isDeadlineWithin(today, withinDays))
                .sorted(Comparator.comparing(Application::deadline))
                .toList();
    }

    public List<Application> staleApplications(LocalDate today, long staleAfterDays) {
        return applications.stream()
                .filter(application -> application.isStale(today, staleAfterDays))
                .sorted(Comparator.comparing(Application::lastUpdated))
                .toList();
    }

    public double responseRate() {
        if (applications.isEmpty()) return 0;
        long responses = applications.stream()
                .filter(application -> application.status() == ApplicationStatus.INTERVIEW
                        || application.status() == ApplicationStatus.REJECTED
                        || application.status() == ApplicationStatus.OFFER)
                .count();
        return (responses * 100.0) / applications.size();
    }

    public void exportCsv(Path output) throws IOException {
        List<String> rows = new ArrayList<>();
        rows.add("id,company,role,source,status,deadline,lastUpdated,referralStatus");
        applications.stream()
                .sorted(Comparator.comparing(Application::deadline))
                .map(this::toCsvRow)
                .forEach(rows::add);
        Files.write(output, rows);
    }

    public void exportJson(Path output) throws IOException {
        String json = applications.stream()
                .map(this::toJsonObject)
                .collect(Collectors.joining(",\n", "[\n", "\n]\n"));
        Files.writeString(output, json);
    }

    private String toCsvRow(Application application) {
        return String.join(",",
                String.valueOf(application.id()), quote(application.company()), quote(application.role()),
                quote(application.source()), application.status().name(), application.deadline().toString(),
                application.lastUpdated().toString(), quote(application.referralStatus()));
    }

    private String toJsonObject(Application application) {
        return "  {\"id\": " + application.id()
                + ", \"company\": \"" + json(application.company())
                + "\", \"role\": \"" + json(application.role())
                + "\", \"source\": \"" + json(application.source())
                + "\", \"status\": \"" + application.status().name()
                + "\", \"deadline\": \"" + application.deadline()
                + "\", \"lastUpdated\": \"" + application.lastUpdated()
                + "\", \"referralStatus\": \"" + json(application.referralStatus()) + "\"}";
    }

    private String quote(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private String json(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
