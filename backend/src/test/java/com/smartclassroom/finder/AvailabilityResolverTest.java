package com.smartclassroom.finder;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AvailabilityResolverTest {
 @Test void dateOverrideTakesPriorityOverWeeklySchedule() {
  assertEquals(Boolean.TRUE, AvailabilityResolver.resolve(true, false));
  assertEquals(Boolean.FALSE, AvailabilityResolver.resolve(false, true));
 }
 @Test void weeklyScheduleAppliesWhenOverrideIsMissing() {
  assertEquals(Boolean.TRUE, AvailabilityResolver.resolve(null, true));
  assertEquals(Boolean.FALSE, AvailabilityResolver.resolve(null, false));
 }
 @Test void missingScheduleDataRemainsUnknown() {
  assertNull(AvailabilityResolver.resolve(null, null));
 }
}
