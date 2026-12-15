-- Completes test_data_member2.sql: load it after that file, into the same database.
-- Task completion now also requires a user linked to a crew member, and usage data.
-- Safe to run more than once, and on a database where the first file is already loaded.

-- Convention of test_data_member2.sql: a commander's user id equals the crew member id.
UPDATE user_accounts SET crewMemberId = id
 WHERE id IN (101, 102, 103) AND role = 'FieldCommander' AND crewMemberId IS NULL;

UPDATE crew_members SET hourlyRate = 120.00 WHERE id IN (101, 102, 103, 201) AND hourlyRate IS NULL;
UPDATE equipment SET hourlyRate = 300.00 WHERE id = 301 AND hourlyRate IS NULL;

-- One usage record per resource of the Active tasks, as a real reservation creates.
-- Tasks 10 and 30 are fully reported. Task 20 has no costs yet, so it cannot be completed.
INSERT INTO resource_usage (taskId, resourceId, startedAt, usageHours, hourlyRate, consumableCost)
SELECT tr.taskId, tr.resourceId, t.startedAt,
       CASE WHEN e.id IS NOT NULL THEN 2.0 END,
       COALESCE(e.hourlyRate, c.hourlyRate),
       CASE WHEN t.id IN (10, 30) THEN 50.00 END
  FROM task_resources tr
  JOIN tasks t ON t.id = tr.taskId
  LEFT JOIN equipment e ON e.id = tr.resourceId
  LEFT JOIN crew_members c ON c.id = tr.resourceId
 WHERE t.id IN (10, 20, 30) AND t.status = 'Active'
   AND NOT EXISTS (SELECT 1 FROM resource_usage ru
                    WHERE ru.taskId = tr.taskId AND ru.resourceId = tr.resourceId);
