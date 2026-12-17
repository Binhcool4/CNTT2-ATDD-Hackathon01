package com.pawcare;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pawcare.entity.KennelType;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.repository.RescheduleLogRepository;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PawCareIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private StayRepository stayRepository;
  @Autowired private RescheduleLogRepository rescheduleLogRepository;

  private Long miloId;
  private Long bongId;
  private Long luckyId;
  private Long kikiId;
  private Long maxId;

  @BeforeEach
  void seedDatabase() {
    rescheduleLogRepository.deleteAll();
    stayRepository.deleteAll();

    Stay s1 = stay("Milo", "Nguyen Minh Anh", KennelType.SMALL, "2026-12-25", 2, 400000, StayStatus.BOOKED);
    Stay s2 = stay("Bong", "Tran Quoc Bao", KennelType.SMALL, "2026-12-22", 3, 600000, StayStatus.BOOKED);
    Stay s3 = stay("Lucky", "Le Thu Ha", KennelType.LARGE, "2026-12-20", 2, 500000, StayStatus.BOOKED);
    Stay s4 = stay("Kiki", "Pham Gia Huy", KennelType.SMALL, "2026-12-28", 1, 200000, StayStatus.CANCELLED);
    Stay s5 = stay("Max", "Do Hai Nam", KennelType.LARGE, "2026-12-15", 2, 500000, StayStatus.COMPLETED);
    Stay s6 = stay("Su", "Vo Lan Chi", KennelType.SMALL, "2026-12-26", 1, 200000, StayStatus.BOOKED);
    Stay s7 = stay("Bi", "Hoang Duc Anh", KennelType.SMALL, "2026-12-26", 1, 200000, StayStatus.BOOKED);
    Stay s8 = stay("Na", "Bui Thanh Mai", KennelType.SMALL, "2026-12-26", 1, 200000, StayStatus.BOOKED);
    Stay s9 = stay("Xoai", "Dang Quang Vinh", KennelType.SMALL, "2026-12-26", 1, 200000, StayStatus.BOOKED);

    List<Stay> saved = stayRepository.saveAll(List.of(s1, s2, s3, s4, s5, s6, s7, s8, s9));
    miloId = saved.get(0).getId();
    bongId = saved.get(1).getId();
    luckyId = saved.get(2).getId();
    kikiId = saved.get(3).getId();
    maxId = saved.get(4).getId();
  }

  private Stay stay(
      String pet,
      String owner,
      KennelType type,
      String date,
      int nights,
      int price,
      StayStatus status) {
    Stay s = new Stay();
    s.setPetName(pet);
    s.setOwnerName(owner);
    s.setKennelType(type);
    s.setCheckInDate(LocalDate.parse(date));
    s.setNights(nights);
    s.setTotalPrice(price);
    s.setStatus(status);
    return s;
  }

  @Test
  void problem1_listFilterCreateCancelAndEdgeCases() throws Exception {
    // 1. List all sorted by id
    mockMvc.perform(get("/api/stays"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(9)))
        .andExpect(jsonPath("$[0].petName", is("Milo")));

    // 2. Filter by petName with whitespace & case-insensitive: " milo "
    mockMvc.perform(get("/api/stays").param("petName", " milo "))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].petName", is("Milo")));

    // 3. Invalid status -> 400
    mockMvc.perform(get("/api/stays").param("status", "UNKNOWN"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").exists());

    // 4. Create valid LARGE stay -> 201, totalPrice = 250000 * 3 = 750000
    mockMvc.perform(
            post("/api/stays")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"petName":"Corgi","ownerName":"An","kennelType":"LARGE","checkInDate":"2026-12-26","nights":3}
                    """))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.totalPrice", is(750000)))
        .andExpect(jsonPath("$.status", is("BOOKED")));

    // 5. Invalid calendar date 2026-02-31 -> 400
    mockMvc.perform(
            post("/api/stays")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"petName":"A","ownerName":"B","kennelType":"SMALL","checkInDate":"2026-02-31","nights":1}
                    """))
        .andExpect(status().isBadRequest());

    // 6. Past date < TODAY -> 400
    mockMvc.perform(
            post("/api/stays")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"petName":"A","ownerName":"B","kennelType":"SMALL","checkInDate":"2026-12-19","nights":1}
                    """))
        .andExpect(status().isBadRequest());

    // 7. Nights out of range -> 400
    mockMvc.perform(
            post("/api/stays")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"petName":"A","ownerName":"B","kennelType":"SMALL","checkInDate":"2026-12-24","nights":31}
                    """))
        .andExpect(status().isBadRequest());

    // 8. Full capacity SMALL on 2026-12-26 (4 BOOKED already) -> 409
    mockMvc.perform(
            post("/api/stays")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"petName":"Poodle","ownerName":"Binh","kennelType":"SMALL","checkInDate":"2026-12-26","nights":1}
                    """))
        .andExpect(status().isConflict());

    // 9. Cancel BOOKED stay -> 200, row kept in DB
    mockMvc.perform(post("/api/stays/" + miloId + "/cancel"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status", is("CANCELLED")));

    // 10. Cancel already CANCELLED or COMPLETED -> 409
    mockMvc.perform(post("/api/stays/" + kikiId + "/cancel"))
        .andExpect(status().isConflict());
    mockMvc.perform(post("/api/stays/" + maxId + "/cancel"))
        .andExpect(status().isConflict());
  }

  @Test
  void problem2_rescheduleFeesLimitsCapacityAndHistory() throws Exception {
    // 1. Milo (2026-12-25, daysBefore=5 >= 3) -> 0% fee (0 VND)
    mockMvc.perform(
            post("/api/stays/" + miloId + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-27\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fee", is(0)))
        .andExpect(jsonPath("$.stay.rescheduleCount", is(1)))
        .andExpect(jsonPath("$.history", hasSize(1)));

    // 2. Bong (2026-12-22, daysBefore=2, 15% of 600000 = 90000) -> 90000 VND
    mockMvc.perform(
            post("/api/stays/" + bongId + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-29\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fee", is(90000)))
        .andExpect(jsonPath("$.stay.totalFee", is(90000)));

    // 3. Lucky (LARGE, 2026-12-20, daysBefore=0, 30% of 500000 = 150000) to 2026-12-26 (full for SMALL, open for LARGE)
    mockMvc.perform(
            post("/api/stays/" + luckyId + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-26\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fee", is(150000)))
        .andExpect(jsonPath("$.stay.checkInDate", is("2026-12-26")));

    // 4. Milo tries rescheduling to full SMALL date 2026-12-26 -> 409
    mockMvc.perform(
            post("/api/stays/" + miloId + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-26\"}"))
        .andExpect(status().isConflict());

    // 5. Milo 2nd reschedule to 2026-12-28 -> 200; 3rd reschedule -> 409
    mockMvc.perform(
            post("/api/stays/" + miloId + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-28\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.stay.rescheduleCount", is(2)))
        .andExpect(jsonPath("$.history", hasSize(2)));

    mockMvc.perform(
            post("/api/stays/" + miloId + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-29\"}"))
        .andExpect(status().isConflict());

    // 6. Same date or past date -> 400; non-BOOKED -> 409
    mockMvc.perform(
            post("/api/stays/" + bongId + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-29\"}"))
        .andExpect(status().isBadRequest());
    mockMvc.perform(
            post("/api/stays/" + bongId + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-19\"}"))
        .andExpect(status().isBadRequest());
    mockMvc.perform(
            post("/api/stays/" + kikiId + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-30\"}"))
        .andExpect(status().isConflict());
  }

  @Test
  void problem3_completeStayWithPaw10AndDailyReport() throws Exception {
    // Reschedule Bong (#2) to 2026-12-29 with 90000 fee, then complete with PAW10 (10% of 600000 = 60000)
    mockMvc.perform(
            post("/api/stays/" + bongId + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-29\"}"))
        .andExpect(status().isOk());

    mockMvc.perform(
            post("/api/stays/" + bongId + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loyaltyCode\":\"PAW10\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status", is("COMPLETED")))
        .andExpect(jsonPath("$.discount", is(60000)))
        .andExpect(jsonPath("$.finalAmount", is(630000)));

    // Cannot cancel or reschedule COMPLETED stay -> 409
    mockMvc.perform(post("/api/stays/" + bongId + "/cancel")).andExpect(status().isConflict());
    mockMvc.perform(
            post("/api/stays/" + bongId + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-30\"}"))
        .andExpect(status().isConflict());

    // Invalid loyalty code or PAW10 on 1-night stay -> 400
    MvcResult created1Night =
        mockMvc.perform(
                post("/api/stays")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"petName":"Nemo","ownerName":"Linh","kennelType":"SMALL","checkInDate":"2026-12-30","nights":1}
                        """))
            .andExpect(status().isCreated())
            .andReturn();
    String body = created1Night.getResponse().getContentAsString();
    long nemoId = Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));

    mockMvc.perform(
            post("/api/stays/" + nemoId + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loyaltyCode\":\"PAW10\"}"))
        .andExpect(status().isBadRequest());

    mockMvc.perform(
            post("/api/stays/" + nemoId + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loyaltyCode\":\"BADCODE\"}"))
        .andExpect(status().isBadRequest());

    // Daily report 2026-12-29: completedCount=1, original=600000, fee=90000, discount=60000, final=630000
    mockMvc.perform(get("/api/reports/daily").param("date", "2026-12-29"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completedCount", is(1)))
        .andExpect(jsonPath("$.totalOriginalPrice", is(600000)))
        .andExpect(jsonPath("$.totalRescheduleFee", is(90000)))
        .andExpect(jsonPath("$.totalDiscount", is(60000)))
        .andExpect(jsonPath("$.totalFinalAmount", is(630000)));

    // Daily report 2026-12-26: SMALL used=4, remaining=0; LARGE used=0, remaining=4
    mockMvc.perform(get("/api/reports/daily").param("date", "2026-12-26"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.smallCapacity.used", is(4)))
        .andExpect(jsonPath("$.smallCapacity.remaining", is(0)))
        .andExpect(jsonPath("$.largeCapacity.used", is(0)))
        .andExpect(jsonPath("$.largeCapacity.remaining", is(4)));

    // Missing or invalid date -> 400
    mockMvc.perform(get("/api/reports/daily")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/reports/daily").param("date", "2026-02-31"))
        .andExpect(status().isBadRequest());
  }
}
