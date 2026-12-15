package com.shimady.payment.processor.domain.common.housekeeping;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class HousekeepingScheduler {
    private final Set<Housekeeper> housekeepers;

    @Scheduled(cron = "${housekeeping.jobCron}")
    @SchedulerLock(name = "housekeepingJob", lockAtLeastFor = "PT1M")
    public void scheduleHousekeeping() {
        try {
            for (Housekeeper housekeeper : housekeepers) {
                log.debug("Housekeeper {} started", housekeeper.getName());
                housekeeper.clean();
                log.debug("Housekeeper {} finished successfully", housekeeper.getName());
            }
        } catch (Exception e) {
            log.error("Housekeeping failed: ", e);
        }
    }
}
