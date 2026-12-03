package com.dbu.noncafe.cafe;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Polls the outbox. Only exists when a Cafe adapter is enabled (app.cafe.mode=mock today). */
@Component
@ConditionalOnProperty(name = "app.cafe.mode", havingValue = "mock")
public class CafeSyncWorker {
    private static final Logger log = LoggerFactory.getLogger(CafeSyncWorker.class);
    private final CafeSyncService service;

    public CafeSyncWorker(CafeSyncService service) {
        this.service = service;
    }

    @Scheduled(fixedDelay = 5000, initialDelay = 10000)
    void tick() {
        try {
            service.processDue();
        } catch (RuntimeException e) {
            log.error("Cafe sync tick failed", e);
        }
    }
}
