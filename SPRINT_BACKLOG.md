# SPRINT_BACKLOG.md - CrisisSync

**Group Number:** 3

| # | Full Name | ID | College Email | Role (proposed, team to confirm) |
|---|---|---|---|---|
| 1 | Nofar Anger | 324848969 | nofar.bulgaru@e.braude.ac.il | --- |
| 2 | Ofir Haviv | 326397668 | ofir.haviv@e.braude.ac.il | --- |
| 3 | Meytar Yehoshua | 211924410 | meytar.yehoshua@e.braude.ac.il |--- |
| 4 | Michael Lucia | 213768120 | michael.lucia@e.braude.ac.il | --- |

---

## Product Backlog (summary)

The full Product Backlog covers all development tasks up to the final submission (Assignment 3). Sprint 1 pulls the tasks that define the model. Requirement IDs refer to REQUIREMENTS.md.

---

## Sprint 1 (20.11 - 26.11)

**Sprint Goal:** Deliver the two Activity diagrams (resource reservation and SLA report), the Package diagram, and the ECB architecture definition, all traceable to FR-01 through FR-06 in REQUIREMENTS.md.

| Task ID | Task | Requirements | Owner | Est. Hours | Status |
|---|---|---|---|---|---|
| S1-T1 | Activity diagram: Reserve Resource Package, with swimlanes, atomic reservation, conflict rollback, completion, release, and dependent task promotion | FR-01, FR-02, FR-03; AT-01 to AT-04 | Micheal, Meytar | 4 | Done |
| S1-T2 | Activity diagram: Produce SLA Compliance Report, with administrator request, monthly trigger, and grouping by event type | FR-04, FR-05, FR-06; AT-05, AT-06, AT-07 | Micheal, Meytar | 3 | Done |
| S1-T3 | Package diagram: layers client.boundary, client.control, common.protocol, common.entity, server.control, server.dao, with JavaFX, OCSF and JDBC as external packages, and no cyclic dependencies | Architecture | Micheal, Meytar | 3 | Done |
| S1-T4 | Define ECB architecture: Boundary, Control and Entity classes with responsibilities, as input for the Sprint 2 Class diagram | Architecture; FR-01 to FR-06 | Micheal, Meytar | 4 | Done |
| S1-T5 | Import all diagrams into one Visual Paradigm project G3_Assignment2.vpp (version 18.1), keeping the existing Use Case diagram | Deliverable 1 | Micheal | 2 | Done |
| S1-T6 | Create the GitHub repository, .gitignore, and the SPRINT_BACKLOG.md and ARCHITECTURE.md skeletons | Docs-as-Code | Meytar | 2 | Carried over |
| S1-T7 | Traceability check: map each diagram and class to FR, NFR and AT IDs, and record gaps for the Product Backlog | All FR, NFR, AT | Not yet assigned | 2 | Carried over |

**Total planned hours:** 20

### Notes on carried-over tasks

- **S1-T6:** The .gitignore and this file exist as drafts. The repository must be created and all four members must make their first commits.

### Sprint 1 Review

- **Sprint 1 owners:** Micheal Lucia and Meytar Yehosha for S1-T1 to S1-T4. Micheal Lucia for S1-T5. S1-T6 and S1-T7 are not yet assigned.
- **Completed:** S1-T1, S1-T2, S1-T3, S1-T4, S1-T5.
- **Carried over to Sprint 2:** S1-T6 and S1-T7, unless completed before submission.
- **Open point:** Automatic allocation appears in the ECB definition and the story, but not in the Process 1 Activity diagram (team decision). To be confirmed with the instructor.

### Sprint 1 Retrospective

_To be filled in by the team._

---
## Sprint 2 (27.11 - 03.12)

**Sprint Goal:** Deliver the complete ECB Class diagram and two Sequence diagrams (resource reservation and SLA report), implement the required Design Patterns, integrate JavaFX, OCSF and JDBC into the architecture, and ensure consistency with the Sprint 1 Activity diagrams, Package diagram and ECB architecture definition.

| **Task ID** | **Task** | **Requirements** | **Owner** | **Est. Hours** | **Status** |
| --- | --- | --- | --- | --- | --- |
| S2-T1 | Create the complete ECB Class diagram, including Boundary, Control and Entity classes, business attributes, methods, parameters, Enums, associations, multiplicities, aggregation and composition | Architecture; FR-01 to FR-06 | Ofir, Nofar | 4 | Done |
| S2-T2 | Integrate JavaFX, OCSF and JDBC into the Class diagram, including client-server separation, OCSF inheritance and DAO classes | Architecture; NFR | Ofir, Nofar | 2 | Done |
| S2-T3 | Implement and document the Strategy, Observer and Adapter Design Patterns, including explanatory Notes in the Class diagram | Architecture; Extensibility | Ofir, Nofar | 1 | Done |
| S2-T4 | Create the ECB Sequence diagram for resource reservation, including successful reservation, Race Condition, atomic transactions, conflict rollback, cancellation, task completion, resource release and dependent task promotion | FR-01, FR-02, FR-03; AT-01 to AT-04 | Ofir, Nofar | 4 | Done |
| S2-T5 | Create the ECB Sequence diagram for SLA report generation, including automatic monthly generation, historical report generation, administrator authorization, duplicate prevention and viewing reports for different months | FR-04, FR-05, FR-06; AT-05 to AT-07 | Ofir, Nofar | 3 | Done |
| S2-T6 | Review and correct the Class and Sequence diagrams, including OCSF inheritance, message ordering, transaction boundaries, concurrent reservation, creation messages and SLA calculation rules | Architecture; FR-01 to FR-06 | Ofir, Nofar | 2 | Done |
| S2-T7 | Verify consistency between the Class diagram, Sequence diagrams, Activity diagrams, Package diagram and ECB architecture definition, including class names, method signatures and responsibilities | Architecture | Ofir, Nofar | 1 | Done |
| S2-T8 | Import all completed diagrams into the unified Visual Paradigm project G3_Assignment2.vpp (version 18.1), preserving the Sprint 1 diagrams and the existing Use Case diagram | Deliverable 1 | Ofir, Nofar | 1 | Done |
| S2-T9 | Complete the requirements traceability check by mapping all diagrams and classes to the relevant FR, NFR and AT IDs, and document remaining gaps in the Product Backlog | All FR, NFR, AT | Ofir, Nofar | 2 | In Progress |

**Total planned hours:** 20

### Notes on carried-over tasks

- **S1-T6:** The GitHub repository, .gitignore, SPRINT_BACKLOG.md and ARCHITECTURE.md setup was completed.
- **S1-T7:** The requirements traceability check remains in progress and is continued as S2-T9.

### Sprint 2 Review

- **Sprint 2 owners:** Ofir and Nofar for S2-T1 to S2-T9.
- **Completed:** S2-T1, S2-T2, S2-T3, S2-T4, S2-T5, S2-T6, S2-T7, S2-T8.
- **In Progress:** S2-T9.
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

*Sprint 2 outcome: All design and integration tasks were completed successfully. Only the requirements traceability check remains in progress.*

---

## Sprints 3 to 4

_To be added at the start of each sprint, following the sprint plan in Assignment 2 (Sprint 2: complete ECB Class diagram, Design Patterns and Sequence diagrams; Sprint 3: MySQL, OCSF server and race-condition mechanism; Sprint 4: JavaFX interface, Broadcast, four-station tests and submission)._
