package de.agiehl;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record Report(List<Game> games, List<Person> people, List<Timeline.Year> years, long rounds,
                     long minutes, int playedDays, String firstDate, String lastDate, String span, Entry longestPlay) {
    public record Participant(String name, boolean won, List<String> teams) {
        Participant merge(Participant other) {
            var combinedTeams = Stream.concat(teams.stream(), other.teams().stream()).distinct().toList();
            return new Participant(name, won || other.won(), combinedTeams);
        }

        public String teamLabel() {
            return String.join(" / ", teams);
        }
    }

    public record Entry(Integer playId, LocalDate date, int gameId, String title, int quantity, int minutes,
                        List<Participant> participants) {
        boolean isTimedSinglePlay() {
            return quantity == 1 && minutes > 0;
        }

        public String roundsLabel() {
            return Formats.unit(quantity, "Partie", "Partien");
        }

        public String dateLabel() {
            return Formats.date(date);
        }

        public String duration() {
            return minutes > 0 ? Formats.duration(minutes) : "Dauer nicht erfasst";
        }

        public String playLink() {
            return playId != null && playId > 0 ? "https://boardgamegeek.com/play/details/" + playId : null;
        }
    }

    public record Game(int id, String title, long rounds, long playedDays, long minutes, String cover,
                       LocalDate firstPlayedOn, LocalDate lastPlayedOn, Pause longestGap, List<Entry> entries) {
        public String duration() {
            return Formats.duration(minutes);
        }

        public String firstDate() {
            return Formats.date(firstPlayedOn);
        }

        public String lastDate() {
            return Formats.date(lastPlayedOn);
        }

        public String longestPause() {
            return longestGap == null ? "-" : Formats.compactPeriod(Period.between(longestGap.start(), longestGap.end()));
        }

        public Long longestPauseDays() {
            return longestGap == null ? null : ChronoUnit.DAYS.between(longestGap.start(), longestGap.end());
        }
    }
    public record Pause(LocalDate start, LocalDate end) {}
    public record Participation(Entry play, boolean won) {}
    public record Person(String name, List<Participation> history, long rounds) {}

    static Report from(List<Entry> entries, Map<Integer, String> covers) {
        if (entries.isEmpty()) {
            return new Report(List.of(), List.of(), List.of(), 0, 0, 0, "", "", "", null);
        }
        var byGame = entries.stream().collect(Collectors.groupingBy(Entry::gameId));
        var games = byGame.entrySet().stream().map(group -> {
            var plays = group.getValue();
            var dates = plays.stream().map(Entry::date).distinct().sorted().toList();
            long rounds = count(plays);
            return new Game(group.getKey(), plays.getFirst().title(), rounds, dates.size(),
                    plays.stream().mapToLong(Entry::minutes).sum(), covers.get(group.getKey()),
                    dates.getFirst(), dates.getLast(), longestPause(dates), List.copyOf(plays));
        }).sorted(Comparator.comparingLong(Game::playedDays).reversed().thenComparing(Game::title)
                .thenComparingInt(Game::id)).toList();

        var days = entries.stream().collect(Collectors.groupingBy(Entry::date, TreeMap::new, Collectors.toList()));
        var first = days.firstKey();
        var last = days.lastKey();
        var longestPlay = entries.stream().filter(Entry::isTimedSinglePlay)
                .max(Comparator.comparingInt(Entry::minutes).thenComparing(Entry::date)
                        .thenComparing(Entry::title, Comparator.reverseOrder()))
                .orElse(null);
        return new Report(games, people(entries), Timeline.build(days, covers), count(entries),
                games.stream().mapToLong(Game::minutes).sum(), days.size(),
                Formats.date(first), Formats.date(last), Formats.period(Period.between(first, last)), longestPlay);
    }

    private static Pause longestPause(List<LocalDate> dates) {
        long longestDays = 0;
        Pause longest = null;
        for (int index = 1; index < dates.size(); index++) {
            var previous = dates.get(index - 1);
            var current = dates.get(index);
            long days = ChronoUnit.DAYS.between(previous, current);
            if (days > longestDays) {
                longestDays = days;
                longest = new Pause(previous, current);
            }
        }
        return longest;
    }

    static List<Person> people(List<Entry> entries) {
        var histories = new HashMap<String, List<Participation>>();
        entries.stream().sorted(Comparator.comparing(Entry::date).reversed().thenComparing(Entry::title))
                .forEach(play -> play.participants().forEach(player -> histories
                        .computeIfAbsent(player.name(), key -> new ArrayList<>()).add(new Participation(play, player.won()))));
        return histories.entrySet().stream().map(group -> {
            var history = group.getValue();
            long rounds = history.stream().mapToLong(p -> p.play().quantity()).sum();
            return new Person(group.getKey(), List.copyOf(history), rounds);
        }).sorted(Comparator.comparingLong(Person::rounds).reversed().thenComparing(Person::name)).toList();
    }

    static long count(List<Entry> entries) {
        return entries.stream().mapToLong(Entry::quantity).sum();
    }

    public long totalGameDays() {
        return games.stream().mapToLong(Game::playedDays).sum();
    }

    public String duration() {
        return Formats.duration(minutes);
    }
}
