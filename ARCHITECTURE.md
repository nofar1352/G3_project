# Architecture – CrisisSync

**Course:** Software Engineering Methods  
**Assignment:** 2 – UML + ECB, Distributed Prototype (OCSF + JDBC), and SCRUM  
**Group:** 3

## 1. Team Members and Responsibilities

| Team Member | Full Name | Student ID | College Email | Responsibility |
|---|---|---|---|---|
| Student 1 | Nofar Anger | 324848969 | nofar.bulgaru@e.braude.ac.il | **Reservation and resources:** MySQL schema, entities, DAO layer, resource reservation with concurrency control, and allocation strategy. |
| Student 2 | Meytar Yehoshua | 211924410 | meytar.yehoshua@e.braude.ac.il | **Communication and tasks:** OCSF server and broadcast, shared protocol, task completion and cancellation, audit log, prototype integration. |
| Student 3 | Michael Lucia | 213768120 | michael.lucia@e.braude.ac.il | **Management and user interface:** JavaFX screens, client controllers, server monitor, event management and settlement. |
| Student 4 | Ofir Haviv | 326397668 | ofir.haviv@e.braude.ac.il | **Reports and accounts:** SLA and utilization reports, administrator screen, monthly scheduler, user accounts and permissions. |

**GitHub repository:** (https://github.com/nofar1352/G3_project)

## 2. UML Diagrams

### 2.1 Resource Package Reservation – Activity Diagram

![Resource Package Reservation](https://raw.githubusercontent.com/nofar1352/G3_project/main/diagram/png/activity1_reservation.png)

### 2.2 SLA Report Generation and Viewing – Activity Diagram

![SLA Report Generation and Viewing](https://raw.githubusercontent.com/nofar1352/G3_project/main/diagram/png/activity2_sla_report.png)

### 2.3 ECB Class Diagram

![ECB Class Diagram](https://raw.githubusercontent.com/nofar1352/G3_project/main/diagram/png/class_diagram_ecb.png)

### 2.4 Resource Package Reservation – Sequence Diagram

![Resource Package Reservation Sequence](https://raw.githubusercontent.com/nofar1352/G3_project/main/diagram/png/sequence_reservation_ecb.png)

### 2.5 SLA Report Generation and Viewing – Sequence Diagram

![SLA Report Sequence](https://raw.githubusercontent.com/nofar1352/G3_project/main/diagram/png/sequence_sla_ecb.png)

### 2.6 Package Diagram

![Package Diagram](https://raw.githubusercontent.com/nofar1352/G3_project/main/diagram/png/package_diagram.png)

## 3. Design Patterns

The Class diagram describes the full system, and the prototype implements a small part of it. Observer is used in the prototype. Strategy and Adapter are part of the design of the full system, and are not included in the prototype code.

- **Strategy:** `AllocationController` uses `AllocationStrategy`, with `ClosestAvailableStrategy` as a concrete strategy. This allows additional resource allocation criteria to be introduced without changing the allocation controller's selection logic.

- **Observer:** The OCSF server broadcasts status updates to connected clients, supporting live synchronization without polling. In the prototype, `PrototypeServer` sends `RESOURCES_UPDATED` after every successful update, and each client reloads its table.

- **Adapter:** `SettlementAdapter` provides an interface to the simulated national settlement system, separating settlement logic from the external service.

## 4. Race Condition Prevention

**Implementation status:** Implemented in the prototype with optimistic locking.

**The problem:** Two clients see the same equipment item as `Available` and try to reserve it at the same moment. Only one of them may succeed.

### 4.1 Mechanism in the Prototype

Every row of the `Equipment` table has a `version` column. The client sends the version it saw in its table (`expectedVersion`) together with the update request. `PrototypeEquipmentDao.update` checks and changes the row in one SQL statement, using a `PreparedStatement`:

```sql
UPDATE Equipment
SET status = ?, current_station_id = ?, last_status_update = NOW(), version = version + 1
WHERE equipment_id = ? AND version = ? AND status = 'Available'
```

The condition `status = 'Available'` is added only when the new status is `Reserved`. The version is checked in every update.

### 4.2 What Happens When Two Clients Compete

1. Clients A and B both see equipment 101 with version 1 and send an update. The server handles each client in its own thread and with its own JDBC connection.
2. MySQL (InnoDB) locks the row during the `UPDATE`, so the two statements run one after the other on that row.
3. The first statement matches version 1, changes the row and increases the version to 2. `executeUpdate()` returns 1, and the server answers `OK`.
4. The second statement still looks for version 1 and finds no matching row. `executeUpdate()` returns 0, nothing is changed, and the server answers `CONFLICT`.
5. The server monitor logs `WON` for the first client and `BLOCKED - CONFLICT` for the second one. The second client shows a conflict alert.
6. After the successful update, the server broadcasts `RESOURCES_UPDATED` to all connected clients, and each client reloads the table without polling. The broadcast uses `ClientSessionManager.broadcast` of the OCSF extension, which has the same role as `sendToAllClients` in OCSF.

### 4.3 Why This Is Safe

- The check and the change are one atomic statement, so there is no gap between reading the status and updating it.
- The decision is made in the database and not in the client, so an outdated screen cannot overwrite newer data.
- No lock is held while a user is working on the screen, so clients do not block each other.

### 4.4 Design for the Full System

Reserving a resource package changes several rows together. The Sequence diagram in section 2.4 therefore shows one JDBC transaction that locks the task and its resources with `SELECT ... FOR UPDATE`, and then commits all the changes or rolls all of them back. This part is a design and is not included in the prototype.
