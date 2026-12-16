# SPRINT_BACKLOG.md - CrisisSync

**Course:** 61756 Software Engineering Methods, Assignment 2  
**Group Number:** 3  
**GitHub repository:** https://github.com/nofar1352/G3_project

## Team Roles and Responsibilities

| # | Full Name | ID | College Email | Scrum Role | Area of Responsibility |
|---|---|---|---|---|---|
| 1 | Nofar Anger | 324848969 | nofar.bulgaru@e.braude.ac.il | Scrum Master, Developer | **Reservation and resources:** MySQL schema, entities, DAO layer, resource reservation with concurrency control, and allocation strategy |
| 2 | Meytar Yehoshua | 211924410 | meytar.yehoshua@e.braude.ac.il | Product Owner, Developer | **Communication and tasks:** OCSF server and broadcast, shared protocol, task completion and cancellation, audit log, prototype integration |
| 3 | Michael Lucia | 213768120 | michael.lucia@e.braude.ac.il | Developer | **Management and user interface:** JavaFX screens, client controllers, server monitor, event management and settlement |
| 4 | Ofir Haviv | 326397668 | ofir.haviv@e.braude.ac.il | Developer | **Reports and accounts:** SLA and utilization reports, administrator screen, monthly scheduler, user accounts and permissions |

- **Product Owner:** orders the Product Backlog, and checks that each item matches the story and REQUIREMENTS.md.
- **Scrum Master:** runs the sprint meetings, keeps this file updated, and removes obstacles.
- **UML model:** shared by all members. Michael and Meytar worked on the Sprint 1 diagrams, and Ofir and Nofar on the Sprint 2 diagrams.

---

## Product Backlog

This list covers the development work up to the final submission (Assignment 3). The items come from the use cases and requirements of Assignment 1. FR, NFR and AT IDs refer to REQUIREMENTS.md. Items without an FR ID come directly from the use case model and the story.

**Priority:** High = needed for the core process, Medium = needed for the complete system, Low = improves quality.

| ID | Item | Use Cases (Assignment 1) | Requirements | Priority | Est. Hours | Sprint | Status |
|---|---|---|---|---|---|---|---|
| PB-01 | Activity, Package, ECB Class and Sequence diagrams | All use cases | FR-01 to FR-06 | High | 11 | 1, 2, 4 | Done |
| PB-02 | Distributed equipment prototype: OCSF server, 3 JavaFX clients and MySQL | Update Equipment Maintenance Status; Transfer Equipment Between Stations | Assignment 2, Part B | High | 7 | 3, 4 | Done |
| PB-03 | Race condition prevention and live broadcast in the prototype | Handle Reservation Conflict (Rollback) | Assignment 2, Part B | High | 3.5 | 3, 4 | Done |
| PB-04 | MySQL schema, entities and DAO layer of the full system | All use cases | FR-01 to FR-06 | High | 4 | 3, Assignment 3 | Planned |
| PB-05 | Log in with username and password, one active connection per user, and permissions by role | Log In; Reject Invalid Credentials | FR-06, NFR-03; AT-07, AT-10 | High | 8 | Assignment 3 | Planned |
| PB-06 | Manage user accounts and permissions | Manage User Accounts and Permissions | NFR-03 | Medium | 6 | Assignment 3 | Planned |
| PB-07 | Load initial data from a file and report errors in the file | Load Initial Data; Report Data File Errors | Story | Medium | 5 | Assignment 3 | Planned |
| PB-08 | Open, monitor and filter events | Open Event; Monitor Live Event Status Screen; Filter Event List | Story | High | 8 | Assignment 3 | Planned |
| PB-09 | Create tasks with required packages, manage dependencies, and reject cycles | Create Task; Manage Task Dependencies; Validate Dependency Graph; Reject Cyclic Dependency | FR-03 | High | 10 | Assignment 3 | Planned |
| PB-10 | Reserve a complete resource package in one transaction | Reserve Resource Package; Reserve Resources Atomically; Handle Reservation Conflict (Rollback) | FR-01, FR-02, NFR-01, NFR-02, NFR-05; AT-01, AT-02, AT-08, AT-09, AT-12 | High | 12 | Assignment 3 | Planned |
| PB-11 | Automatic allocation of the closest available resources, with another attempt when a resource is taken | Request Automatic Allocation; Retry with Alternative for Taken Resources | FR-01 | Medium | 8 | Assignment 3 | Planned |
| PB-12 | Report task completion, release resources and promote dependent tasks | Report Task Completion; Release Resources; Promote Dependent Tasks | FR-03, NFR-03; AT-03, AT-04, AT-10 | High | 8 | Assignment 3 | Planned |
| PB-13 | Cancel a task with its dependent tasks, after confirming the number of affected tasks | Cancel Task; Cascade Cancel Dependent Tasks; Re-confirm Changed Cancellation Scope | Story | High | 8 | Assignment 3 | Planned |
| PB-14 | Report an equipment malfunction, and assign or waive a replacement | Report Equipment Malfunction; Assign Replacement Resource; Waive Missing Resource; Transfer Task Command to Replacement Commander | Story | Medium | 10 | Assignment 3 | Planned |
| PB-15 | Crew shift start, readiness and availability | Report Shift Start and Readiness; Update Crew Member Availability; Reject Self-Unavailability While Reserved | Story | Medium | 6 | Assignment 3 | Planned |
| PB-16 | View my events and the details of assigned tasks | View My Tasks; View Assigned Task Details | Story | Medium | 4 | Assignment 3 | Planned |
| PB-17 | Cancel an event, or close it with cost calculation and external settlement | Cancel Event; Close Event and Settle Billing; Send Settlement Request; Handle Billing Rejection or Timeout | Story | High | 12 | Assignment 3 | Planned |
| PB-18 | Monthly SLA compliance report, automatic and on demand | Produce SLA Compliance Report; Generate Monthly Reports; Generate Report for Selected Month | FR-04, FR-05, NFR-04, NFR-06; AT-05, AT-06, AT-11, AT-13 | High | 8 | Assignment 3 | Planned |
| PB-19 | Monthly resource utilization report | Produce Resource Utilization Report | FR-04, FR-06 | Medium | 6 | Assignment 3 | Planned |
| PB-20 | View reports and event history, for the System Administrator only | View Management Reports; View Event History | FR-06, NFR-03; AT-07, AT-10 | Medium | 5 | Assignment 3 | Planned |
| PB-21 | Audit log of user actions in the full system | All use cases that change data | Story | Medium | 4 | Assignment 3 | Planned |
| PB-22 | Run all acceptance tests, including the load and repetition tests | All use cases | AT-01 to AT-13 | High | 12 | Assignment 3 | Not started |
| PB-23 | Agree with the instructor which month an event belongs to when it spans two months | Produce SLA Compliance Report | FR-05; AT-05 | Medium | 1 | Assignment 3 | Not started |
| PB-24 | Final integration, documentation and submission of Assignment 3 | All use cases | All FR and NFR | High | 10 | Assignment 3 | Not started |

**Done** means that the item is part of the Assignment 2 submission. **Planned** means that the item belongs to Assignment 3 and is not part of the prototype on `main`. A first version of the planned items was written in Sprints 3 and 4 and is kept in the Git history. The team will review, integrate and test it in Assignment 3.

---

## Sprint 1 (20.11 - 26.11)

**Sprint Goal:** Deliver the two Activity diagrams (resource reservation and SLA report), the Package diagram, and the ECB architecture definition, all traceable to FR-01 through FR-06 in REQUIREMENTS.md.

| Task ID | Task | Requirements | Owner | Est. Hours | Status |
|---|---|---|---|---|---|
| S1-T1 | Activity diagram: Reserve Resource Package, with swimlanes, atomic reservation, conflict rollback, completion, release, and dependent task promotion | FR-01, FR-02, FR-03; AT-01 to AT-04 | Michael, Meytar | 1 | Done |
| S1-T2 | Activity diagram: Produce SLA Compliance Report, with administrator request, monthly trigger, and grouping by event type | FR-04, FR-05, FR-06; AT-05, AT-06, AT-07 | Michael, Meytar | 0.5 | Done |
| S1-T3 | Package diagram: layers client.boundary, client.control, common.protocol, common.entity, server.control, server.dao, with JavaFX, OCSF and JDBC as external packages, and no cyclic dependencies | Architecture | Michael, Meytar | 0.5 | Done |
| S1-T4 | Define ECB architecture: Boundary, Control and Entity classes with responsibilities, as input for the Sprint 2 Class diagram | Architecture; FR-01 to FR-06 | Michael, Meytar | 0.5 | Done |
| S1-T5 | Import all diagrams into one Visual Paradigm project G3_Assignment2.vpp (version 18.1). The Use Case diagram stays in class_diagram_ex1.vpp | Deliverable 1 | Michael | 0.5 | Done |
| S1-T6 | Create the GitHub repository, .gitignore, and the SPRINT_BACKLOG.md and ARCHITECTURE.md skeletons | Docs-as-Code | Meytar | 0.5 | Carried over |
| S1-T7 | Traceability check: map each diagram and class to FR, NFR and AT IDs, and record gaps for the Product Backlog | All FR, NFR, AT | Not assigned | 0.5 | Carried over |

**Total planned hours:** 4

### Notes on carried-over tasks

- **S1-T6:** The .gitignore and this file existed as drafts at the end of the sprint. Work on the repository continued in Sprint 2.

### Sprint 1 Review

- **Sprint 1 owners:** Michael Lucia and Meytar Yehoshua for S1-T1 to S1-T4. Michael Lucia for S1-T5. S1-T6 and S1-T7 were carried over. S1-T6 is owned by Meytar Yehoshua.
- **Completed:** S1-T1, S1-T2, S1-T3, S1-T4, S1-T5.
- **Carried over to Sprint 2:** S1-T6 and S1-T7.
- **Open point:** Automatic allocation appears in the ECB definition and the story, but not in the Process 1 Activity diagram (team decision). It is modelled in the Class diagram with the Strategy pattern, and continues as PB-11.

### Sprint 1 Retrospective

**What went well:**

- Both Activity diagrams, the Package diagram and the ECB definition were completed in the first week.
- The ECB definition gave us a clear starting point for the Class diagram.

**What could be improved:**

- Every task needs an owner from the first day. S1-T7 had no owner and was carried over.
- The repository should be ready before the work starts, so that every member can commit from the beginning.

**Action for the next sprint:** assign an owner to every task when the sprint is planned.

---

## Sprint 2 (27.11 - 03.12)

**Sprint Goal:** Deliver the complete ECB Class diagram and two Sequence diagrams (resource reservation and SLA report), implement the required Design Patterns, integrate JavaFX, OCSF and JDBC into the architecture, and ensure consistency with the Sprint 1 Activity diagrams, Package diagram and ECB architecture definition.

| **Task ID** | **Task** | **Requirements** | **Owner** | **Est. Hours** | **Status** |
| --- | --- | --- | --- | --- | --- |
| S2-T1 | Create the complete ECB Class diagram, including Boundary, Control and Entity classes, business attributes, methods, parameters, Enums, associations, multiplicities, aggregation and composition | Architecture; FR-01 to FR-06 | Ofir, Nofar | 1 | Done |
| S2-T2 | Integrate JavaFX, OCSF and JDBC into the Class diagram, including client-server separation, OCSF inheritance and DAO classes | Architecture; NFR | Ofir, Nofar | 0.5 | Done |
| S2-T3 | Implement and document the Strategy, Observer and Adapter Design Patterns, including explanatory Notes in the Class diagram | Architecture; Extensibility | Ofir, Nofar | 0.5 | Done |
| S2-T4 | Create the ECB Sequence diagram for resource reservation, including successful reservation, Race Condition, atomic transactions, conflict rollback, cancellation, task completion, resource release and dependent task promotion | FR-01, FR-02, FR-03; AT-01 to AT-04 | Ofir, Nofar | 1 | Done |
| S2-T5 | Create the ECB Sequence diagram for SLA report generation, including automatic monthly generation, historical report generation, administrator authorization, duplicate prevention and viewing reports for different months | FR-04, FR-05, FR-06; AT-05 to AT-07 | Ofir, Nofar | 0.5 | Done |
| S2-T6 | Review and correct the Class and Sequence diagrams, including OCSF inheritance, message ordering, transaction boundaries, concurrent reservation, creation messages and SLA calculation rules | Architecture; FR-01 to FR-06 | Ofir, Nofar | 0.5 | Done |
| S2-T7 | Verify consistency between the Class diagram, Sequence diagrams, Activity diagrams, Package diagram and ECB architecture definition, including class names, method signatures and responsibilities | Architecture | Ofir, Nofar | 0.25 | Done |
| S2-T8 | Import all completed diagrams into the unified Visual Paradigm project G3_Assignment2.vpp (version 18.1), preserving the Sprint 1 diagrams | Deliverable 1 | Ofir, Nofar | 0.25 | Done |
| S2-T9 | Complete the requirements traceability check by mapping all diagrams and classes to the relevant FR, NFR and AT IDs, and document remaining gaps in the Product Backlog | All FR, NFR, AT | Ofir, Nofar | 0.5 | Carried over |

**Total planned hours:** 5

### Notes on carried-over tasks

- **S1-T6:** The GitHub repository, .gitignore, SPRINT_BACKLOG.md and ARCHITECTURE.md setup was completed.
- **S1-T7:** The requirements traceability check was continued as S2-T9.

### Sprint 2 Review

- **Sprint 2 owners:** Ofir and Nofar for S2-T1 to S2-T9.
- **Completed:** S2-T1, S2-T2, S2-T3, S2-T4, S2-T5, S2-T6, S2-T7, S2-T8.
- **Carried over to Sprint 4:** S2-T9, continued as S4-T8.
- **Main achievements:** Completed the ECB Class diagram and both Sequence diagrams, integrated the required communication and database infrastructure, and documented the Strategy, Observer and Adapter Design Patterns.
- **Consistency improvements:** Ensured consistency between the Class diagram, Sequence diagrams, Activity diagrams, Package diagram and ECB architecture definition.
- **Technical issues resolved:** Corrected message ordering, unnecessary dependencies, OCSF inheritance, transaction boundaries, creation messages and SLA calculation rules.
- **Deliverables:** All completed diagrams were integrated into the unified Visual Paradigm project.
- **Remaining task:** Complete the traceability mapping between the system design and the functional requirements, non-functional requirements and acceptance tests.

### Sprint 2 Retrospective

**What went well:**

- We successfully completed the ECB Class diagram and both Sequence diagrams.
- We maintained consistency with the architecture and diagrams created during Sprint 1.
- We implemented and documented the required Design Patterns.
- We addressed complex scenarios, including concurrent resource reservation, transaction rollback, task cancellation and dependent task management.
- We identified and resolved technical issues through repeated reviews.
- We completed the integration of all diagrams into a single Visual Paradigm project.

**What could be improved:**

- We should verify diagram compatibility with Visual Paradigm earlier in the development process.
- We should perform cross-diagram consistency checks throughout the sprint.
- We should allocate additional time for reviewing complex Sequence diagrams.
- We should perform requirements traceability checks alongside the design process rather than at the end.

*Sprint 2 outcome: All design and integration tasks were completed successfully. Only the requirements traceability check was carried over.*

---

## Sprint 3 (4.12 - 10.12)

**Sprint Goal:** Set up the MySQL database, develop the OCSF server, and build a mechanism that prevents race conditions.

| Task ID | Task | Backlog Item / Requirements | Owner | Est. Hours | Status |
|---|---|---|---|---|---|
| S3-T1 | Create the MySQL schema | PB-04 | Nofar | 0.5 | Done |
| S3-T2 | Write the entity classes and enums according to the Class diagram | PB-04 | Nofar | 1 | Done |
| S3-T3 | Write TaskDao and ResourceDao with JDBC and PreparedStatement | PB-04; FR-01, FR-02 | Nofar | 1 | Done |
| S3-T4 | Write ReservationController: a package is reserved in one transaction with row locking, with commit or rollback | PB-10; FR-01, FR-02 | Nofar | 1 | Done |
| S3-T5 | Write AllocationController with the Strategy pattern | PB-11 | Nofar | 0.25 | Done |
| S3-T6 | Create the Maven project and a race condition test with two threads | PB-10; NFR-02 | Nofar | 0.25 | Done |
| S3-T7 | Write the OCSF server, the client connection and the shared protocol | PB-02 | Meytar | 2.5 | Done |
| S3-T8 | Write the audit log, task completion and task cancellation on the server | PB-12, PB-13, PB-21; FR-03 | Meytar | 1.5 | Done |
| S3-T9 | Write EventDao and the event management logic on the server | PB-04, PB-08, PB-17 | Michael | 2 | Done |
| S3-T10 | Write the cost calculation and the settlement with the Adapter pattern | PB-17 | Michael | 1.5 | Done |
| S3-T11 | Write UserAccountDao and the user account logic on the server | PB-04, PB-06 | Ofir | 1.5 | Done |
| S3-T12 | Write ReportDao, the SLA and utilization report logic, and the monthly scheduler | PB-18, PB-19; FR-04, FR-05 | Ofir | 2 | Done |

**Total planned hours:** 15

### Sprint 3 Review

- **Completed:** S3-T1 to S3-T12. The database, the DAO layer, the OCSF server and the reservation transaction work, including a test with two competing threads. First versions of the event, settlement, account and report logic were also written.
- **Carried over to Sprint 4:** None. S2-T9 is still open, and continues in Sprint 4.

### Sprint 3 Retrospective

**What went well:**

- The race condition was tested at the database level before the screens were ready.
- The entity classes were written from the Class diagram, so the names matched from the start.

**What could be improved:**

- The server work depended on the entities and DAO classes, so it could start only after they were ready.
- Most of the work was committed in large commits. Smaller commits are easier to review and merge.

**Action for the next sprint:** each member works on a separate branch, and merges to `main` more often.

---

## Sprint 4 (11.12 - 17.12)

**Sprint Goal:** Complete the JavaFX interface and the OCSF broadcast, test the prototype on four computers, and submit Assignment 2.

| Task ID | Task | Backlog Item / Requirements | Owner | Est. Hours | Status |
|---|---|---|---|---|---|
| S4-T1 | Write the administrator screen and the report client controller, and connect them to the server | PB-18, PB-19, PB-20; FR-04 to FR-06 | Ofir | 3 | Done |
| S4-T2 | Write the JavaFX screens, the client controllers and the server monitor | PB-02, PB-05, PB-08, PB-15 | Michael | 3.5 | Done |
| S4-T3 | Add allocation by geographic distance, and equipment replacement | PB-11, PB-14 | Nofar | 2 | Done |
| S4-T4 | Merge the work of all members, and separate the client, common and server layers | PB-02; Architecture | Meytar | 2 | Done |
| S4-T5 | Build the prototype: equipment table, logistics screen, server monitor and two runnable JAR files | PB-02 | Meytar, Michael | 2.5 | Done |
| S4-T6 | Optimistic locking with a version column, broadcast to all clients, and a conflict alert | PB-03 | Meytar | 2 | Done |
| S4-T7 | Review the six UML diagrams against the story, and update the Visual Paradigm project | PB-01 | Meytar | 1.5 | Done |
| S4-T8 | Complete the traceability check (from S2-T9) | PB-01; All FR, NFR, AT | Meytar | 0.5 | Done |
| S4-T9 | Update ARCHITECTURE.md and SPRINT_BACKLOG.md | Docs-as-Code | Meytar | 1 | Done |
| S4-T10 | Test the prototype on four computers: connect and disconnect, read, update with live refresh, and race condition | PB-02, PB-03 | All members | 1.5 | Done |
| S4-T11 | Prepare the ZIP file, submit it in Moodle, and defend the prototype | Submission | All members | 0.5 | Planned |

**Total planned hours:** 20

### Sprint 4 Review (status on 16.12)

- **Completed:** S4-T1 to S4-T10. The prototype has one server and supports three clients. An update by one client appears on all the screens, and a competing update receives a conflict message.
- **Problems found in the test on several computers:** The college network did not allow a direct connection between the computers, so we used a phone hotspot. The server also stopped accepting new clients when a connection was dropped while connecting. This was fixed in PrototypeServer on the same day.
- **Remaining:** S4-T11.
- **Scope change:** The team had started to build the full system. On 16.12 the code on `main` was reduced to the prototype required in Assignment 2. The rest is kept in the Git history for Assignment 3.

### Sprint 4 Retrospective (status on 16.12)

**What went well:**

- Each member worked on a clear area, so the parts could be joined into one system.
- Optimistic locking made the race condition solution short and easy to explain.
- The server monitor shows which client won and which client was blocked.

**What could be improved:**

- We built more than the assignment required. The prototype scope should be agreed on before coding starts.
- Merging the work of all members late in the sprint caused conflicts.
- The test on four computers should be done earlier, and not close to the submission.

**Action for Assignment 3:** start each sprint from the Product Backlog, and check every task against the assignment document before starting it.

---

## Requirements Traceability (S4-T8)

The table shows where each requirement appears in the model. These parts are design for the full system, and not all of them are included in the prototype.

| Requirement | Diagrams | Main Classes | Acceptance Tests |
|---|---|---|---|
| FR-01 | Activity 1, Sequence 1, Class | DispatcherView, ReservationClientController, ReservationController, ResourcePackage, Task | AT-01 |
| FR-02 | Activity 1, Sequence 1, Class | ReservationController, TaskDao, ResourceDao | AT-02 |
| FR-03 | Activity 1, Sequence 1, Class | FieldCommanderView, TaskClientController, TaskController, TaskDependency | AT-03, AT-04 |
| FR-04 | Activity 2, Sequence 2, Class | MonthlyReportScheduler, ReportController, ReportDao | AT-05, AT-06 |
| FR-05 | Activity 2, Sequence 2, Class | SlaMonthlyReport, MonthlySlaReport, ReportDao | AT-05 |
| FR-06 | Activity 2, Sequence 2, Class | AdministratorView, ReportClientController, CrisisServer | AT-07 |
| NFR-01, NFR-02 | Sequence 1 | ReservationController, ResourceDao | AT-08, AT-09 |
| NFR-03 | Sequence 1, Sequence 2 | CrisisServer, TaskController | AT-10 |
| NFR-04, NFR-06 | Sequence 2 | ReportController, ReportDao | AT-11, AT-13 |
| NFR-05 | Activity 1, Sequence 1 | DispatcherView, ReservationClientController | AT-12 |

**Remaining gaps:**

- The measured acceptance tests (AT-08 to AT-13) have not been run. They are planned as PB-22.
- The story does not define which month an event belongs to when it spans two months. This is planned as PB-23.
