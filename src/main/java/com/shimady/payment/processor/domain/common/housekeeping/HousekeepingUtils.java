package com.shimady.payment.processor.domain.common.housekeeping;

import lombok.experimental.UtilityClass;
import org.springframework.core.env.Environment;

@UtilityClass
public class HousekeepingUtils {
    private static final int DEFAULT_KEEP_DATA_DAYS = 90;

    public static int getKeepDataDays(Environment environment, String housekeeper) {
        String keepDataDaysProperty = environment.getProperty(
                String.format("housekeeping.%s.keepDataDays", housekeeper), String.valueOf(DEFAULT_KEEP_DATA_DAYS)
        );
        try {
            return Integer.parseInt(keepDataDaysProperty);
        } catch (Exception e) {
            return DEFAULT_KEEP_DATA_DAYS;
        }
    }
}
