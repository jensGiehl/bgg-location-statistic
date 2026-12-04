package de.agiehl;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public record LocationReport(String name, List<String> originalNames, String href, Report report) {
    static LocationReport from(String location, List<String> originalNames, Report report) {
        String name = location.isEmpty() ? "Ohne Ortsangabe" : location;
        String slug = Normalizer.normalize(name.toLowerCase(Locale.ROOT), Normalizer.Form.NFKD)
                .replaceAll("\\p{M}+", "")
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        slug = slug.substring(0, Math.min(48, slug.length())).replaceAll("-$", "");
        var id = UUID.nameUUIDFromBytes(location.getBytes(StandardCharsets.UTF_8));
        return new LocationReport(name, originalNames,
                "orte/" + (slug.isEmpty() ? "ort" : slug) + "-" + id + "/index.html", report);
    }

    public long rounds() {
        return report.rounds();
    }

    public int playedDays() {
        return report.playedDays();
    }

    public int gameCount() {
        return report.games().size();
    }
}
