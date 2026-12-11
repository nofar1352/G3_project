-- Test data for task completion, cancellation and audit (member 2).
-- Loaded into the separate schema crisissync_test by server.TaskCompletionTest.
-- Convention: a Field Commander's user id equals their crew member (resource) id.
-- Passwords are SHA-256 of the word "test".

INSERT INTO user_accounts (id, username, passwordHash, role) VALUES
 (1,   'admin',      '9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08', 'Administrator'),
 (2,   'dispatcher', '9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08', 'Dispatcher'),
 (101, 'commanderA', '9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08', 'FieldCommander'),
 (102, 'commanderB', '9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08', 'FieldCommander'),
 (103, 'commanderC', '9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08', 'FieldCommander');

INSERT INTO events (id, name, type, location, openedAt, status) VALUES
 (1, 'Warehouse fire', 'Fire', 'Karmiel industrial zone', '2026-12-01 08:00:00', 'Open');

-- Resources: three commanders, one paramedic, one ambulance.
INSERT INTO resources (id, currentStationId, status, version) VALUES
 (101, 1, 'Reserved', 0),
 (102, 1, 'Reserved', 0),
 (103, 1, 'Reserved', 0),
 (201, 1, 'Reserved', 0),
 (301, 1, 'Reserved', 0);

INSERT INTO crew_members (id, fullName, crewRole, availability) VALUES
 (101, 'Commander A', 'FieldCommander', 'Available'),
 (102, 'Commander B', 'FieldCommander', 'Available'),
 (103, 'Commander C', 'FieldCommander', 'Available'),
 (201, 'Paramedic P', 'Paramedic',      'Available');

INSERT INTO equipment (id, equipmentType, engineHours) VALUES
 (301, 'Ambulance', 420);

-- Completion scenario (AT-03 / AT-04):
--   10 Active, commander 101 + ambulance 301
--   11 Blocked, waits for 10 AND 12 (12 already Completed) -> becomes Ready
--   13 Blocked, waits for 10 only                          -> becomes Ready
--   14 Blocked, waits for 10 AND 15 (15 still Ready)       -> stays Blocked
-- Cancellation scenario:
--   20 Active, commander 102 + paramedic 201
--   21 Blocked, waits for 20;  22 Blocked, waits for 21  -> 3 tasks cancelled
-- Concurrency scenario:
--   30 Active, commander 103 (two simultaneous completions)
INSERT INTO tasks (id, eventId, name, estimatedDuration, status, version, startedAt, completedAt) VALUES
 (10, 1, 'Extinguish fire',     3600, 'Active',    0, '2026-12-01 08:30:00', NULL),
 (11, 1, 'Search building',     1800, 'Blocked',   0, NULL, NULL),
 (12, 1, 'Close the road',       900, 'Completed', 0, '2026-12-01 08:10:00', '2026-12-01 08:20:00'),
 (13, 1, 'Ventilate smoke',     1200, 'Blocked',   0, NULL, NULL),
 (14, 1, 'Damage assessment',   2400, 'Blocked',   0, NULL, NULL),
 (15, 1, 'Notify owners',        600, 'Ready',     0, NULL, NULL),
 (20, 1, 'Evacuate residents',  3600, 'Active',    0, '2026-12-01 08:40:00', NULL),
 (21, 1, 'Set up shelter',      1800, 'Blocked',   0, NULL, NULL),
 (22, 1, 'Distribute supplies', 1800, 'Blocked',   0, NULL, NULL),
 (30, 1, 'Secure perimeter',    1200, 'Active',    0, '2026-12-01 09:00:00', NULL);

INSERT INTO task_dependencies (predecessorTaskId, successorTaskId) VALUES
 (10, 11), (12, 11),
 (10, 13),
 (10, 14), (15, 14),
 (20, 21), (21, 22);

INSERT INTO task_resources (resourceId, taskId) VALUES
 (101, 10), (301, 10),
 (102, 20), (201, 20),
 (103, 30);
