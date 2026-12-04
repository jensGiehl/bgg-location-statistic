package de.agiehl;

import org.springframework.core.io.ClassPathResource;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

final class ReportWriter {
    private static final String STYLESHEET = "assets/rundenbuch.css";
    private static final String TABLE_SORT = "assets/table-sort.js";
    private static final String LOCATION_ASSET_PREFIX = "../../";

    private record PendingFile(Path temporary, Path output) {
        void publish() throws IOException {
            try {
                Files.move(temporary, output, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, output, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    void write(List<LocationReport> locations, Path output, LocalDate date,
               Set<String> mostPlaysExcludedNames, Set<String> mostWinsExcludedNames) throws IOException {
        var resolver = new ClassLoaderTemplateResolver();
        resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
        var engine = new TemplateEngine();
        engine.setTemplateResolver(resolver);
        var index = output.toAbsolutePath().normalize();
        var directory = index.getParent();
        var indexHref = "../../" + URLEncoder.encode(index.getFileName().toString(), StandardCharsets.UTF_8).replace("+", "%20");
        var pending = new ArrayList<PendingFile>();
        try {
            var css = String.join("\n", resource("META-INF/resources/webjars/bootstrap/5.3.8/css/bootstrap.min.css"),
                    resource("report.css"), resource("game.css"));
            stage(pending, directory.resolve(STYLESHEET), css);
            stage(pending, directory.resolve(TABLE_SORT), resource("table-sort.js"));
            for (var location : locations) {
                var locationPage = directory.resolve(location.href());
                var report = location.report();
                var gameLinks = report.games().stream().collect(Collectors.toMap(Report.Game::id,
                        game -> "spiel-" + game.id() + ".html"));
                for (var game : report.games()) {
                    var details = GameDetails.from(game, mostPlaysExcludedNames, mostWinsExcludedNames);
                    var gameContext = context(date, LOCATION_ASSET_PREFIX, Map.of(
                            "details", details, "location", location.name(),
                            "indexHref", indexHref, "locationHref", locationPage.getFileName().toString()));
                    stage(pending, locationPage.resolveSibling(gameLinks.get(game.id())), engine.process("game.html", gameContext));
                }
                var locationContext = context(date, LOCATION_ASSET_PREFIX, Map.of(
                        "report", report, "slices", PieChart.slices(report), "locationName", location.name(),
                        "homeHref", indexHref, "gameLinks", gameLinks));
                stage(pending, locationPage, engine.process("report.html", locationContext));
            }
            stage(pending, index, engine.process("index.html", context(date, "", Map.of("locations", locations))));
            for (var file : pending) {
                file.publish();
            }
        } finally {
            for (var file : pending) {
                Files.deleteIfExists(file.temporary());
            }
        }
    }

    private static Context context(LocalDate date, String assetPrefix, Map<String, Object> variables) {
        var context = new Context(Locale.GERMAN, variables);
        context.setVariable("generatedDate", Formats.date(date));
        context.setVariable("generatedDateIso", date.toString());
        context.setVariable("stylesheetHref", assetPrefix + STYLESHEET);
        context.setVariable("tableSortHref", assetPrefix + TABLE_SORT);
        return context;
    }

    private static void stage(List<PendingFile> pending, Path output, String contents) throws IOException {
        var directory = Files.createDirectories(output.getParent());
        var temporary = Files.createTempFile(directory, "rundenbuch-", ".tmp");
        pending.add(new PendingFile(temporary, output));
        Files.writeString(temporary, contents, StandardCharsets.UTF_8);
    }

    private static String resource(String path) throws IOException {
        return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
    }
}
