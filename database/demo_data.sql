-- Demonstration data for the full system: all five user roles, stations with
-- coordinates, two events that compete for the same bulldozer, and one closed event.
-- Load after test_data_member2.sql and test_data_member2_usage.sql, into the same database.
-- Safe to run more than once: existing rows are kept.
-- Passwords are SHA-256 of the word "test".

INSERT IGNORE INTO stations (id, latitude, longitude) VALUES
 (1, 32.9190, 35.2950),
 (2, 32.7940, 34.9896),
 (3, 32.0853, 34.7818);

INSERT IGNORE INTO resources (id, currentStationId, status) VALUES
 (401, 2, 'Available'), (402, 3, 'Available'), (403, 2, 'Available'),
 (404, 3, 'Available'), (405, 1, 'Available'), (406, 1, 'Available'),
 (501, 2, 'Available'), (502, 3, 'Available'), (503, 2, 'Available'),
 (504, 2, 'Available'), (505, 3, 'Available'), (506, 1, 'Available');

INSERT IGNORE INTO equipment (id, equipmentType, engineHours, hourlyRate) VALUES
 (401, 'Bulldozer', 120, 450.00), (402, 'Bulldozer', 300, 450.00),
 (403, 'Ambulance', 80, 300.00),  (404, 'Ambulance', 95, 300.00),
 (405, 'FireTruck', 210, 380.00), (406, 'Generator', 40, 90.00);

INSERT IGNORE INTO crew_members (id, fullName, crewRole, availability, hourlyRate) VALUES
 (501, 'Commander D', 'FieldCommander', 'Available', 120.00),
 (502, 'Commander E', 'FieldCommander', 'Available', 120.00),
 (503, 'Operator F', 'MechanicalEngineeringOperator', 'Available', 95.00),
 (504, 'Paramedic G', 'Paramedic', 'Available', 90.00),
 (505, 'Paramedic H', 'Paramedic', 'Available', 90.00),
 (506, 'Firefighter I', 'Firefighter', 'Available', 85.00);

INSERT IGNORE INTO user_accounts (id, username, passwordHash, role, crewMemberId) VALUES
 (401, 'dispatcher2', '9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08', 'Dispatcher', NULL),
 (402, 'logistics',   '9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08', 'LogisticsOfficer', NULL),
 (501, 'commanderD',  '9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08', 'FieldCommander', 501),
 (502, 'commanderE',  '9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08', 'FieldCommander', 502),
 (504, 'crew',        '9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08', 'FieldCrewMember', 504);

-- Events 101 and 102 are both closest to station 2, so their automatic
-- allocations compete for bulldozer 401 and commander 501.
INSERT IGNORE INTO events (id, name, type, location, openedAt, closedAt, status) VALUES
 (101, 'Building collapse', 'StructureCollapse', 'Haifa', '2026-12-14 09:00:00', NULL, 'Open'),
 (102, 'Highway pile-up', 'TrafficAccident', 'Zikhron Yaakov', '2026-12-14 09:30:00', NULL, 'Open'),
 (103, 'Factory leak', 'HazmatLeak', 'Karmiel', '2026-11-10 08:00:00', '2026-11-10 21:00:00', 'Closed');

INSERT IGNORE INTO event_locations (eventId, latitude, longitude) VALUES
 (101, 32.8000, 35.0000), (102, 32.5710, 34.9510), (103, 32.9190, 35.2950);

INSERT IGNORE INTO tasks (id, eventId, name, estimatedDuration, status, startedAt, completedAt) VALUES
 (101, 101, 'Clear rubble',      7200, 'Ready', NULL, NULL),
 (102, 101, 'Treat the injured', 3600, 'Blocked', NULL, NULL),
 (103, 102, 'Clear the road',    5400, 'Ready', NULL, NULL),
 (104, 103, 'Seal the leak',    36000, 'Completed', '2026-11-10 08:30:00', '2026-11-10 20:30:00');

INSERT IGNORE INTO task_dependencies (predecessorTaskId, successorTaskId) VALUES (101, 102);

INSERT IGNORE INTO resource_packages (taskId, requirements) VALUES
 (101, '["FieldCommander", "Bulldozer"]'),
 (102, '["FieldCommander", "Ambulance", "Paramedic"]'),
 (103, '["FieldCommander", "Bulldozer"]'),
 (104, '["FieldCommander", "Generator"]');

-- The closed event: 12 hours of use in November 2026, for the monthly reports.
INSERT INTO resource_usage (taskId, resourceId, startedAt, endedAt, usageHours, hourlyRate, consumableCost)
SELECT 104, r.id, '2026-11-10 08:30:00', '2026-11-10 20:30:00', 12, IF(r.id = 406, 90.00, 120.00), 0
  FROM resources r
 WHERE r.id IN (406, 502)
   AND NOT EXISTS (SELECT 1 FROM resource_usage ru WHERE ru.taskId = 104 AND ru.resourceId = r.id);

INSERT IGNORE INTO settlements (eventId, totalCost, transactionToken, settledAt) VALUES
 (103, 2520.00, 'demo-settlement-103', '2026-11-10 21:00:00');
