# Trackr — Java-first application tracker

Trackr is now a Java-first web application. The live preview is served by `java/TrackrServer.java` using Java 21's standard-library `com.sun.net.httpserver.HttpServer`; the browser client is static HTML/CSS/JavaScript served from `java/web/`. The React starter files remain in the repository history, but the active project runtime is Java.

## Run locally

From the project root:

```bash
PORT=3000 java java/TrackrServer.java
```

The server creates and maintains `java/data/applications.csv`. No Maven, Gradle, Spring Boot, database server, or external package is required.

## Java concepts demonstrated

The server domain uses `LocalDate` for deadlines and updates, `ChronoUnit` for 48-hour urgency and 10-day stale detection, `ArrayList` for the local collection, Streams for response-rate and filtered views, and `Comparator` for deadline and follow-up sorting. CSV persistence is handled with Java NIO, and JSON is generated for the browser API and export endpoint.

## Routes

- `GET /` — premium Trackr dashboard
- `GET /api/applications` — applications plus response-rate and alert metadata
- `POST /api/applications` — create an application with company, role, source, portal URL, deadline, and referral contact
- `PUT /api/applications/{id}` — update application status
- `GET /api/export.csv` — export a clean CSV summary
- `GET /api/export.json` — export JSON data
- `GET /health` — readiness endpoint

The website includes the approved product requirements: applications across portals, hackathons, referrals, and off-campus drives; Applied, OA Pending, Interview, Rejected, Offer, and Saved statuses; deadline alerts within 48 hours; stale follow-up alerts; search and filtering; analytics; export actions; a polished responsive UI; and a persistent light/dark mode preference.
