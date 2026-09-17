package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.service.CalligraphyCourseCatalogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile("!test")
@RequiredArgsConstructor
public class CourseCatalogStartupSynchronizer {

    private final CalligraphyCourseCatalogService catalogService;

    @EventListener(ApplicationReadyEvent.class)
    public void synchronizeAfterStartup() {
        try {
            if (catalogService.synchronizeCatalog()) {
                log.info("Calligraphy course catalog snapshot refreshed");
            } else {
                log.warn("Calligraphy course catalog was not refreshed; serving the last successful snapshot");
            }
        } catch (RuntimeException exception) {
            log.error("Calligraphy course catalog response was invalid; keeping the last successful snapshot", exception);
        }
    }
}
