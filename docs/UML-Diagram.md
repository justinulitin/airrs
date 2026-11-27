# AIRRS Domain Model UML

```mermaid
classDiagram
    class ReportType {
        <<enumeration>>
        INCIDENT
        HAZARD
    }
    class ThreatLevel {
        <<enumeration>>
        LOW
        MEDIUM
        HIGH
        +getValue() int
        +getLabel() String
    }
    class Status {
        <<enumeration>>
        RECEIVED
        UNDER_REVIEW
        ACTION_TAKEN
        RESOLVED
        DISMISSED
        +getLabel() String
    }
    class Role {
        <<enumeration>>
        AUTHORITY
        ADMIN
    }
    class ModerationAction {
        <<enumeration>>
        KEPT
        REMOVED
    }
    class ModeratedContentType {
        <<enumeration>>
        REPORT
        COMMENT
    }
    class IncidentCategory {
        <<enumeration>>
        HARASSMENT
        STALKING
        ASSAULT
        THREAT
        OTHER
    }
    class HazardType {
        <<enumeration>>
        UNLIT_PATH
        UNMONITORED_AREA
        BROKEN_FACILITY
        OTHER
    }
    class SafetyTipSection {
        <<enumeration>>
        TIPS
        AFTER_INCIDENT
        YOUR_RIGHTS
        MYTHS_FACTS
    }

    class User {
        <<abstract>>
        -userId String
        -username String
        -passwordHash String
        -role Role
        -loggedIn boolean
        +login(rawPassword) boolean
        +logout() void
        +hasPermission(action)* boolean
    }
    class Authority {
        -agency String
        -jurisdiction String
        +reviewReport(report) void
        +updateStatus(report, status) void
        +overrideThreatLevel(report, level, reason) void
        +addPublicNote(report, note) void
    }
    class Admin {
        +reviewFlaggedPost(report) PublicReportView
        +reviewFlaggedComment(comment) String
        +removePost(report) void
        +removePost(comment) void
        +keepPost(report) void
        +keepPost(comment) void
        +createAuthorityAccount(...) Authority
    }
    class Report {
        <<abstract>>
        -reportId String
        -codeHash String
        -description String
        -place String
        -createdAt LocalDateTime
        -status Status
        -threatLevel ThreatLevel
        -threatExplanation List
        -publicNotes List~PublicNote~
        -corroborations int
        -flagCount int
        -removed boolean
        -corroboratedSessionHashes Set
        -flaggedSessionHashes Set
        +getBaseScore()* int
        +addCorroboration(sessionToken) void
        +flag(sessionToken) void
        +getPublicView() PublicReportView
    }
    class IncidentReport {
        -category IncidentCategory
        -offenderNotes String
        +getBaseScore() int
        +getOffenderNotes(authority) String
    }
    class HazardReport {
        -hazardType HazardType
        +getBaseScore() int
    }
    class PublicReportView {
        <<record>>
        +reportId String
        +reportType ReportType
        +category String
        +description String
        +place String
        +status Status
        +threatLevel ThreatLevel
        +corroborations int
        +flagCount int
        +removed boolean
    }
    class AuthorityReportView {
        <<record>>
        +reportId String
        +reportType ReportType
        +category String
        +description String
        +place String
        +status Status
        +threatLevel ThreatLevel
        +corroborations int
        +flagCount int
        +recurrenceCount int
        +offenderNotes String
    }
    class PublicNote {
        <<record>>
        +text String
        +createdAt LocalDateTime
    }
    class FlaggedPostView {
        <<record>>
        +targetId String
        +targetType ModeratedContentType
        +category String
        +text String
        +place String
        +createdAt LocalDateTime
        +flagCount int
    }
    class ModerationDecision {
        <<record>>
        +decisionId String
        +targetId String
        +targetType ModeratedContentType
        +action ModerationAction
        +reason String
        +moderatorId String
        +createdAt LocalDateTime
    }
    class Comment {
        -commentId String
        -reportId String
        -text String
        -flagCount int
        +flag() void
        +getText() String
    }
    class IncidentCluster {
        -place String
        -category IncidentCategory
        -reports List~Report~
        -firstSeen LocalDateTime
        -lastSeen LocalDateTime
        -summary String
    }
    class RecurrenceAlert {
        -alertId String
        -place String
        -category IncidentCategory
        -count int
        -windowStart LocalDateTime
        -windowEnd LocalDateTime
        -summary String
        -createdAt LocalDateTime
        -acknowledged boolean
    }
    class PlaceCatalog {
        <<utility>>
        +getPlaces() List~String~
        +validate(place) String
    }
    class AlertRepository {
        <<repository>>
        +saveOrUpdate(cluster, summary) RecurrenceAlert
        +findAll() List~RecurrenceAlert~
    }
    class AirrsDataStore {
        <<repository>>
        +isEmpty() boolean
    }
    class ReportRepository {
        <<repository>>
        +save(report) Report
        +findAll() List~Report~
    }
    class UserRepository {
        <<repository>>
        +save(user, passwordHash) User
        +findAll() List~User~
    }
    class AuthorityService {
        <<service>>
        +getReports(authority, urgency, status, place) List~AuthorityReportView~
        +getReport(authority, reportId) AuthorityReportView
        +updateStatus(authority, reportId, status) void
        +overrideThreatLevel(authority, reportId, level, reason) void
        +addPublicNote(authority, reportId, note) void
    }
    class AdminService {
        <<service>>
        +getFlaggedPosts(actor) List~FlaggedPostView~
        +getAuditTrail(actor) List~ModerationDecision~
        +keepReport(actor, reportId) void
        +removeReport(actor, reportId, reason) void
        +keepComment(actor, commentId) void
        +removeComment(actor, commentId, reason) void
        +getAuthorities(actor) List~Authority~
        +createAuthority(actor, ...) Authority
        +setAuthorityEnabled(actor, authorityId, enabled) void
    }
    class ModerationRepository {
        <<repository>>
        +save(decision) ModerationDecision
        +findAll() List~ModerationDecision~
    }
    class RoutingService {
        <<service>>
        +isInJurisdiction(authority, place) boolean
        +routeReports(authority, reports) List~Report~
        +placesFor(authority) List~String~
    }
    class SafetyTip {
        -tipId String
        -section SafetyTipSection
        -title String
        -text String
        -subsection String
        +getText() String
        +matchesSection(section) boolean
    }
    class SafetyTipCatalog {
        <<service>>
        +getTipsForSection(section) List~SafetyTip~
    }
    class SafetyHubController {
        <<controller>>
        +safetyHub() String
        +section(sectionSlug, model) String
    }
    class DemoDataLoader {
        <<application runner>>
        +run(arguments) void
    }
    class DemoDataReset {
        <<utility>>
        +resetIfRequested(arguments, dataFile) boolean
    }
    class FriendlyErrorController {
        <<controller>>
        +error(request, response, model) String
    }
    class RuleBasedClassifier {
        <<service>>
        +classify(report) ThreatLevel
        +explain(report) List~String~
    }
    class AirrsApplication {
        <<application>>
        +main(arguments) void
    }
    class ThreatClassifier {
        <<interface>>
        +classify(report) ThreatLevel
        +explain(report) List~String~
    }
    class Summarizer {
        <<interface>>
        +summarize(cluster) String
    }
    class InvalidReportException
    class ReportNotFoundException
    class UnauthorizedAccessException

    User <|-- Authority
    User <|-- Admin
    Report <|-- IncidentReport
    Report <|-- HazardReport
    Report --> ReportType
    Report --> Status
    Report --> ThreatLevel
    Report --> PublicReportView : creates
    Report o-- PublicNote
    PublicReportView o-- PublicNote
    AuthorityReportView o-- PublicNote
    IncidentReport --> IncidentCategory
    IncidentReport --> Authority : protects offender notes
    HazardReport --> HazardType
    IncidentCluster --> IncidentCategory
    IncidentCluster o-- Report
    RecurrenceAlert --> IncidentCategory
    AlertRepository o-- RecurrenceAlert
    AlertRepository ..> IncidentCluster
    AuthorityService ..> RoutingService
    AuthorityService ..> AuthorityReportView
    AdminService ..> Admin
    AdminService ..> FlaggedPostView
    AdminService ..> ModerationDecision
    AdminService ..> ModerationRepository
    AdminService ..> Report
    AdminService ..> Comment
    AdminService ..> Authority
    ModerationRepository o-- ModerationDecision
    ModerationDecision --> ModeratedContentType
    ModerationDecision --> ModerationAction
    FlaggedPostView --> ModeratedContentType
    SafetyTip --> SafetyTipSection
    SafetyTipCatalog o-- SafetyTip
    SafetyHubController ..> SafetyTipCatalog
    DemoDataLoader ..> ReportRepository
    DemoDataLoader ..> UserRepository
    DemoDataLoader ..> AlertRepository
    DemoDataLoader ..> RuleBasedClassifier
    DemoDataLoader ..> PatternAnalyzer
    ReportRepository ..> AirrsDataStore
    UserRepository ..> AirrsDataStore
    AlertRepository ..> AirrsDataStore
    RuleBasedClassifier ..|> ThreatClassifier
    AirrsApplication ..> DemoDataReset
    ThreatClassifier ..> Report
    Summarizer ..> IncidentCluster
    InvalidReportException --|> RuntimeException
    ReportNotFoundException --|> RuntimeException
    UnauthorizedAccessException --|> RuntimeException
```
