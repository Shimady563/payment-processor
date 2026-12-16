package com.shimady.payment.processor.domain.common.housekeeping;

import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;

import java.time.Clock;
import java.time.ZonedDateTime;

@RequiredArgsConstructor
public abstract class AbstractHousekeeper implements Housekeeper {
    private static final int DEFAULT_KEEP_DATA_DAYS = 90;

    private final Environment environment;
    private final Clock clock;

    public abstract void deleteBefore(ZonedDateTime dateTime);

    @Override
    public void clean() {
        ZonedDateTime dateTime = ZonedDateTime.now(clock).minusDays(getKeepDataDays(environment, getName()));
        deleteBefore(dateTime);
    }

    public int getKeepDataDays(Environment environment, String housekeeper) {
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
