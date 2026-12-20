package kg.savebite.api.shared;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {
    /** Все сервисы берут время отсюда, чтобы тесты могли подменить часы. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
