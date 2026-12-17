# PHIẾU NỘP BÀI – HACKATHON 01 (150 PHÚT)

- **Mã đề:** 01
- **Họ và tên:** Triệu Quốc Bình
- **Lớp:** HN-KS24-CNTT2
- **Link repository GitHub:** https://github.com/Binhcool4/CNTT2-ATDD-Hackathon01
- **Hệ điều hành:** Windows
- **Phiên bản Java, Gradle, Node:** Java 17.0.18, Gradle 9.0.0 (wrapper), Node v26.13.0 / npm 11.20.0

---

## 1. Tóm tắt quy trình AI-Driven & Tài liệu trong repository
Liệt kê đường dẫn các tệp quy ước, phân tích/đặc tả và kế hoạch bạn đã tạo trong repository:

```text
- docs/CONVENTIONS.md : Quy ước dự án (Java 17/Spring Boot 3, strict date uuuu-MM-dd, format lỗi {"error": "..."}, mã HTTP 200/201/400/404/409, PAWCARE_TODAY=2026-12-20, bảo mật .env & kỷ luật Git).
- docs/SPEC.md        : Đặc tả yêu cầu Vấn đề 1-3, các trường hợp biên (tìm " milo ", ngày 2026-02-31, sức chứa 4/loại chuồng, giới hạn 2 lần đổi, PAW10 >= 2 đêm trần 100.000) và phạm vi không làm.
- docs/PLAN.md        : Kế hoạch chia 4 milestone kiểm chứng được theo từng bước.
```

---

## 2. Bằng chứng chạy thật – Vấn đề 1 (Quản lý đơn cốt lõi: Danh sách, Lọc, Tạo đơn, Huỷ đơn)
Dán đầu vào và kết quả chạy thực tế (cả ca thành công lẫn ca lỗi biên như tìm `" milo "`, trạng thái sai, đầy 4 chuồng, huỷ đơn đã huỷ):

```text
Kiểm chứng bằng `.\gradlew.bat test --no-daemon` (`PawCareIntegrationTest.problem1_listFilterCreateCancelAndEdgeCases()`, H2 MODE=MySQL, PAWCARE_TODAY=2026-12-20, 9 đơn mẫu từ init.sql — PASSED 0.091s):

1. GET /api/stays
   -> 200 OK: Trả về đủ 9 đơn sắp xếp tăng dần theo id ($[0].petName == "Milo").
2. GET /api/stays?petName=%20milo%20 (" milo ")
   -> 200 OK: Trả về 1 đơn ($[0].petName == "Milo").
3. GET /api/stays?status=UNKNOWN
   -> 400 Bad Request: {"error": "Invalid status. Allowed values: BOOKED, CANCELLED, COMPLETED"}
4. POST /api/stays {"petName":"Corgi","ownerName":"An","kennelType":"LARGE","checkInDate":"2026-12-26","nights":3}
   -> 201 Created: totalPrice = 750000, status = "BOOKED".
5. POST /api/stays với checkInDate="2026-02-31" -> 400 Bad Request.
   POST /api/stays với checkInDate="2026-12-19" (< TODAY) -> 400 Bad Request.
   POST /api/stays với nights=31 -> 400 Bad Request.
6. POST /api/stays {"petName":"Poodle","ownerName":"Binh","kennelType":"SMALL","checkInDate":"2026-12-26","nights":1}
   -> 409 Conflict (đã đủ 4 đơn BOOKED loại SMALL ngày 2026-12-26).
7. POST /api/stays/{miloId}/cancel
   -> 200 OK: status = "CANCELLED" (giữ nguyên dòng trong DB).
8. POST /api/stays/{kikiId}/cancel (đang CANCELLED) & POST /api/stays/{maxId}/cancel (đang COMPLETED)
   -> 409 Conflict.
```

---

## 3. Bằng chứng chạy thật – Vấn đề 2 (Đổi ngày nhận chuồng & Lịch sử đổi lịch)
Dán đầu vào và kết quả chạy thực tế (phí 0%, phí 15%, phí 30%, chặn lần 3, chặn đầy 4 chỗ cùng loại, lịch sử đổi):

```text
Kiểm chứng bằng `.\gradlew.bat test --no-daemon` (`PawCareIntegrationTest.problem2_rescheduleFeesLimitsCapacityAndHistory()`, PAWCARE_TODAY=2026-12-20 — PASSED 1.331s):

1. Phí 0% (>= 3 ngày): POST /api/stays/{miloId}/reschedule {"newDate":"2026-12-27"} (ngày cũ 2026-12-25, báo trước 5 ngày)
   -> 200 OK: fee = 0, stay.rescheduleCount = 1, history.length = 1.
2. Phí 15% (1-2 ngày): POST /api/stays/{bongId}/reschedule {"newDate":"2026-12-29"} (ngày cũ 2026-12-22, báo trước 2 ngày, totalPrice=600000)
   -> 200 OK: fee = 90000, stay.totalFee = 90000.
3. Phí 30% (0 ngày) & tách riêng SMALL/LARGE: POST /api/stays/{luckyId}/reschedule {"newDate":"2026-12-26"} (Lucky LARGE, ngày cũ 2026-12-20, báo trước 0 ngày, totalPrice=500000)
   -> 200 OK: fee = 150000, stay.checkInDate = "2026-12-26" (2026-12-26 đã đầy 4 SMALL nhưng LARGE vẫn còn trống).
4. Chặn đầy 4 chỗ cùng loại: POST /api/stays/{miloId}/reschedule {"newDate":"2026-12-26"} (Milo SMALL)
   -> 409 Conflict.
5. Chặn lần thứ 3: Milo đổi lần 2 sang "2026-12-28" -> 200 OK (rescheduleCount=2, history.length=2); đổi lần 3 sang "2026-12-29" -> 409 Conflict.
6. Ngày trùng ngày cũ / ngày quá khứ -> 400 Bad Request; đơn CANCELLED (Kiki) -> 409 Conflict.
```

---

## 4. Bằng chứng chạy thật – Vấn đề 3 (Hoàn tất đơn với PAW10 & Báo cáo theo ngày)
Dán đầu vào và kết quả chạy thực tế (hoàn tất đơn #2 có PAW10, từ chối mã sai/đơn 1 đêm, báo cáo ngày 2026-12-29 & 2026-12-26):

```text
Kiểm chứng bằng `.\gradlew.bat test --no-daemon` (`PawCareIntegrationTest.problem3_completeStayWithPaw10AndDailyReport()` — PASSED 0.179s):

1. Đổi lịch Bong (#2) sang 2026-12-29 (fee=90000), sau đó POST /api/stays/{bongId}/complete {"loyaltyCode":"PAW10"}
   -> 200 OK: status = "COMPLETED", discount = 60000 (10% của 600000), finalAmount = 630000 (600000 + 90000 - 60000).
2. Chặn huỷ/đổi sau COMPLETED: POST /api/stays/{bongId}/cancel -> 409 Conflict; POST /api/stays/{bongId}/reschedule -> 409 Conflict.
3. Từ chối mã sai / đơn < 2 đêm: Tạo đơn Nemo (1 đêm), complete với "PAW10" -> 400 Bad Request; complete với "BADCODE" -> 400 Bad Request.
4. Báo cáo ngày 2026-12-29: GET /api/reports/daily?date=2026-12-29
   -> 200 OK: completedCount=1, totalOriginalPrice=600000, totalRescheduleFee=90000, totalDiscount=60000, totalFinalAmount=630000.
5. Báo cáo ngày 2026-12-26: GET /api/reports/daily?date=2026-12-26
   -> 200 OK: smallCapacity={used:4, remaining:0, total:4}, largeCapacity={used:0, remaining:4, total:4}.
6. Thiếu hoặc sai ngày: GET /api/reports/daily -> 400 Bad Request; GET /api/reports/daily?date=2026-02-31 -> 400 Bad Request.
```

---

## 5. Phản biện mã agent – Vấn đề 4 (`sample-agent.diff`)

| STT | Vị trí / Đoạn mã lỗi | Hậu quả khi chạy thực tế | Cách sửa đúng |
|---|---|---|---|
| 1 | `StayService.cancelStay(Long stayId)` (dòng 9–11 của diff): Agent đã xoá khối `if (stay.getStatus() != StayStatus.BOOKED) { throw new ApiException(HttpStatus.CONFLICT, ...); }`. | Các đơn đã `CANCELLED` hoặc đã `COMPLETED` vẫn bị huỷ lại với mã `200 OK` thay vì trả `409 Conflict`, làm ghi đè trạng thái đơn đã hoàn tất thành `CANCELLED` và sai lệch báo cáo doanh thu. | Khôi phục kiểm tra trạng thái trước khi đổi sang `CANCELLED`: `if (stay.getStatus() != StayStatus.BOOKED) { throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled"); }`. |
| 2 | `StayService.rescheduleStay` (dòng 27–28 của diff): `long usedCapacity = stayRepository.countByCheckInDateAndStatus(newDate, StayStatus.BOOKED);` | Đếm gộp toàn bộ đơn `BOOKED` của cả `SMALL` và `LARGE` thay vì tách riêng theo loại chuồng. Ví dụ ngày `2026-12-26` đã đủ 4 đơn `SMALL` nhưng `LARGE` còn trống 4 chỗ, khi đổi lịch đơn `LARGE` sang `2026-12-26` sẽ bị chặn nhầm `409 Conflict`. | Dùng truy vấn lọc theo cả loại chuồng: `stayRepository.countByCheckInDateAndKennelTypeAndStatus(newDate, stay.getKennelType(), StayStatus.BOOKED)`. |
| 3 | `StayService.rescheduleStay` (dòng 32 của diff): `long daysBefore = ChronoUnit.DAYS.between(stay.getCheckInDate(), newDate);` | Tính số ngày báo trước giữa ngày cũ (`stay.getCheckInDate()`) và `newDate` thay vì giữa `TODAY` (`PAWCARE_TODAY`) và ngày cũ. Hậu quả: đơn nhận chuồng ngay `TODAY` (0 ngày báo trước, đáng lẽ thu phí 30%) nếu dời sang 5 ngày sau sẽ bị tính phí 0 VND; đơn quá hạn (`oldDate < TODAY`) cũng không bị chặn `409`, và đổi về ngày sớm hơn cho ra số âm `daysBefore < 0`. (Ngoài ra diff cũng chưa lưu `RescheduleLog` vào MySQL mà trả `List.of()`). | Tính `long daysBefore = ChronoUnit.DAYS.between(today, stay.getCheckInDate());`, chặn `daysBefore < 0` bằng `409 Conflict`, kiểm tra `newDate` không trước `today` và khác ngày cũ (`400`), đồng thời lưu `RescheduleLog` vào bảng `reschedule_logs`. |

---

## 6. Rà soát thay đổi, Build React & Lịch sử Git
Dán kết quả `git log --oneline`, `git diff --stat` (hoặc `git log --stat -n 3`), `git status` và kết quả `npm run build` ở `frontend/`:

```text
> git log --oneline
071a777 feat: connect React frontend for stays, reschedule, completion, and daily report
1cd01bf feat: implement MySQL schema, backend APIs, and integration tests
489cebc docs: add project conventions, spec, and implementation plan
435d26c chore: initial starter kit baseline

> git diff --stat 435d26c..HEAD
 backend/build.gradle                               |   2 +
 .../com/pawcare/controller/ReportController.java   |  24 ++
 .../com/pawcare/controller/StayController.java     |  64 ++++
 .../java/com/pawcare/dto/CompleteStayRequest.java  |   3 +
 .../java/com/pawcare/dto/CreateStayRequest.java    |   4 +
 .../java/com/pawcare/dto/DailyReportResponse.java  |  14 +
 .../java/com/pawcare/dto/RescheduleRequest.java    |   3 +
 .../java/com/pawcare/dto/RescheduleResponse.java   |   7 +
 .../main/java/com/pawcare/entity/KennelType.java   |  16 +
 .../java/com/pawcare/entity/RescheduleLog.java     |  91 +++++
 backend/src/main/java/com/pawcare/entity/Stay.java | 151 ++++++++
 .../main/java/com/pawcare/entity/StayStatus.java   |   7 +
 .../java/com/pawcare/exception/ApiException.java   |  17 +
 .../pawcare/exception/GlobalExceptionHandler.java  |  39 +++
 .../repository/RescheduleLogRepository.java        |  10 +
 .../com/pawcare/repository/StayRepository.java     |  16 +
 .../java/com/pawcare/service/ReportService.java    |  62 ++++
 .../main/java/com/pawcare/service/StayService.java | 239 +++++++++++++
 .../src/main/java/com/pawcare/util/DateUtils.java  |  28 ++
 .../java/com/pawcare/PawCareIntegrationTest.java  | 311 +++++++++++++++++
 .../src/test/resources/application-test.properties |   6 +
 database/init.sql                                  |  15 +
 docs/CONVENTIONS.md                                |  32 ++
 docs/PLAN.md                                       |  17 +
 docs/SPEC.md                                       |  58 ++++
 frontend/src/App.jsx                               | 379 +++++++++++++++++++--
 frontend/src/styles.css                            |  22 +-
 27 files changed, 1609 insertions(+), 28 deletions(-)

> git status --short
(clean - no uncommitted files, .env / build / node_modules ignored)

> npm run build (in frontend/)
vite v5.4.21 building for production...
✓ 31 modules transformed.
dist/index.html                   0.42 kB │ gzip:  0.28 kB
dist/assets/index-BPjk5j8w.css    1.69 kB │ gzip:  0.68 kB
dist/assets/index-BdFiwO8N.js   152.43 kB │ gzip: 48.68 kB
✓ built in 488ms
```
