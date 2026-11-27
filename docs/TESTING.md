# AIRRS Manual Test Plan

Run the application with `mvn spring-boot:run` and use the fictional demo accounts in the README. Use fictional descriptions only. The Result column is intentionally left for the presenter to record the observed outcome.

| ID | Flow / page | Input or action | Expected result | Result |
| --- | --- | --- | --- | --- |
| M01 | Home feed (`/`) | Open the home page with seeded data. | Feed shows fictional reports, places, time, threat labels, explanations, Heard, and Flag controls. | Not manually run |
| M02 | Incident reporting (`/report`) | Submit a fictional incident description of at least 20 characters and select a category/place. | Report is saved, appears on Home, and redirects to a one-time tracking code page. | Not manually run |
| M03 | Hazard reporting (`/report`) | Submit a fictional hazard with a valid hazard type and place. | Hazard is saved and appears in the feed with a level and explanation. | Not manually run |
| M04 | Report validation (`/report`) | Submit a description shorter than 20 characters. | Form stays open, shows a friendly validation message, and retains entered text. | Not manually run |
| M05 | One-time code (`/report/success`) | Copy the code, refresh the success page, then open Track. | Code is initially visible; refresh does not reveal it again; warning says it cannot be recovered. | Not manually run |
| M06 | Tracking (`/track`) | Look up a newly created report with its code. | Status stepper, threat explanation, public notes, and hotline card display. | Not manually run |
| M07 | Invalid tracking (`/track`) | Submit a random code, then make 10 attempts in 10 minutes in the same session. | Invalid code gives a generic not-found message; rate limit then asks the user to wait. | Not manually run |
| M08 | Heard/Flag (`/`) | Click Heard twice and flag a post twice in the same browser session. | First action is accepted; repeated action gets a friendly already-used message. | Not manually run |
| M09 | Recurrence (`/authority/dashboard`) | Review the seeded recurrence alert and the two-report near-miss. | One alert exists for three matching reports; the two-report place/category pair has no alert. | Not manually run |
| M10 | Authority sign-in (`/login`) | Sign in as `demo-campus` / `CampusDemo2026!`. | Campus Authority dashboard opens and shows only reports routed to its jurisdiction. | Not manually run |
| M11 | Authority review (`/authority/reports/{id}`) | Change a report status, override its threat level with a reason, and add a public note. | Dashboard reflects updates; tracking page shows the status and public note. | Not manually run |
| M12 | Role separation (`/admin/flagged`) | While signed in as `demo-campus`, open an Admin page. | Request is denied with a friendly 403 page and emergency banner. | Not manually run |
| M13 | Admin moderation (`/admin/flagged`) | Flag a report as a reader, then sign in as `demo-admin` / `AdminDemo2026!`; keep one flagged post and remove another with a reason. | Queue contains flagged content only; keep clears active flags; removal removes it from feed and tracking shows Dismissed. | Not manually run |
| M14 | Authority accounts (`/admin/accounts`) | Create a fictional Authority account, sign in with it, disable it, and try signing in again. | Account is stored with a BCrypt hash; duplicate usernames are rejected; disabled account cannot sign in. | Not manually run |
| M15 | Safety Hub (`/safety-hub`) | Open Tips, After an Incident, Your Rights, and Myths and Facts. | All four sections load JSON-backed content, include support contacts, and offer Back to Home without login. | Not manually run |
| M16 | 404 page | Open a nonexistent URL. | Friendly not-found content renders with the emergency banner and a Home link; no exception details appear. | Not manually run |
| M17 | 403 page | Repeat M12. | Friendly access-denied content renders with the emergency banner and a Home link. | Not manually run |
| M18 | 500 page (`/error`) | Open `/error` directly in the local demo. | Generic server-error content renders with the emergency banner; no stack trace or report data is displayed. | Not manually run |
| M19 | Persistence/privacy | Submit a fictional report, restart the app, and inspect `data/airrs-data.json`. | Report persists; raw tracking code, IP address, reporter identity, and plaintext staff passwords are absent. | Not manually run |
| M20 | Responsive layout | At 360px and 1280px, inspect `/`, `/report`, `/report/success`, `/track`, `/track/result`, `/safety-hub`, all four Safety Hub section routes, `/login`, `/authority/dashboard`, `/authority/reports/{id}`, `/admin/flagged`, `/admin/accounts`, and error pages. | No horizontal overflow; content remains readable; controls have at least 44px tap targets; shared emergency banner is visible. | Not manually run |

## Automated checks

Run `mvn test` from the project root. The automated suite covers domain rules, persistence, form/controller routes, access control, recurrence, demo seeding/reset, and Safety Hub content. Manual checks above are still needed for browser layout and presentation walkthrough timing.
