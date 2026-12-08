CREATE TABLE shipment (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 reference VARCHAR(100) NOT NULL UNIQUE,
 day_id BIGINT NOT NULL,
 destination_location_id BIGINT NOT NULL,
 weight_g BIGINT NOT NULL,
 priority VARCHAR(20) NOT NULL,
 status VARCHAR(20) NOT NULL,
 version BIGINT NOT NULL DEFAULT 0,
 created_at DATETIME(6) NOT NULL,
 FOREIGN KEY(day_id) REFERENCES planning_day(id),
 FOREIGN KEY(destination_location_id) REFERENCES location(id),
 CHECK(weight_g BETWEEN 1 AND 40000000),
 CHECK(priority IN ('HIGH','NORMAL','LOW')),
 CHECK(status IN ('READY','ASSIGNED','DEFERRED','CANCELLED','DELIVERED'))
);
CREATE INDEX ix_shipment_day_status_priority ON shipment(day_id,status,priority,id);
