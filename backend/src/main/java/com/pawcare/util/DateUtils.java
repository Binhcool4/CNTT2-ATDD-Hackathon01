package com.pawcare.util;

import com.pawcare.exception.ApiException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import org.springframework.http.HttpStatus;

public final class DateUtils {

  private static final DateTimeFormatter STRICT_ISO_DATE =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

  private DateUtils() {}

  public static LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || rawDate.trim().isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is required");
    }
    try {
      return LocalDate.parse(rawDate.trim(), STRICT_ISO_DATE);
    } catch (DateTimeParseException ex) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, fieldName + " must be a valid date in YYYY-MM-DD format");
    }
  }
}
