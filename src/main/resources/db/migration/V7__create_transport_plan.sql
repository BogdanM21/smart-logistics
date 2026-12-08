CREATE TABLE transport_plan (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, day_id BIGINT NOT NULL, network_version_id BIGINT NOT NULL,
 input_revision BIGINT NOT NULL, algorithm_version VARCHAR(100) NOT NULL, service_time_s INT NOT NULL,
 status VARCHAR(20) NOT NULL, created_at DATETIME(6) NOT NULL, confirmed_at DATETIME(6), confirmed_by VARCHAR(100),
 distance_m BIGINT NOT NULL, total_cost DECIMAL(19,2) NOT NULL,
 UNIQUE(day_id,id), FOREIGN KEY(day_id) REFERENCES planning_day(id),
 FOREIGN KEY(network_version_id) REFERENCES road_network_version(id),
 CHECK(status IN ('DRAFT','CONFIRMED','IN_PROGRESS','COMPLETED','CANCELLED')),
 CHECK(service_time_s BETWEEN 0 AND 3600), CHECK(distance_m>=0), CHECK(total_cost>=0)
);
ALTER TABLE planning_day ADD CONSTRAINT fk_day_active_plan
 FOREIGN KEY(id,active_plan_id) REFERENCES transport_plan(day_id,id);
CREATE INDEX ix_plan_day_created ON transport_plan(day_id,created_at,id);
CREATE TABLE route (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, plan_id BIGINT NOT NULL, availability_id BIGINT NOT NULL,
 registration VARCHAR(20) NOT NULL, capacity_g BIGINT NOT NULL, fixed_cost DECIMAL(19,2) NOT NULL,
 cost_per_km DECIMAL(19,4) NOT NULL, max_route_duration_s BIGINT NOT NULL, weight_g BIGINT NOT NULL,
 distance_m BIGINT NOT NULL, duration_s BIGINT NOT NULL, cost DECIMAL(19,2) NOT NULL, status VARCHAR(20) NOT NULL,
 UNIQUE(plan_id,availability_id), FOREIGN KEY(plan_id) REFERENCES transport_plan(id),
 FOREIGN KEY(availability_id) REFERENCES vehicle_availability(id),
 CHECK(weight_g>0 AND weight_g<=capacity_g), CHECK(distance_m>=0),
 CHECK(duration_s>0 AND duration_s<=max_route_duration_s), CHECK(cost>=0),
 CHECK(status IN ('PLANNED','IN_PROGRESS','COMPLETED','CANCELLED'))
);
CREATE TABLE route_stop (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, route_id BIGINT NOT NULL, location_id BIGINT NOT NULL,
 stop_sequence INT NOT NULL, location_code_snapshot VARCHAR(50) NOT NULL, location_name_snapshot VARCHAR(150) NOT NULL,
 delivered_at DATETIME(6), UNIQUE(route_id,stop_sequence), UNIQUE(route_id,location_id),
 FOREIGN KEY(route_id) REFERENCES route(id), FOREIGN KEY(location_id) REFERENCES location(id), CHECK(stop_sequence>=0)
);
CREATE TABLE route_leg (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, route_id BIGINT NOT NULL, leg_sequence INT NOT NULL,
 from_node_id BIGINT NOT NULL, to_node_id BIGINT NOT NULL, distance_m BIGINT NOT NULL, duration_s BIGINT NOT NULL,
 UNIQUE(route_id,leg_sequence), FOREIGN KEY(route_id) REFERENCES route(id),
 FOREIGN KEY(from_node_id) REFERENCES network_node(id), FOREIGN KEY(to_node_id) REFERENCES network_node(id),
 CHECK(leg_sequence>=0), CHECK(distance_m>=0), CHECK(duration_s>=0)
);
CREATE TABLE route_leg_edge (
 leg_id BIGINT NOT NULL, edge_sequence INT NOT NULL, edge_id BIGINT NOT NULL,
 PRIMARY KEY(leg_id,edge_sequence), FOREIGN KEY(leg_id) REFERENCES route_leg(id),
 FOREIGN KEY(edge_id) REFERENCES road_edge(id), CHECK(edge_sequence>=0)
);
CREATE TABLE plan_shipment (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, plan_id BIGINT NOT NULL, shipment_id BIGINT NOT NULL, stop_id BIGINT,
 outcome VARCHAR(20) NOT NULL, reason VARCHAR(100), reference_snapshot VARCHAR(100) NOT NULL,
 destination_location_id BIGINT NOT NULL, destination_code_snapshot VARCHAR(50) NOT NULL,
 destination_name_snapshot VARCHAR(150) NOT NULL, weight_g BIGINT NOT NULL, priority VARCHAR(20) NOT NULL,
 UNIQUE(plan_id,shipment_id), FOREIGN KEY(plan_id) REFERENCES transport_plan(id),
 FOREIGN KEY(shipment_id) REFERENCES shipment(id), FOREIGN KEY(stop_id) REFERENCES route_stop(id),
 FOREIGN KEY(destination_location_id) REFERENCES location(id),
 CHECK(weight_g>0), CHECK(priority IN ('HIGH','NORMAL','LOW')),
 CHECK((outcome='ASSIGNED' AND stop_id IS NOT NULL AND reason IS NULL)
  OR (outcome='UNASSIGNED' AND stop_id IS NULL AND reason IS NOT NULL))
);
