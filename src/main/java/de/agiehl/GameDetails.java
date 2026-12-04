package de.agiehl;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

public record GameDetails(Report.Game game, String averageDuration, DurationStats durationStats, List<Year> years,
                          long peakYearRounds, List<Player> players, List<Play> plays) {
    public record DurationStats(int sampleSize, String shortest, String median, String longest) {
        public String sampleLabel() {
            return Formats.unit(sampleSize, "Eintrag", "Einträge");
        }
    }

    public record Year(int number, long rounds) {
        public String roundsLabel() {
            return Formats.unit(rounds, "Partie", "Partien");
        }
    }

    public record Player(String name, long rounds, long wins) {
        public String winLabel() {
            return Formats.unit(wins, "Eintrag mit Sieg", "Einträge mit Sieg");
        }
    }

    public record Play(Report.Entry entry, List<Participant> participants) {
        public String roundsLabel() {
            return Formats.unit(entry.quantity(), "Partie", "Partien");
        }
    }

    public record Participant(String name, boolean won) {}

    static GameDetails from(Report.Game game) {
        var entries = game.entries();
        var annualRounds = entries.stream().collect(Collectors.groupingBy(entry -> entry.date().getYear(),
                TreeMap::new, Collectors.summingLong(Report.Entry::quantity)));
        var years = annualRounds.entrySet().stream()
                .map(year -> new Year(year.getKey(), year.getValue()))
                .toList();
        long peakYearRounds = Math.max(1, years.stream().mapToLong(Year::rounds).max().orElse(0));

        var players = Report.people(entries).stream()
                .map(person -> new Player(person.name(), person.rounds(), person.history().stream()
                        .filter(Report.Participation::won).count()))
                .toList();

        var plays = entries.stream()
                .sorted(Comparator.comparing(Report.Entry::date).reversed()
                        .thenComparing(Report.Entry::playId, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(entry -> new Play(entry, entry.winsByPlayer().entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .map(player -> new Participant(player.getKey(), player.getValue()))
                        .toList()))
                .toList();

        var durations = entries.stream().mapToInt(Report.Entry::minutes).filter(minutes -> minutes > 0)
                .summaryStatistics();
        String averageDuration = durations.getCount() > 0
                ? Formats.duration(Math.round(durations.getAverage())) : "–";
        return new GameDetails(game, averageDuration, singleRoundDurations(entries), years, peakYearRounds, players, plays);
    }

    private static DurationStats singleRoundDurations(List<Report.Entry> entries) {
        var minutes = entries.stream().filter(entry -> entry.quantity() == 1 && entry.minutes() > 0)
                .mapToInt(Report.Entry::minutes).sorted().toArray();
        if (minutes.length == 0) {
            return null;
        }
        long lowerMiddle = minutes[(minutes.length - 1) / 2];
        long median = Math.round((lowerMiddle + minutes[minutes.length / 2]) / 2.0);
        return new DurationStats(minutes.length, Formats.duration(minutes[0]), Formats.duration(median),
                Formats.duration(minutes[minutes.length - 1]));
    }
}
