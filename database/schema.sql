CREATE DATABASE IF NOT EXISTS CrisisSync;
USE CrisisSync;

CREATE TABLE IF NOT EXISTS events (
                                      id INT AUTO_INCREMENT PRIMARY KEY,
                                      name VARCHAR(255) NOT NULL,
                                      type ENUM(
                                          'StructureCollapse',
                                          'Fire',
                                          'TrafficAccident',
                                          'HazmatLeak',
                                          'NaturalDisaster'
                                          ) NOT NULL,
                                      location VARCHAR(255) NOT NULL,
                                      openedAt DATETIME(6) NOT NULL,
                                      closedAt DATETIME(6),
                                      cancelledAt DATETIME(6),
                                      status ENUM('Open', 'Closed', 'Cancelled') NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS event_locations (
                                               eventId INT PRIMARY KEY,
                                               latitude DOUBLE NOT NULL,
                                               longitude DOUBLE NOT NULL,
                                               FOREIGN KEY(eventId) REFERENCES events(id),
                                               CHECK (latitude BETWEEN -90 AND 90),
                                               CHECK (longitude BETWEEN -180 AND 180)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tasks (
                                     id INT PRIMARY KEY,
                                     eventId INT NOT NULL,
                                     name VARCHAR(255) NOT NULL,
                                     estimatedDuration BIGINT NOT NULL COMMENT 'seconds',
                                     status ENUM(
                                         'Blocked',
                                         'Ready',
                                         'Active',
                                         'Completed',
                                         'Cancelled'
                                         ) NOT NULL,
                                     version INT NOT NULL DEFAULT 0,
                                     startedAt DATETIME(6),
                                     completedAt DATETIME(6),
                                     FOREIGN KEY(eventId) REFERENCES events(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS task_dependencies (
                                                 predecessorTaskId INT NOT NULL,
                                                 successorTaskId INT NOT NULL,
                                                 PRIMARY KEY(predecessorTaskId, successorTaskId),
                                                 FOREIGN KEY(predecessorTaskId) REFERENCES tasks(id),
                                                 FOREIGN KEY(successorTaskId) REFERENCES tasks(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS resource_packages (
                                                 taskId INT PRIMARY KEY,
                                                 requirements JSON NOT NULL,
                                                 FOREIGN KEY(taskId) REFERENCES tasks(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS stations (
                                        id INT PRIMARY KEY,
                                        latitude DOUBLE NOT NULL,
                                        longitude DOUBLE NOT NULL,
                                        CHECK (latitude BETWEEN -90 AND 90),
                                        CHECK (longitude BETWEEN -180 AND 180)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS resources (
                                         id INT PRIMARY KEY,
                                         currentStationId INT NOT NULL,
                                         last_status_update DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                         status ENUM(
                                             'Available',
                                             'Reserved',
                                             'OutOfService',
                                             'Unavailable'
                                             ) NOT NULL,
                                         version INT NOT NULL DEFAULT 0
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS equipment (
                                         id INT PRIMARY KEY,
                                         equipmentType ENUM(
                                             'Ambulance',
                                             'FireTruck',
                                             'Bulldozer',
                                             'DecontaminationTent',
                                             'Generator'
                                             ) NOT NULL,
                                         engineHours DOUBLE NOT NULL,
                                         hourlyRate DECIMAL(12,2),
                                         FOREIGN KEY(id) REFERENCES resources(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS crew_members (
                                            id INT PRIMARY KEY,
                                            fullName VARCHAR(255) NOT NULL,
                                            crewRole ENUM(
                                                'Paramedic',
                                                'MechanicalEngineeringOperator',
                                                'Firefighter',
                                                'HazmatExpert',
                                                'Rescuer',
                                                'FieldCommander'
                                                ) NOT NULL,
                                            availability ENUM(
                                                'Available',
                                                'Reserved',
                                                'OutOfService',
                                                'Unavailable'
                                                ) NOT NULL,
                                            hourlyRate DECIMAL(12,2),
                                            FOREIGN KEY(id) REFERENCES resources(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS user_accounts (
                                             id INT PRIMARY KEY,
                                             username VARCHAR(255) NOT NULL UNIQUE,
                                             passwordHash VARCHAR(255) NOT NULL,
                                             role ENUM(
                                                 'Administrator',
                                                 'LogisticsOfficer',
                                                 'Dispatcher',
                                                 'FieldCommander',
                                                 'FieldCrewMember'
                                                 ) NOT NULL,
                                             crewMemberId INT NULL UNIQUE,
                                             CONSTRAINT fk_user_crew_member
                                                 FOREIGN KEY(crewMemberId) REFERENCES crew_members(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS task_resources (
                                              resourceId INT PRIMARY KEY,
                                              taskId INT NOT NULL,
                                              FOREIGN KEY(resourceId) REFERENCES resources(id),
                                              FOREIGN KEY(taskId) REFERENCES tasks(id)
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

CREATE TABLE IF NOT EXISTS audit_logs (
                                          timestamp DATETIME(6) NOT NULL,
                                          userId INT NOT NULL,
                                          action VARCHAR(255) NOT NULL,
                                          entityType VARCHAR(255) NOT NULL,
                                          entityId INT NOT NULL,
                                          FOREIGN KEY(userId) REFERENCES user_accounts(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS monthly_sla_reports (
                                                   month CHAR(7) PRIMARY KEY,
                                                   averageDurations JSON NOT NULL,
                                                   savedAt DATETIME(6) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS monthly_reports (
    name VARCHAR(80) NOT NULL,
    month CHAR(7) NOT NULL,
    content JSON NOT NULL,
    savedAt DATETIME(6) NOT NULL,
    PRIMARY KEY(name, month)
) ENGINE=InnoDB;
