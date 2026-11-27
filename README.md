# AIRRS – "I Am Jane Doe"

## Description

AIRRS (Anonymous Incident Reporting and Response System) is a Java and Spring Boot project for OOP 101 at Batangas State University. It provides anonymous incident and hazard reporting, public safety information, and staff workflows for reviewing reports.

## Problem

People may need a low-barrier way to report safety concerns without creating a reporter account or disclosing identity details. Authorities also need a simple way to review concerns by area, see recurring patterns, and provide progress updates. AIRRS demonstrates these workflows as a classroom prototype; it is not an official reporting channel or emergency service.

## Objectives

- Accept anonymous incident and hazard reports with privacy filtering and a one-time tracking code.
- Give reporters a public feed and a private way to check report status.
- Help staff review reports, manage flags, update status, and identify recurring reports by place and category.
- Present optional safety guidance and support contacts in a responsive interface.
- Demonstrate object-oriented design using hand-written Java domain and service classes.

## Target Users

- **Reporters:** members of the campus or community who want to submit or track an anonymous report, browse the feed, or read safety information.
- **Authorities:** authorized campus or barangay responders who review reports routed to their jurisdiction.
- **Administrators:** staff who review flagged content and manage Authority accounts.

## Features

- Anonymous incident and hazard reporting with privacy filtering and one-time tracking codes.
- Community Safety Feed with threat explanations, filters, and per-session Heard/Flag actions.
- Tracking page with status history, authority notes, and emergency contacts.
- Persistent recurrence alerts for repeated incidents in the same place and category.
- Authority review with jurisdiction routing, status updates, threat overrides, and public notes.
- Admin review of flagged-only reports and comments, with moderation audit history and removal decisions.
- Admin management of Authority accounts, including account enable/disable controls.
- Public Safety Hub sections with JSON-backed safety options, post-incident information, rights summary, and myths/facts.
- Predefined campus and barangay locations; no GPS collection.
- Fictional presentation reports and staff accounts are seeded only when the JSON data store is empty.

### Presentation flow (about 7–9 minutes)

1. Browse the Home feed and filters, then submit an incident and view its one-time tracking code.
2. Use Heard/Flag and show the one-per-session behavior; track a report and show a status update.
3. Sign in as an Authority, open the recurrence alert and report, then add a note or update status.
4. Sign in as Admin, review a flagged report, and show the Authority account list.
5. Open each Safety Hub section and finish at the emergency contacts.

## Technologies

- Java 21 (LTS)
- Spring Boot 3
- Maven
- Spring Web, Thymeleaf, Validation
- Jackson for JSON persistence and static Safety Hub content
- Plain HTML, one CSS file, and minimal vanilla JavaScript
- JUnit 5 and Spring Boot Test

## Team and Roles

Team U.T.I.

- Vince Loren C. Gahiran
- Leneth M. Mondragon
- Justin B. Ulitin

## OOP Concepts

- **Abstraction:** `User` and `Report` define shared state and behavior; `ThreatClassifier` and `Summarizer` define replaceable service contracts.
- **Inheritance:** `Authority` and `Admin` extend `User`; `IncidentReport` and `HazardReport` extend `Report`.
- **Polymorphism:** report types override `getBaseScore()`. `RuleBasedClassifier` and `TemplateSummarizer` implement their respective interfaces.
- **Encapsulation:** domain fields are private and changed through validated methods. The tracking code is never stored, only its SHA-256 hash; staff passwords are BCrypt-hashed.
- **Composition and collections:** repositories coordinate report, user, comment, alert, and moderation data. `PatternAnalyzer` groups reports and builds hotspot counts; `SafetyTipCatalog` loads `SafetyTip` objects from JSON.
- **Exception handling:** `InvalidReportException`, `ReportNotFoundException`, and `UnauthorizedAccessException` represent expected domain failures. Storage errors are surfaced with a clear message; corrupt or missing startup data falls back to an empty store with a warning.
- **Separation of concerns:** Spring MVC controllers deliver pages and bind forms; domain and service classes own application rules.

## How to Run

### Requirements

Install Java 21 and Maven 3.9 or later. Set `JAVA_HOME` and `PATH` to the Java 21 installation.

### Start the application

From the project root:

```shell
mvn spring-boot:run
```

Open [http://localhost:8080](http://localhost:8080). On an empty local data store, the application creates fictional demo reports and staff accounts. It stores data in `data/airrs-data.json`.
The seeded data includes one three-report recurrence alert and an intentional two-report near-miss that does not trigger an alert.

### Demo accounts

These fixed credentials are **for local classroom demonstrations only**. Do not use them in a deployed or shared environment. Passwords are BCrypt-hashed in the data file.

| Role | Username | Password |
| --- | --- | --- |
| Authority — Campus Security | `demo-campus` | `CampusDemo2026!` |
| Authority — Barangay VAW Desk | `demo-barangay` | `BarangayDemo2026!` |
| Admin | `demo-admin` | `AdminDemo2026!` |

### Reset demo data

To delete the local JSON data file and reseed the fictional presentation data:

```shell
mvn spring-boot:run -Dspring-boot.run.arguments=--reset-demo
```

**This deletes all locally persisted reports, accounts, comments, alerts, and moderation decisions** before reseeding. Use only with demonstration data; do not run it if the file contains data you need to keep.

## Screenshots

The capture checklist is in [`screenshots/README.md`](screenshots/README.md). Use only fictional demo data and do not include a live tracking code or credentials in screenshots.

## Limitations

- AIRRS is a classroom prototype, not an emergency service or official PNP/barangay intake system.
- Reports, accounts, flags, and alerts use a local JSON file and in-memory collections; this is not designed for concurrent multi-server use or production-scale retention.
- The threat classifier is a small rule-based demonstration, not a professional risk assessment. Jurisdiction routing is simulated.
- There is no live integration with PNP, barangay desks, campus security systems, or external services.
- The system deliberately uses named locations instead of GPS. It does not support report attachments or a complete public comment workflow.
- Demo users, passwords, and reports are fictional presentation material. Replace the demo credentials and use an appropriate secure deployment design before any real-world use.
- Safety Hub material is general information, not legal or medical advice.

## Future Improvements

- Integrate with real PNP and barangay response channels through approved, secure interfaces.
- Evaluate an opt-in location feature with clear consent, data minimization, and a privacy review; GPS is not collected in this version.
- Develop a mobile application with accessible offline support and secure status notifications.
- Replace the single-file store with an appropriately secured and backed-up persistence service if the project moves beyond a classroom prototype.
- Review safety content with qualified local support organizations and legal professionals.

## Contributors

- Vince Loren C. Gahiran
- Leneth M. Mondragon
- Justin B. Ulitin
