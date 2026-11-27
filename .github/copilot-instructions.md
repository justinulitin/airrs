# Project: AIRRS – "I Am Jane Doe" Anonymous Incident Reporting and Response System
Course: OOP 101, Batangas State University. Team U.T.I. Repo: airrs.

## Stack (do not change without asking)
- Java 21 (LTS), Spring Boot 3 (Maven), Spring Web, Thymeleaf, Validation.
- NO database server. Data lives in in-memory collections (ArrayList, HashMap, one 2D array)
  and is saved to a JSON file (data/airrs-data.json) so it survives restarts.
- Plain HTML + one CSS file + minimal vanilla JS. No front-end frameworks.
- Package root: com.airrs

## Purpose of the code (graded on OOP)
Hand-written domain classes are the star of this project. Spring is only the delivery layer.
Keep controllers thin. All logic lives in model/service classes.
Every OOP concept must be there because the problem needs it, and every class needs a short
Javadoc comment explaining WHY it exists. Use meaningful names and comments. Code must be
simple enough for second-semester students to explain.

## Required OOP design
- Abstraction: abstract classes User and Report; interfaces ThreatClassifier and Summarizer.
- Inheritance: User -> Authority, Admin. Report -> IncidentReport, HazardReport.
- Polymorphism: each Report subclass overrides getBaseScore(); RuleBasedClassifier and
  TemplateSummarizer are swappable via their interfaces.
- Encapsulation: private fields, constructors, validated setters/methods. Only a SHA-256 hash of
  the tracking code is stored. No getter ever exposes identity data. Passwords are BCrypt-hashed.
- Exception handling: custom exceptions InvalidReportException, ReportNotFoundException,
  UnauthorizedAccessException. Handle storage errors with a clear fallback.
- Collections: ArrayList for reports, HashMap for lookup by code hash and for grouping by
  place+category, 2D int array for the place x category hotspot matrix.

## Privacy rules (never break)
- Reporters never log in. Never store IP, email, name, user-agent, or cookies that identify a person.
- Tracking code is shown ONCE after submission, then only its hash exists.
- PrivacyFilter masks names and phone numbers in all public text.
- Anonymous session (random token in HttpSession) is used only to limit one "Heard" and one flag per report.
- No AI or external API is used anywhere. Pattern summaries come from TemplateSummarizer (plain text templates).

## Domain facts
- Threat levels: 1 Low (concern or hazard), 2 Medium (repeated/persistent harassment, stalking),
  3 High (assault, threats, ongoing danger). Each level comes with a human-readable explanation
  of WHY, and Authority can override it.
- Status flow: RECEIVED, UNDER_REVIEW, ACTION_TAKEN, RESOLVED, DISMISSED.
- Recurrence: same place + same category, 3 or more reports within 30 days = cluster -> Recurrence Alert.
- Emergency contacts (always visible): 911, PNP hotline 177, Aleng Pulis 0919 777 7377.
- Locations come from a predefined list of campus and barangay areas (no GPS).
- This app is NOT an emergency service. A visible banner must say so.

## Style
- Small commits-sized changes. After every task, say which files you created or changed.
- Never delete or rewrite files outside the current phase.
- Responsive: every page must work at 360px (mobile) and 1280px (desktop).