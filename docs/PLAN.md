# Implementation Plan

1. **Step 1 – Baseline & Planning (Milestone 1)**
   - Create base Git commit of untouched starter kit.
   - Author `docs/CONVENTIONS.md`, `docs/SPEC.md`, and `docs/PLAN.md`.
2. **Step 2 – Database & Backend (Milestone 2)**
   - Update `database/init.sql` schema (`stays` columns + `reschedule_logs` table) preserving the 9 seed rows.
   - Implement `entity`, `repository`, `dto`, `exception`, `service`, and `controller` layers for Problems 1, 2, and 3.
   - Verify compilation and automated integration tests via `./gradlew.bat test`.
3. **Step 3 – Frontend React Integration (Milestone 3)**
   - Wire `frontend/src/App.jsx` to `/api/stays`, `/api/stays/{id}/cancel`, `/api/stays/{id}/reschedule`, `/api/stays/{id}/reschedules`, `/api/stays/{id}/complete`, and `/api/reports/daily`.
   - Support creating stays, filtering, cancelling, rescheduling, viewing reschedule history, completing with optional `PAW10`, and viewing daily capacity/revenue reports.
   - Verify `npm run build` passes with zero errors.
4. **Step 4 – Verification, Code Review & Submission (Milestone 4)**
   - Run real API/service verification covering all success and edge-case scenarios of Problems 1, 2, and 3.
   - Analyze the 3 bugs in `../sample-agent.diff` (Problem 4).
   - Fill `../submission.md` with real test outputs, diff review (`git diff --stat`), and Git history.
