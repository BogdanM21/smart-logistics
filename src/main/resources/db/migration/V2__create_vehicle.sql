CREATE TABLE vehicle (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    registration VARCHAR(20) NOT NULL UNIQUE,
    capacity_g BIGINT NOT NULL,
    fixed_cost DECIMAL(19,2) NOT NULL,
    cost_per_km DECIMAL(19,4) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,

    CHECK (capacity_g > 0),
    CHECK (fixed_cost >= 0),
    CHECK (cost_per_km >= 0)
);