# SPRINT_BACKLOG.md - CrisisSync

**Group Number:** 3

| # | Full Name | ID | College Email | Role (proposed, team to confirm) |
|---|---|---|---|---|
| 1 | Nofar Bulgaru | 324848969 | nofar.bulgaru@e.braude.ac.il | Scrum Master / UML and Architecture |
| 2 | Ofir Haviv | 326397668 | ofir.haviv@e.braude.ac.il | Product Owner / Server and DB |
| 3 | Meytar Yehosha | 211924410 | meytar.yehosha@e.braude.ac.il | Broadcast and OCSF |
| 4 | Micheal Lucia | 213768120 | micheal.lucia@e.braude.ac.il | JavaFX Client and Tests |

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
| S1-T6 | Create the GitHub repository, .gitignore, and the SPRINT_BACKLOG.md and ARCHITECTURE.md skeletons | Docs-as-Code | Not yet assigned | 2 | Carried over |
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

## Sprints 2 to 4

_To be added at the start of each sprint, following the sprint plan in Assignment 2 (Sprint 2: complete ECB Class diagram, Design Patterns and Sequence diagrams; Sprint 3: MySQL, OCSF server and race-condition mechanism; Sprint 4: JavaFX interface, Broadcast, four-station tests and submission)._
