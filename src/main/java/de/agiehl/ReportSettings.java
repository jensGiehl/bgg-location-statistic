package de.agiehl;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

@ConfigurationProperties("bgg")
public record ReportSettings(String username, Map<String, String> names, Map<String, String> locations,
                             Set<String> mostPlaysExcludedNames, Set<String> mostWinsExcludedNames,
                             Path output, String apiKey) {
    public ReportSettings {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("BGG-Benutzer muss angegeben sein.");
        }
        names = Map.copyOf(names);
        locations = Map.copyOf(locations);
        mostPlaysExcludedNames = mostPlaysExcludedNames == null ? Set.of() : Set.copyOf(mostPlaysExcludedNames);
        mostWinsExcludedNames = mostWinsExcludedNames == null ? Set.of() : Set.copyOf(mostWinsExcludedNames);
    }

    @Override
    public String toString() {
        return "ReportSettings[output=" + output + "]";
    }
}
