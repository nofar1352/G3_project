-- Test data for server.RaceConditionTest: two Ready tasks that need the same Field Commander (1003).
-- Loaded into the separate schema crisissync_test by the test itself.

INSERT INTO events (id, name, type, location, openedAt, status) VALUES
 (1001, 'Race condition test', 'StructureCollapse', 'Haifa', '2026-12-01 08:00:00', 'Open');

INSERT INTO resources (id, currentStationId, status, version) VALUES
 (1001, 1, 'Available', 0),
 (1003, 1, 'Available', 0),
 (1004, 1, 'Available', 0);

INSERT INTO equipment (id, equipmentType, engineHours, hourlyRate) VALUES
 (1001, 'Bulldozer', 10, 450.00),
 (1004, 'Bulldozer', 20, 450.00);

INSERT INTO crew_members (id, fullName, crewRole, availability, hourlyRate) VALUES
 (1003, 'Shared Commander', 'FieldCommander', 'Available', 120.00);

INSERT INTO tasks (id, eventId, name, estimatedDuration, status, version) VALUES
 (1001, 1001, 'Clear rubble A', 3600, 'Ready', 0),
 (1003, 1001, 'Clear rubble B', 3600, 'Ready', 0);

INSERT INTO resource_packages (taskId, requirements) VALUES
 (1001, '["FieldCommander", "Bulldozer"]'),
 (1003, '["FieldCommander", "Bulldozer"]');
