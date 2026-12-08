CREATE TABLE road_network_version (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    status VARCHAR(20) NOT NULL,
    depot_location_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,

    FOREIGN KEY (depot_location_id) REFERENCES location(id),
    CHECK (status IN ('DRAFT', 'PUBLISHED'))
);