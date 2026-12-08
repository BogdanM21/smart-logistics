# Smart Logistics

A REST API for managing shipments, vehicles, road networks and delivery planning.

The application uses Dijkstra's algorithm to find shortest paths and a greedy algorithm to generate delivery routes based on vehicle capacity and shipment priority. Plans and delivery statuses are stored in MySQL.

## Tech Stack

- Java 21
- Spring Boot
- Spring Data JPA / Hibernate
- MySQL
- Flyway
- Maven
- JUnit

## Getting Started

1. Install Java 21 and MySQL.
2. Create a MySQL database named `smart_logistics`.
3. Set the `DB_PASSWORD` environment variable to your local MySQL root password.
4. Run `.\mvnw.cmd spring-boot:run` on Windows.

Flyway automatically applies the database migrations.

API: http://localhost:8080/api/v1/info

## Project Status

- 90 automated Java tests passing.
- Developed with AI assistance.
- Work in progress, intended for local use. Authentication and authorization are not yet implemented.