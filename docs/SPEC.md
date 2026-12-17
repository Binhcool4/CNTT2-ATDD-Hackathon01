# Requirements, Edge Cases & Out-of-Scope Specification

## 1. Domain Constants
- `TODAY`: `PAWCARE_TODAY` (default `2026-12-20`).
- `KennelType`: `SMALL` (`200,000` VND/night), `LARGE` (`250,000` VND/night).
- `StayStatus`: `BOOKED`, `CANCELLED`, `COMPLETED`.
- `MAX_CAPACITY_PER_TYPE`: `4` `BOOKED` stays per `(check_in_date, kennel_type)`.

## 2. Functional Requirements & Edge Cases

### Problem 1: Core Stay Management
1. **List & Filter (`GET /api/stays?petName=&status=`)**
   - Sort ascending by `id`.
   - `petName`: trim whitespace, case-insensitive substring match (`" milo "` matches `"Milo"`).
   - `status`: optional; if non-blank and not in `{BOOKED, CANCELLED, COMPLETED}`, return `400`.
2. **Create Stay (`POST /api/stays`)**
   - Required: `petName` (non-blank), `ownerName` (non-blank), `kennelType` (`SMALL`|`LARGE`), `checkInDate` (strict `YYYY-MM-DD`, `>= TODAY`), `nights` (`1..30`). Any violation -> `400`.
   - Capacity: count `BOOKED` stays for `(checkInDate, kennelType)`. If `>= 4` -> `409`.
   - Calculate `totalPrice = pricePerNight * nights`, save as `BOOKED`, return `201`.
3. **Cancel Stay (`POST /api/stays/{id}/cancel`)**
   - Not found -> `404`. Not `BOOKED` (`CANCELLED`/`COMPLETED`) -> `409`.
   - Keep row in MySQL; update `status = CANCELLED`; return `200`.

### Problem 2: Reschedule & History
- **Reschedule (`POST /api/stays/{id}/reschedule`)** with `{ "newDate": "YYYY-MM-DD" }`:
  - Not found -> `404`. Not `BOOKED` -> `409`.
  - `newDate` invalid/missing/`< TODAY`/`== current checkInDate` -> `400`.
  - `rescheduleCount >= 2` -> `409`.
  - `daysBefore = ChronoUnit.DAYS.between(TODAY, oldCheckInDate)`:
    - `< 0` -> `409` (overdue).
    - `0` -> `30%` of `totalPrice` (rounded to int).
    - `1` or `2` -> `15%` of `totalPrice` (rounded to int).
    - `>= 3` -> `0` VND.
  - Capacity on `(newDate, stay.kennelType)` with `BOOKED >= 4` -> `409` (`SMALL` and `LARGE` tracked separately).
  - Update `checkInDate`, `rescheduleCount += 1`, `totalFee += fee`, persist `RescheduleLog` in MySQL.
  - Return `200` with `{ stay, fee, history }`.
- **History (`GET /api/stays/{id}/reschedules`)**: Return persisted reschedule logs for `id` (`404` if stay missing).

### Problem 3: Complete Stay & Daily Report
- **Complete (`POST /api/stays/{id}/complete`)** with `{ "loyaltyCode": "..." }` (optional):
  - Not found -> `404`. Not `BOOKED` -> `409`.
  - `loyaltyCode`:
    - Blank/null -> `discount = 0`.
    - `"PAW10"` -> requires `nights >= 2` (else `400`); `discount = min(100000, round(totalPrice * 0.10))`.
    - Any other code -> `400`.
  - `finalAmount = totalPrice + totalFee - discount`.
  - Update `status = COMPLETED`, persist `discount` and `finalAmount`, return `200`.
  - Completed stays cannot be cancelled or rescheduled (`409`).
- **Daily Report (`GET /api/reports/daily?date=YYYY-MM-DD`)**:
  - Missing or invalid strict date -> `400`.
  - Capacity (`BOOKED` on `date`): `SMALL` (used / remaining / 4) and `LARGE` (used / remaining / 4).
  - Revenue (`COMPLETED` with `checkInDate == date`): `completedCount`, `totalOriginalPrice`, `totalRescheduleFee`, `totalDiscount`, `totalFinalAmount`.

## 3. Out of Scope
- User authentication / role-based access control.
- Multi-night overlapping capacity calculation (capacity is checked per `check_in_date` as specified).
- External payment gateway integration.
- Modifying `../sample-agent.diff` or reading `.env`.
