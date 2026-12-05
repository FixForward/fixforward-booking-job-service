# FixForward Booking and Job Service

Booking and job lifecycle service for FixForward. It creates bookings from accepted quotations, schedules appointments, assigns technicians, records job status history and inspection notes, and exposes repair completion.

```powershell
mvn -B clean verify
docker compose up --build --detach
Invoke-RestMethod http://localhost:8086/actuator/health
```

See `docs/DEVELOPER_GUIDE.md` for the complete K6/R6 developer workflow.
