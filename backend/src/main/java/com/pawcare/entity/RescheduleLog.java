package com.pawcare.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "reschedule_logs")
public class RescheduleLog {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "stay_id", nullable = false)
  private Stay stay;

  @Column(name = "old_date", nullable = false)
  private LocalDate oldDate;

  @Column(name = "new_date", nullable = false)
  private LocalDate newDate;

  @Column(name = "days_before", nullable = false)
  private Integer daysBefore;

  @Column(nullable = false)
  private Integer fee;

  @Column(name = "rescheduled_at", nullable = false)
  private LocalDate rescheduledAt;

  public RescheduleLog() {}

  public RescheduleLog(
      Stay stay,
      LocalDate oldDate,
      LocalDate newDate,
      Integer daysBefore,
      Integer fee,
      LocalDate rescheduledAt) {
    this.stay = stay;
    this.oldDate = oldDate;
    this.newDate = newDate;
    this.daysBefore = daysBefore;
    this.fee = fee;
    this.rescheduledAt = rescheduledAt;
  }

  public Long getId() {
    return id;
  }

  public Stay getStay() {
    return stay;
  }

  public Long getStayId() {
    return stay != null ? stay.getId() : null;
  }

  public LocalDate getOldDate() {
    return oldDate;
  }

  public LocalDate getNewDate() {
    return newDate;
  }

  public Integer getDaysBefore() {
    return daysBefore;
  }

  public Integer getFee() {
    return fee;
  }

  public LocalDate getRescheduledAt() {
    return rescheduledAt;
  }
}
