package de.agiehl;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.ToLongFunction;
import java.util.stream.Collectors;

public record GameDetails(Report.Game game, String averageDuration, DurationStats durationStats,
                          DurationStats dayDurationStats, List<PlayedDay> timedDays, List<Year> years,
                          long peakYearCount, List<Player> players, List<Report.Entry> plays,
                          PlayerHighlight winLeaders, PlayerHighlight playLeaders, PlayedDay busiestDay,
                          List<Timeline.Year> timeline) {
    public record DurationStats(int sampleSize, String shortest, String median, String longest) {
        public String sampleLabel(String singular, String plural) {
            return Formats.unit(sampleSize, singular, plural);
        }
    }

    public record PlayedDay(LocalDate date, long rounds, long minutes, long timedEntries, int entries) {
        public String dateLabel() {
            return Formats.date(date);
        }

        public String duration() {
            return Formats.duration(minutes);
        }

        public String roundsLabel() {
            return Formats.unit(rounds, "Partie", "Partien");
        }
    }

    public record Year(int number, long rounds, int playedDays) {
        public String roundsLabel() {
            return Formats.unit(rounds, "Partie", "Partien");
        }

        public String playedDaysLabel() {
            return Formats.unit(playedDays, "Spieltag", "Spieltage");
        }
    }

    public record Player(String name, long rounds, long wins) {
        public String roundsLabel() {
            return Formats.unit(rounds, "Partie", "Partien");
        }

        public String winLabel() {
            return Formats.unit(wins, "Eintrag mit Sieg", "Einträge mit Sieg");
        }
    }

    public record PlayerHighlight(String names, String countLabel) {}

    static GameDetails from(Report.Game game, Set<String> mostPlaysExcludedNames, Set<String> mostWinsExcludedNames) {
        var entries = game.entries();
        var calendar = entries.stream().collect(Collectors.groupingBy(Report.Entry::date, TreeMap::new, Collectors.toList()));
        var days = calendar.entrySet().stream().map(day -> playedDay(day.getKey(), day.getValue())).toList();
        var daysByYear = days.stream().collect(Collectors.groupingBy(day -> day.date().getYear(), TreeMap::new,
                Collectors.toList()));
        var years = daysByYear.entrySet().stream()
                .map(year -> new Year(year.getKey(), year.getValue().stream().mapToLong(PlayedDay::rounds).sum(),
                        year.getValue().size()))
                .toList();
        long peakYearCount = years.stream().mapToLong(year -> Math.max(year.rounds(), year.playedDays())).max().orElse(1);
        var timedDays = days.reversed().stream().filter(day -> day.timedEntries() > 0).toList();

        var players = Report.people(entries).stream()
                .map(person -> new Player(person.name(), person.rounds(), person.history().stream()
                        .filter(Report.Participation::won).count()))
                .toList();
        var winners = players.stream().filter(player -> player.wins() > 0 && !mostWinsExcludedNames.contains(player.name()))
                .toList();
        var eligiblePlayers = players.stream().filter(player -> !mostPlaysExcludedNames.contains(player.name())).toList();
        var winLeaders = leadingPlayers(winners, Player::wins, Player::winLabel);
        var playLeaders = leadingPlayers(eligiblePlayers, Player::rounds, Player::roundsLabel);
        var busiestDay = days.stream().max(Comparator.comparingLong(PlayedDay::rounds).thenComparing(PlayedDay::date))
                .orElseThrow();

        var plays = entries.stream()
                .sorted(Comparator.comparing(Report.Entry::date).reversed()
                        .thenComparing(Report.Entry::playId, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        var durations = entries.stream().mapToInt(Report.Entry::minutes).filter(minutes -> minutes > 0)
                .summaryStatistics();
        String averageDuration = durations.getCount() > 0
                ? Formats.duration(Math.round(durations.getAverage())) : "–";
        var singleRoundMinutes = entries.stream().filter(entry -> entry.quantity() == 1 && entry.minutes() > 0)
                .mapToLong(Report.Entry::minutes).sorted().toArray();
        var dayMinutes = timedDays.stream().mapToLong(PlayedDay::minutes).sorted().toArray();
        return new GameDetails(game, averageDuration, durationStats(singleRoundMinutes), durationStats(dayMinutes),
                timedDays, years, peakYearCount, players, plays, winLeaders, playLeaders, busiestDay,
                Timeline.build(calendar, Map.of()));
    }

    private static PlayerHighlight leadingPlayers(List<Player> candidates, ToLongFunction<Player> count,
                                                  Function<Player, String> countLabel) {
        var maximum = candidates.stream().mapToLong(count).max();
        if (maximum.isEmpty()) {
            return null;
        }
        long bestCount = maximum.getAsLong();
        var leaders = candidates.stream().filter(player -> count.applyAsLong(player) == bestCount).toList();
        var names = leaders.stream().map(Player::name).sorted().collect(Collectors.joining(", "));
        return new PlayerHighlight(names, countLabel.apply(leaders.getFirst()));
    }

    private static PlayedDay playedDay(LocalDate date, List<Report.Entry> entries) {
        var durations = entries.stream().mapToInt(Report.Entry::minutes).filter(minutes -> minutes > 0)
                .summaryStatistics();
        return new PlayedDay(date, Report.count(entries), durations.getSum(), durations.getCount(), entries.size());
    }

    private static DurationStats durationStats(long[] minutes) {
        if (minutes.length == 0) {
            return null;
        }
        long lowerMiddle = minutes[(minutes.length - 1) / 2];
        long middleGap = minutes[minutes.length / 2] - lowerMiddle;
        long median = lowerMiddle + Math.ceilDiv(middleGap, 2);
        return new DurationStats(minutes.length, Formats.duration(minutes[0]), Formats.duration(median),
                Formats.duration(minutes[minutes.length - 1]));
    }
}
