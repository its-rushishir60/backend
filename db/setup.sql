-- Run once as a MySQL administrator. Replace the password before running.
CREATE DATABASE IF NOT EXISTS clienttrack CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS 'clienttrack'@'localhost' IDENTIFIED BY 'choose-a-strong-password';
GRANT ALL PRIVILEGES ON clienttrack.* TO 'clienttrack'@'localhost';
