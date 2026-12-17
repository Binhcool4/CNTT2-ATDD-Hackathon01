package com.pawcare.service;

import com.pawcare.dto.DailyReportResponse;
import com.pawcare.dto.DailyReportResponse.KennelCapacity;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.repository.StayRepository;
import com.pawcare.util.DateUtils;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ReportService {

  private final StayRepository stayRepository;

  public ReportService(StayRepository stayRepository) {
    this.stayRepository = stayRepository;
  }

  public DailyReportResponse getDailyReport(String rawDate) {
    LocalDate date = DateUtils.parseStrictDate(rawDate, "date");

    int smallUsed =
        (int)
            stayRepository.countByCheckInDateAndKennelTypeAndStatus(
                date, KennelType.SMALL, StayStatus.BOOKED);
    int largeUsed =
        (int)
            stayRepository.countByCheckInDateAndKennelTypeAndStatus(
                date, KennelType.LARGE, StayStatus.BOOKED);

    int totalCapacity = StayService.MAX_CAPACITY_PER_TYPE;
    KennelCapacity smallCapacity =
        new KennelCapacity(smallUsed, Math.max(0, totalCapacity - smallUsed), totalCapacity);
    KennelCapacity largeCapacity =
        new KennelCapacity(largeUsed, Math.max(0, totalCapacity - largeUsed), totalCapacity);

    List<Stay> completedStays =
        stayRepository.findByCheckInDateAndStatus(date, StayStatus.COMPLETED);

    int totalOriginalPrice = completedStays.stream().mapToInt(Stay::getTotalPrice).sum();
    int totalRescheduleFee = completedStays.stream().mapToInt(Stay::getTotalFee).sum();
    int totalDiscount = completedStays.stream().mapToInt(Stay::getDiscount).sum();
    int totalFinalAmount =
        completedStays.stream()
            .mapToInt(s -> s.getFinalAmount() != null ? s.getFinalAmount() : 0)
            .sum();

    return new DailyReportResponse(
        date.toString(),
        smallCapacity,
        largeCapacity,
        completedStays.size(),
        totalOriginalPrice,
        totalRescheduleFee,
        totalDiscount,
        totalFinalAmount);
  }
}
