-- Upgrades an EXISTING CrisisSync database to the current schema.sql, keeping its data.
-- Only needed if the database was created before 14/12/2026. A new database needs only schema.sql.
-- Safe to run more than once: every step first checks whether it is still needed.
-- Back up first (mysqldump) and stop the server while it runs: MySQL cannot roll back ALTER TABLE.

USE CrisisSync;

DROP PROCEDURE IF EXISTS migrate_crisissync;

DELIMITER $$

CREATE PROCEDURE migrate_crisissync()
BEGIN
    -- One early version of schema.sql misspelled events.location as "ocation".
    IF EXISTS (SELECT 1 FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'events' AND COLUMN_NAME = 'ocation') THEN
        ALTER TABLE events RENAME COLUMN ocation TO location;
    END IF;

    -- events.id becomes AUTO_INCREMENT. Other tables reference it, so MySQL allows
    -- the change only with foreign key checks off; the column type stays the same.
    IF EXISTS (SELECT 1 FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'events' AND COLUMN_NAME = 'id'
                 AND EXTRA NOT LIKE '%auto_increment%') THEN
        SET @old_fk_checks = @@SESSION.foreign_key_checks;
        SET SESSION foreign_key_checks = 0;
        ALTER TABLE events MODIFY id INT NOT NULL AUTO_INCREMENT;
        SET SESSION foreign_key_checks = @old_fk_checks;
    END IF;

    -- Existing rows get the time of the migration.
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resources' AND COLUMN_NAME = 'last_status_update') THEN
        ALTER TABLE resources
            ADD COLUMN last_status_update DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) AFTER currentStationId;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'equipment' AND COLUMN_NAME = 'hourlyRate') THEN
        ALTER TABLE equipment ADD COLUMN hourlyRate DECIMAL(12,2);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'crew_members' AND COLUMN_NAME = 'hourlyRate') THEN
        ALTER TABLE crew_members ADD COLUMN hourlyRate DECIMAL(12,2);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_accounts' AND COLUMN_NAME = 'crewMemberId') THEN
        ALTER TABLE user_accounts
            ADD COLUMN crewMemberId INT NULL UNIQUE,
            ADD CONSTRAINT fk_user_crew_member FOREIGN KEY (crewMemberId) REFERENCES crew_members(id);
    END IF;
END$$

DELIMITER ;

CALL migrate_crisissync();
DROP PROCEDURE migrate_crisissync;

-- New tables (same definitions as schema.sql).
CREATE TABLE IF NOT EXISTS event_locations (
    eventId INT PRIMARY KEY,
    latitude DOUBLE NOT NULL,
    longitude DOUBLE NOT NULL,
    FOREIGN KEY(eventId) REFERENCES events(id),
    CHECK (latitude BETWEEN -90 AND 90),
    CHECK (longitude BETWEEN -180 AND 180)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS stations (
    id INT PRIMARY KEY,
    latitude DOUBLE NOT NULL,
    longitude DOUBLE NOT NULL,
    CHECK (latitude BETWEEN -90 AND 90),
    CHECK (longitude BETWEEN -180 AND 180)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS pending_replacements (
    taskId INT NOT NULL,
    failedResourceId INT NOT NULL,
    reportedAt DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY(taskId, failedResourceId),
    FOREIGN KEY(taskId) REFERENCES tasks(id),
    FOREIGN KEY(failedResourceId) REFERENCES equipment(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS resource_usage (
    id INT AUTO_INCREMENT PRIMARY KEY,
    taskId INT NOT NULL,
    resourceId INT NOT NULL,
    startedAt DATETIME(6) NOT NULL,
    endedAt DATETIME(6),
    usageHours DECIMAL(12,4),
    hourlyRate DECIMAL(12,2),
    consumableCost DECIMAL(12,2),
    FOREIGN KEY(taskId) REFERENCES tasks(id),
    FOREIGN KEY(resourceId) REFERENCES resources(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS settlements (
    eventId INT PRIMARY KEY,
    totalCost DECIMAL(14,2) NOT NULL,
    transactionToken VARCHAR(255) NOT NULL UNIQUE,
    settledAt DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY(eventId) REFERENCES events(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS monthly_reports (
    name VARCHAR(80) NOT NULL,
    month CHAR(7) NOT NULL,
    content JSON NOT NULL,
    savedAt DATETIME(6) NOT NULL,
    PRIMARY KEY(name, month)
) ENGINE=InnoDB;

SELECT 'CrisisSync database is up to date' AS result;
