# Architecture – CrisisSync

**Course:** Software Engineering Methods  
**Assignment:** 2 – UML + ECB, Distributed Prototype (OCSF + JDBC), and SCRUM  
**Group:** 3

## 1. Team Members and Responsibilities

| Team Member | Full Name | Student ID | College Email | Responsibility |
|---|---|---|---|---|
| Student 1 | Nofar Anger | 324848969 | nofar.bulgaru@e.braude.ac.il | Domain entities and enums, EventDao, TaskDao, ResourceDao, UserAccountDao, ReservationController, ResourceController, and allocation strategy and control. |
| Student 2 | Meytar Yehoshua | 211924410 | meytar.yehoshua@e.braude.ac.il | Server-side controllers, audit logging, OCSF server communication, and shared protocol. |
| Student 3 | Michael Lucia | 213768120 | michael.lucia@e.braude.ac.il | Client-side JavaFX views, client controllers, and OCSF client communication. |
| Student 4 | Ofir Haviv | 326397668 | ofir.haviv@e.braude.ac.il | Report generation, report data access, administrator view, report client controller, and monthly report scheduling. |

**GitHub repository:** (https://github.com/nofar1352/G3_project)

## 2. UML Diagrams

### 2.1 Resource Package Reservation – Activity Diagram

![Resource Package Reservation](diagram/png/activity1_reservation.png)

### 2.2 SLA Report Generation and Viewing – Activity Diagram

![SLA Report Generation and Viewing](diagram/png/activity2_sla_report.png)

### 2.3 ECB Class Diagram

![ECB Class Diagram](diagram/png/class_diagram_ecb.png)

### 2.4 Resource Package Reservation – Sequence Diagram

![Resource Package Reservation Sequence](diagram/png/sequence_reservation_ecb.png)

### 2.5 SLA Report Generation and Viewing – Sequence Diagram

![SLA Report Sequence](diagram/png/sequence_sla_ecb.png)

### 2.6 Package Diagram

![Package Diagram](diagram/png/package_diagram.png)

## 3. Design Patterns

- **Strategy:** `AllocationController` uses `AllocationStrategy`, with `ClosestAvailableStrategy` as a concrete strategy. This allows additional resource allocation criteria to be introduced without changing the allocation controller's selection logic.

- **Observer:** The OCSF server broadcasts status updates to connected clients, supporting live synchronization without polling.

- **Adapter:** `SettlementAdapter` provides an interface to the simulated national settlement system, separating settlement logic from the external service.

## 4. Race Condition Prevention

**Implementation status:** Pending database and server integration. The following describes the planned mechanism, not a verified prototype implementation.

The reservation design uses JDBC transactions and resource locking to prevent concurrent clients from reserving the same resource. The server checks resource availability within the transaction before updating the reservation state. If the reservation succeeds, the transaction is committed. If a conflict occurs, the transaction is rolled back and the unsuccessful client receives a conflict response.

For the distributed equipment prototype, the concurrency mechanism must prevent two clients from successfully reserving the same available equipment item at the same time. After a successful database update, the OCSF server broadcasts the updated state using `sendToAllClients`, so all connected clients display the current equipment status.

The final SQL locking mechanism and its runtime verification will be documented after the prototype implementation is complete.
