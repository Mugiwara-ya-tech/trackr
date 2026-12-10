# 🎯 Trackr — Placement & Internship Application Tracker

![Java](https://img.shields.io/badge/Java-21-orange?style=for-the-badge&logo=openjdk)
![Frontend](https://img.shields.io/badge/Frontend-HTML%20%7C%20CSS%20%7C%20JS-blue?style=for-the-badge)
![Storage](https://img.shields.io/badge/Storage-CSV-green?style=for-the-badge)
![Status](https://img.shields.io/badge/Status-Active-brightgreen?style=for-the-badge)

**Trackr** is a lightweight, zero-dependency Java 21 application with both a **Command-Line Interface (CLI)** and a **local Web Dashboard** designed to help students organize, monitor, and analyze their placement and internship applications in one place.

---

## 📌 Problem Statement
Students applying to dozens of off-campus internships and placement drives often lose track of application statuses, upcoming deadlines, and stagnant applications across scattered spreadsheets and emails. **Trackr** centralizes application tracking with automated deadline reminders, stale-application detection, and instant analytics—backed by human-readable CSV storage.

---

## ✨ Key Features
* **Dual Interface (CLI + Web UI):** Manage applications directly from the terminal or launch a local web dashboard on `http://localhost:8080` powered by Java's built-in `HttpServer`.
* **CSV Data Persistence:** Automatically reads and writes records to `data/applications.csv` with no external database setup required.
* **Smart Alerts & Stale Checks:** Flags approaching deadlines and highlights applications that have had no status updates over an extended period.
* **Search & Multi-Criteria Filtering:** Quickly filter applications by company name, role, or current status (`Applied`, `Interview`, `Offer`, `Rejected`).
* **Application Analytics:** Displays summary metrics including total applications, stage-wise breakdown, and conversion rates.

---

## 🗂️ Project Structure

```text
trackr/
├── data/
│   └── applications.csv       # Persistent application records & sample data
├── docs/
│   └── screenshots/           # UI and terminal preview images
├── src/
│   ├── Main.java              # Application entry point
│   ├── model/
│   │   └── Application.java   # Core data model
│   ├── service/
│   │   └── TrackerService.java# Business logic, alerts, filtering & analytics
│   ├── storage/
│   │   └── FileHandler.java   # CSV read/write persistence layer
│   ├── ui/
│   │   └── ConsoleUI.java     # Interactive CLI menu
│   └── web/
│       └── WebServer.java     # Lightweight HTTP server for the web dashboard
├── web/
│   └── index.html             # Frontend dashboard UI
└── README.md
