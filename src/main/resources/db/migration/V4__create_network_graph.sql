CREATE TABLE network_node (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    network_version_id BIGINT NOT NULL,
    location_id BIGINT NOT NULL,
    location_code_snapshot VARCHAR(50),
    location_name_snapshot VARCHAR(150),

    FOREIGN KEY (network_version_id)
        REFERENCES road_network_version(id),

    FOREIGN KEY (location_id)
        REFERENCES location(id),

    UNIQUE (network_version_id, location_id),
    UNIQUE (network_version_id, id)
);

CREATE TABLE road_edge (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    network_version_id BIGINT NOT NULL,
    from_node_id BIGINT NOT NULL,
    to_node_id BIGINT NOT NULL,
    distance_m BIGINT NOT NULL,
    duration_s BIGINT NOT NULL,

    FOREIGN KEY (network_version_id, from_node_id)
        REFERENCES network_node(network_version_id, id),

    FOREIGN KEY (network_version_id, to_node_id)
        REFERENCES network_node(network_version_id, id),

    UNIQUE (network_version_id, from_node_id, to_node_id),

    CHECK (from_node_id <> to_node_id),
    CHECK (distance_m > 0),
    CHECK (duration_s > 0)
);