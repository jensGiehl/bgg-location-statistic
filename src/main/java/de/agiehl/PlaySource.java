package de.agiehl;

import de.agiehl.bgg.BggClient;
import de.agiehl.bgg.model.plays.Play;
import de.agiehl.bgg.request.PlaysRequest;
import de.agiehl.bgg.request.ThingRequest;

import java.net.URI;
import java.text.Collator;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Gatherers;

final class PlaySource {
    private final BggClient client;

    PlaySource(BggClient client) {
        this.client = client;
    }

    List<LocationReport> load(ReportSettings settings, LocalDate generationDate) {
        var request = PlaysRequest.builder().username(settings.username()).build();
        var byLocation = new HashMap<String, List<Report.Entry>>();
        client.plays().items(request).forEach(play -> {
            var rawLocation = Objects.toString(play.getLocation(), "");
            var location = settings.locations().getOrDefault(rawLocation, rawLocation);
            byLocation.computeIfAbsent(location.isBlank() ? "" : location, key -> new ArrayList<>())
                    .add(entry(play, settings.names()));
        });
        var cutoff = generationDate.minusYears(1);
        byLocation.values().removeIf(plays -> !isVisible(plays, cutoff));
        var covers = covers(byLocation.values().stream().flatMap(List::stream)
                .map(Report.Entry::gameId).distinct().sorted().toList());
        var german = Collator.getInstance(Locale.GERMAN);
        return byLocation.entrySet().stream()
                .map(group -> LocationReport.from(group.getKey(), Report.from(group.getValue(), covers)))
                .sorted(Comparator.comparing(LocationReport::name, german).thenComparing(LocationReport::href))
                .toList();
    }

    private static boolean isVisible(List<Report.Entry> plays, LocalDate cutoff) {
        var firstDate = plays.getFirst().date();
        return plays.stream().anyMatch(play -> !firstDate.equals(play.date()))
                && plays.stream().anyMatch(play -> play.date().isAfter(cutoff));
    }

    private static Report.Entry entry(Play play, Map<String, String> aliases) {
        var participants = new HashMap<String, Report.Participant>();
        for (var player : play.getPlayers()) {
            var name = player.getName() == null || player.getName().isBlank() ? player.getUsername() : player.getName();
            if (name != null && !name.isBlank()) {
                var displayName = aliases.getOrDefault(name, name);
                var team = Objects.toString(player.getColor(), "").strip();
                var participant = new Report.Participant(displayName, Boolean.TRUE.equals(player.getWin()),
                        team.isEmpty() ? List.of() : List.of(team));
                participants.merge(displayName, participant, Report.Participant::merge);
            }
        }
        var game = play.getItem();
        int quantity = Objects.requireNonNullElse(play.getQuantity(), 1);
        int minutes = Objects.requireNonNullElse(play.getLength(), 0);
        var orderedParticipants = participants.values().stream().sorted(Comparator.comparing(Report.Participant::name)).toList();
        return new Report.Entry(play.getId(), LocalDate.parse(play.getDate()), game.getObjectid(), game.getName(),
                quantity, minutes, orderedParticipants);
    }

    private Map<Integer, String> covers(List<Integer> gameIds) {
        var covers = new HashMap<Integer, String>();
        gameIds.stream().gather(Gatherers.windowFixed(20))
                .map(ids -> client.things().fetch(ThingRequest.builder().ids(ids).build()))
                .flatMap(response -> response.getItems().stream())
                .forEach(game -> {
                    var image = Objects.toString(game.getThumbnail(), "");
                    if (image.isBlank()) {
                        image = Objects.toString(game.getImage(), "");
                    }
                    if (isHttpsImage(image)) {
                        covers.put(game.getId(), image);
                    }
                });
        return covers;
    }

    private static boolean isHttpsImage(String value) {
        try {
            var uri = URI.create(value);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null;
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }
}
