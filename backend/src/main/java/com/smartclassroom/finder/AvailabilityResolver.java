package com.smartclassroom.finder;

public final class AvailabilityResolver {
 private AvailabilityResolver() {}
 /** A date override takes precedence; absent both records, availability remains unknown (null). */
 public static Boolean resolve(Boolean dateOverride, Boolean weeklySchedule) {
  return dateOverride != null ? dateOverride : weeklySchedule;
 }
}
