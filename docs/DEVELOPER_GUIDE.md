# FixForward Booking Job Service Developer Guide

## Purpose

This guide explains how the Booking and Job Service was built, tested, started and reviewed. It covers R6.1 through R6.17 and gives the commands and Postman sequence needed by another developer.

## Build and test

Run `cd C:\Users\tammu\.codex\.chatgpt-projects\g-p-6af9d1d7b5388191a4912c6c7320959c\fixforward-booking-job-service`, then `git status`, `java -version`, `mvn -version`, `mvn -B clean verify` and `git diff --check`. The build uses Java 21, compiles the application and runs `BookingDomainTests`, which proves technician assignment and completion timestamps.

## Docker startup

Run `mvn -B clean package -DskipTests`, then `docker compose up --build --detach`, `docker compose ps` and `Invoke-RestMethod http://localhost:8086/actuator/health`. The API listens on host port 8086. PostgreSQL listens on host port 55436. Flyway creates bookings, repair_jobs, job_status_history and inspection_records.

## API workflow

Create a booking with `POST /api/v1/bookings` and JSON fields `quotationId`, `repairRequestId`, `customerId` and `providerId`. Use the returned id with `PATCH /api/v1/bookings/{id}/appointment`, `PATCH /api/v1/bookings/{id}/technician`, `PATCH /api/v1/bookings/{id}/job-status`, `POST /api/v1/bookings/{id}/inspection`, and a final job-status request using `COMPLETED`.

PowerShell example: `$body = @{ quotationId='11111111-1111-4111-8111-111111111111'; repairRequestId='22222222-2222-4222-8222-222222222222'; customerId='33333333-3333-4333-8333-333333333333'; providerId='44444444-4444-4444-8444-444444444444' } | ConvertTo-Json` followed by `Invoke-RestMethod http://localhost:8086/api/v1/bookings -Method Post -ContentType 'application/json' -Body $body`.

## Postman clicks

Open Postman, click Collections, import the Booking and Job collection, click the environment selector and choose the local environment with `baseUrl=http://localhost:8086`. Open Runner, select all requests and click Start run. Run health, create booking, retrieve, appointment, technician, job status, inspection and completion in that order. Reuse the booking id returned by create. Do not store real secrets in the environment file.

## Design and integration boundaries

Booking owns booking status. RepairJob owns technician assignment and job status. Every job status change is stored in JobStatusHistory. InspectionRecord stores the inspection summary. Notification Service, AI progress assistant and external event publishing remain explicit integration boundaries until their contracts are supplied; the local workflow is testable without those services.

## Docker and CI

Build with `docker build -t fixforward-booking-job-service:local .` and run with `docker run --rm -p 8086:8086 fixforward-booking-job-service:local`. GitHub Actions installs Java 21 with Maven cache and runs `mvn -B verify` on pushes and pull requests.

## Git and pull request workflow

Run `git checkout -b feature/r6-booking-job-service`, `git add .`, `git commit -m "Implement booking and job service"`, `git push -u origin feature/r6-booking-job-service` and `gh pr create --base main --title "Implement Booking and Job Service"`. Wait for CI, inspect the diff and merge only after required checks are green.

## Troubleshooting

Use `docker compose logs -f booking-service`, `docker compose logs -f booking-postgres`, `docker compose down` and `netstat -ano | findstr :8086`. A 400 means validation failed. A 404 means the booking id is unknown. If Flyway reports a checksum mismatch, restore the applied migration and add a new numbered migration.
