package com.tomato.tomato_live.rider;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
public class RiderOfflineScheduler {

    private final RiderRepository riderRepository;

    public RiderOfflineScheduler(RiderRepository riderRepository) {
        this.riderRepository = riderRepository;
    }

    @Scheduled(fixedRate = 10000)
    @Transactional
    public void markOfflineRiders() {

        LocalDateTime cutoff = LocalDateTime.now().minusSeconds(60);

        riderRepository.findAll().forEach(rider -> {

            if (rider.getLastLocationUpdate() == null ||
                    rider.getLastLocationUpdate().isBefore(cutoff)) {

                rider.setAvailable(false);
            }
        });
    }
}