# FixForward Booking and Job Service

The Booking and Job Service manages bookings and the repair job lifecycle within FixForward.

Its responsibilities include:
- Bookings and appointment scheduling.
- Technician assignments.
- Repair jobs and inspection records.
- Job status history.
- Repair completion workflow.

This repository is a Spring Boot application built with Java 21 and Maven.

## Prerequisites

- JDK 21
- PowerShell (for the Windows Maven Wrapper) or a POSIX-compatible shell

## Run locally

```powershell
.\mvnw.cmd spring-boot:run
```

The application starts on the Spring Boot default HTTP port, 8080.

## Run tests

```powershell
.\mvnw.cmd test
```

## Actuator

The application includes Spring Boot Actuator. The health endpoint is available at:

`http://localhost:8080/actuator/health`

## Development scope

Database configuration and migrations, booking and repair-job domain models, APIs, integrations and messaging are introduced in their respective roadmap increments. This initial project setup intentionally does not configure a database or implement booking workflows.
