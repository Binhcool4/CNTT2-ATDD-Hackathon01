# Project Conventions – PawCare Clinic

## 1. Tech Stack & Runtime
- **Backend**: Java 17, Spring Boot 3.3.5, Gradle, Spring Data JPA, MySQL 8 (`pawcare_db`), port `8080`.
- **Frontend**: React 18, Vite 5, port `5173` (proxying `/api` to `http://localhost:8080`).
- **System Date**: Read from `PAWCARE_TODAY` (property `pawcare.today`, default `2026-12-20`). Never hardcode `LocalDate.now()` in business logic; always inject/use configured `TODAY`.

## 2. Naming & Code Structure
- All new files, classes, methods, fields, and database columns must use meaningful English names.
- Backend package layout under `com.pawcare`:
  - `entity/`: JPA entities (`Stay`, `RescheduleLog`, `KennelType`, `StayStatus`).
  - `repository/`: Spring Data JPA repositories.
  - `dto/`: Request/Response records or classes.
  - `exception/`: `ApiException` and `GlobalExceptionHandler` returning `{ "error": "<message>" }`.
  - `service/`: Business logic (`StayService`, `ReportService`).
  - `controller/`: REST controllers (`StayController`, `ReportController`, `HealthController`).

## 3. API & Validation Standards
- **Dates**: Parse all date inputs (`checkInDate`, `newDate`, `date`) with `DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)` so invalid calendar dates like `2026-02-31` return `400 Bad Request`.
- **HTTP Status Codes**:
  - `200 OK`: successful query, cancel, reschedule, complete, report.
  - `201 Created`: successful stay creation.
  - `400 Bad Request`: missing/blank required fields, invalid enum/status, invalid/past date, out-of-range nights (`< 1` or `> 30`), same reschedule date, invalid loyalty code or `PAW10` on `< 2` nights.
  - `404 Not Found`: stay ID does not exist.
  - `409 Conflict`: invalid state transition (cancel/reschedule/complete non-`BOOKED`), reschedule limit (`>= 2`) exceeded, overdue reschedule (`daysBefore < 0`), or kennel capacity (`>= 4` `BOOKED` for same date & kennelType) full.
- **Error Payload**: Always JSON `{ "error": "..." }`.

## 4. Security & Git Discipline
- Never read, print, or commit `.env`.
- Never commit `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, or `frontend/dist/`.
- Keep the 9 seed rows in `database/init.sql` unchanged.
- Commit work in logical milestones (`>= 3` commits after the initial baseline commit).
