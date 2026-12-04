package de.agiehl;

import de.agiehl.bgg.BggClient;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

@SpringBootApplication
@EnableConfigurationProperties(ReportSettings.class)
public class RundenbuchApplication {
    public static void main(String[] args) {
        SpringApplication.run(RundenbuchApplication.class, args).close();
    }

    @Bean
    BggClient bggClient(ReportSettings settings) {
        if (settings.apiKey() == null || settings.apiKey().isBlank()) {
            throw new IllegalArgumentException("BGG_API_KEY fehlt.");
        }
        return BggClient.of(settings.apiKey());
    }

    @Bean
    Clock reportClock() {
        return Clock.system(ZoneId.of("Europe/Berlin"));
    }

    @Bean
    CommandLineRunner generate(ReportSettings settings, BggClient client, Clock reportClock) {
        return args -> {
            var generationDate = LocalDate.now(reportClock);
            var source = new PlaySource(client);
            var locations = source.load(settings, generationDate);
            new ReportWriter().write(locations, settings.output(), generationDate,
                    settings.mostPlaysExcludedNames(), settings.mostWinsExcludedNames());
        };
    }
}
