-- Assignment 2 prototype: run in MySQL Workbench before starting G3_Prototype_Server.jar.
-- To restore the initial data before a demonstration, run it again: it rebuilds both tables.

CREATE DATABASE IF NOT EXISTS crisissync_proto;
USE crisissync_proto;

DROP TABLE IF EXISTS Equipment;

CREATE TABLE Equipment (
    equipment_id INT PRIMARY KEY,
    equipment_type VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL,
    current_station_id INT NOT NULL,
    engine_hours INT NOT NULL,
    last_status_update DATETIME NOT NULL,
    version INT NOT NULL DEFAULT 1
);

INSERT INTO Equipment VALUES
(101, 'Ambulance', 'Available', 1, 420, NOW(), 1),
(102, 'FireTruck', 'Available', 1, 890, NOW(), 1),
(103, 'Bulldozer', 'OutOfService', 2, 1540, NOW(), 1),
(104, 'DecontaminationTent', 'Available', 3, 110, NOW(), 1),
(105, 'Generator', 'Reserved', 2, 630, NOW(), 1);

-- Users of the login screen. The password of all of them is: test
DROP TABLE IF EXISTS user_accounts;

CREATE TABLE user_accounts (
    username VARCHAR(50) PRIMARY KEY,
    passwordHash CHAR(64) NOT NULL
);

INSERT INTO user_accounts VALUES
('logistics1', SHA2('test', 256)),
('logistics2', SHA2('test', 256)),
('logistics3', SHA2('test', 256));
