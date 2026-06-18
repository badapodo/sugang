package badapodo.sugang.config;

import badapodo.sugang.service.ScheduleCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class SugangPreWarmer implements ApplicationRunner {

    private final ScheduleCacheService scheduleCacheService;

    @Value("${sugang.prewarm.enabled:false}")
    private boolean enabled;

    @Override
    public void run(ApplicationArguments args) {
        if (enabled) {
            log.info("Sugang Cache Pre-warming is enabled. Starting...");
            try {
                scheduleCacheService.preWarmCourseCache();
            } catch (Exception e) {
                log.error("Failed to pre-warm sugang cache", e);
            }
        } else {
            log.info("Sugang Cache Pre-warming is disabled.");
        }
    }
}
