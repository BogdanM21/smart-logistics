CREATE TABLE planning_day (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 service_date DATE NOT NULL UNIQUE,
 network_version_id BIGINT NOT NULL,
 state VARCHAR(20) NOT NULL,
 input_revision BIGINT NOT NULL DEFAULT 0,
 active_plan_id BIGINT,
 FOREIGN KEY (network_version_id) REFERENCES road_network_version(id),
 CHECK (state IN ('OPEN','SEALED','CLOSED')),
 CHECK (input_revision >= 0)
);
CREATE TABLE vehicle_availability (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 day_id BIGINT NOT NULL,
 vehicle_id BIGINT NOT NULL,
 registration VARCHAR(20) NOT NULL,
 capacity_g BIGINT NOT NULL,
 fixed_cost DECIMAL(19,2) NOT NULL,
 cost_per_km DECIMAL(19,4) NOT NULL,
 max_route_duration_s BIGINT NOT NULL,
 enabled BOOLEAN NOT NULL,
 UNIQUE(day_id,vehicle_id),
 FOREIGN KEY(day_id) REFERENCES planning_day(id),
 FOREIGN KEY(vehicle_id) REFERENCES vehicle(id),
 CHECK(capacity_g BETWEEN 1 AND 40000000),
 CHECK(fixed_cost BETWEEN 0 AND 1000000),
 CHECK(cost_per_km BETWEEN 0 AND 1000000),
 CHECK(max_route_duration_s BETWEEN 1 AND 57600)
);
