package com.pawcare.service;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.RescheduleRequest;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.RescheduleLog;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.exception.ApiException;
import com.pawcare.repository.RescheduleLogRepository;
import com.pawcare.repository.StayRepository;
import com.pawcare.util.DateUtils;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StayService {

  public static final int MAX_CAPACITY_PER_TYPE = 4;
  private static final int MAX_RESCHEDULE_COUNT = 2;
  private static final int MAX_NIGHTS = 30;
  private static final int PAW10_MIN_NIGHTS = 2;
  private static final int PAW10_MAX_DISCOUNT = 100_000;

  private final StayRepository stayRepository;
  private final RescheduleLogRepository rescheduleLogRepository;
  private final LocalDate today;

  public StayService(
      StayRepository stayRepository,
      RescheduleLogRepository rescheduleLogRepository,
      @Value("${pawcare.today:2026-12-20}") String configuredToday) {
    this.stayRepository = stayRepository;
    this.rescheduleLogRepository = rescheduleLogRepository;
    this.today = DateUtils.parseStrictDate(configuredToday, "pawcare.today");
  }

  public List<Stay> listStays(String petName, String status) {
    StayStatus statusFilter = parseOptionalStatus(status);
    String petQuery = petName == null ? "" : petName.trim().toLowerCase(Locale.ROOT);

    return stayRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
        .filter(
            stay ->
                petQuery.isEmpty()
                    || stay.getPetName().toLowerCase(Locale.ROOT).contains(petQuery))
        .filter(stay -> statusFilter == null || stay.getStatus() == statusFilter)
        .toList();
  }

  @Transactional
  public Stay createStay(CreateStayRequest request) {
    if (request == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Request body is required");
    }
    String petName = requireNonBlank(request.petName(), "petName");
    String ownerName = requireNonBlank(request.ownerName(), "ownerName");
    KennelType kennelType = parseKennelType(request.kennelType());
    LocalDate checkInDate = DateUtils.parseStrictDate(request.checkInDate(), "checkInDate");
    if (checkInDate.isBefore(today)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "checkInDate must not be earlier than " + today);
    }
    if (request.nights() == null || request.nights() < 1 || request.nights() > MAX_NIGHTS) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "nights must be an integer between 1 and " + MAX_NIGHTS);
    }

    ensureCapacityAvailable(checkInDate, kennelType);

    Stay stay = new Stay();
    stay.setPetName(petName);
    stay.setOwnerName(ownerName);
    stay.setKennelType(kennelType);
    stay.setCheckInDate(checkInDate);
    stay.setNights(request.nights());
    stay.setTotalPrice(kennelType.getPricePerNight() * request.nights());
    stay.setRescheduleCount(0);
    stay.setTotalFee(0);
    stay.setDiscount(0);
    stay.setFinalAmount(null);
    stay.setStatus(StayStatus.BOOKED);
    return stayRepository.save(stay);
  }

  @Transactional
  public Stay cancelStay(Long stayId) {
    Stay stay = findStayOrThrow(stayId);
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled");
    }
    stay.setStatus(StayStatus.CANCELLED);
    return stayRepository.save(stay);
  }

  @Transactional
  public RescheduleResponse rescheduleStay(Long stayId, RescheduleRequest request) {
    Stay stay = findStayOrThrow(stayId);
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be rescheduled");
    }
    String rawNewDate = request == null ? null : request.newDate();
    LocalDate newDate = DateUtils.parseStrictDate(rawNewDate, "newDate");
    if (newDate.isBefore(today)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newDate must not be earlier than " + today);
    }
    if (newDate.equals(stay.getCheckInDate())) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "newDate must be different from current checkInDate");
    }
    if (stay.getRescheduleCount() >= MAX_RESCHEDULE_COUNT) {
      throw new ApiException(
          HttpStatus.CONFLICT, "Maximum reschedule limit (" + MAX_RESCHEDULE_COUNT + ") reached");
    }

    long daysBefore = ChronoUnit.DAYS.between(today, stay.getCheckInDate());
    if (daysBefore < 0) {
      throw new ApiException(
          HttpStatus.CONFLICT, "Cannot reschedule a stay past its check-in date");
    }

    ensureCapacityAvailable(newDate, stay.getKennelType());

    int fee = calculateRescheduleFee(stay.getTotalPrice(), daysBefore);
    LocalDate oldDate = stay.getCheckInDate();

    stay.setCheckInDate(newDate);
    stay.setRescheduleCount(stay.getRescheduleCount() + 1);
    stay.setTotalFee(stay.getTotalFee() + fee);
    Stay updatedStay = stayRepository.save(stay);

    RescheduleLog log =
        new RescheduleLog(updatedStay, oldDate, newDate, (int) daysBefore, fee, today);
    rescheduleLogRepository.save(log);

    List<RescheduleLog> history = rescheduleLogRepository.findByStay_IdOrderByIdAsc(stayId);
    return new RescheduleResponse(updatedStay, fee, history);
  }

  public List<RescheduleLog> getRescheduleHistory(Long stayId) {
    findStayOrThrow(stayId);
    return rescheduleLogRepository.findByStay_IdOrderByIdAsc(stayId);
  }

  @Transactional
  public Stay completeStay(Long stayId, CompleteStayRequest request) {
    Stay stay = findStayOrThrow(stayId);
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be completed");
    }

    String code =
        request != null && request.loyaltyCode() != null ? request.loyaltyCode().trim() : "";
    int discount = 0;
    if (!code.isEmpty()) {
      if (!"PAW10".equals(code)) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid loyaltyCode: " + code);
      }
      if (stay.getNights() < PAW10_MIN_NIGHTS) {
        throw new ApiException(
            HttpStatus.BAD_REQUEST,
            "loyaltyCode PAW10 requires at least " + PAW10_MIN_NIGHTS + " nights");
      }
      discount = Math.min(PAW10_MAX_DISCOUNT, (int) Math.round(stay.getTotalPrice() * 0.10));
    }

    int finalAmount = stay.getTotalPrice() + stay.getTotalFee() - discount;
    stay.setDiscount(discount);
    stay.setFinalAmount(finalAmount);
    stay.setStatus(StayStatus.COMPLETED);
    return stayRepository.save(stay);
  }

  private Stay findStayOrThrow(Long stayId) {
    return stayRepository
        .findById(stayId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Stay not found: " + stayId));
  }

  private void ensureCapacityAvailable(LocalDate date, KennelType kennelType) {
    long used =
        stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            date, kennelType, StayStatus.BOOKED);
    if (used >= MAX_CAPACITY_PER_TYPE) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "Kennel capacity full for " + kennelType + " on " + date);
    }
  }

  private static int calculateRescheduleFee(int totalPrice, long daysBefore) {
    if (daysBefore >= 3) {
      return 0;
    }
    if (daysBefore >= 1) {
      return (int) Math.round(totalPrice * 0.15);
    }
    return (int) Math.round(totalPrice * 0.30);
  }

  private static String requireNonBlank(String value, String fieldName) {
    if (value == null || value.trim().isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is required");
    }
    return value.trim();
  }

  private static KennelType parseKennelType(String rawKennelType) {
    String trimmed = requireNonBlank(rawKennelType, "kennelType");
    try {
      return KennelType.valueOf(trimmed.toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "Invalid kennelType. Allowed values: SMALL, LARGE");
    }
  }

  private static StayStatus parseOptionalStatus(String rawStatus) {
    if (rawStatus == null || rawStatus.trim().isEmpty()) {
      return null;
    }
    try {
      return StayStatus.valueOf(rawStatus.trim());
    } catch (IllegalArgumentException ex) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "Invalid status. Allowed values: BOOKED, CANCELLED, COMPLETED");
    }
  }
}
