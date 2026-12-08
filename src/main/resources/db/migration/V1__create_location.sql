CREATE TABLE location (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO location (code, name, active)
VALUES ('DEPOT', 'Centralni depo', TRUE);