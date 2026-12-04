package de.agiehl;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import de.agiehl.bgg.BggClient;
import de.agiehl.bgg.config.BggClientConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.support.GenericApplicationContext;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class GenerationTest {
    @TempDir Path directory;

    @Test
    void generatesLinkedReportsForActiveLocationsWithMultiplePlayDays() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var pages = new AtomicInteger();
        var coverRequests = new ConcurrentLinkedQueue<String>();
        server.createContext("/plays", exchange -> {
            var query = exchange.getRequestURI().getQuery();
            if (!query.contains("username=JensG") || !"Bearer test-token".equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                exchange.sendResponseHeaders(403, -1);
                exchange.close();
                return;
            }
            pages.incrementAndGet();
            var plays = query.contains("page=1") ? """
                    <play id="101" date="2022-06-05" quantity="2" length="1450" location="Frankenthal (Jochen)">
                      <item objectid="13" name="CATAN"/><players><player name="Jochen (Frankenthal)" color="Team: Rot &amp; Gold"/>
                      <player name="Jochen" win="1"/><player name="Torben (Nachbar von Jochen)"/>
                      <player name="Georg (Freundeskreis Jochen)" win="0" color="Nord"/><player name="Georg" win="1"/>
                      <player name="Tim (Freundeskreis Jochen)" win="0" color=" "/>
                      <player name="Jens G." win="1"/><player name="Anonymous player" win="1"/></players></play>
                    <play id="105" date="2022-06-05" quantity="1" length="45" location="Frankenthal (Jochen)">
                      <item objectid="13" name="CATAN"/><players><player name="Anonymous player" win="1"/></players></play>
                    <play id="106" date="2022-06-05" quantity="1" location="Frankenthal (Jochen)">
                      <item objectid="13" name="CATAN"/></play>
                    <play date="2022-06-05" quantity="5" length="50" location="Frankenthal (Jochen)">
                      <item objectid="9209" name="Zug um Zug"/><players><player name="Anna &amp; Co."/><player name="Tim"/>
                      <player name="Anonymous player" win="1"/></players></play>
                    <play id="103" date="1998-12-31" quantity="1" length="100" location="Anderswo (Alt)">
                      <item objectid="13" name="CATAN"/></play>
                    <play id="107" date="2022-06-05" quantity="1" location="Anderswo (A &amp; B)">
                      <item objectid="13" name="CATAN"/></play>
                    <play date="2022-01-01">
                      <item objectid="999" name="Ohne Ort"/></play>
                    <play date="2022-06-05" location=" ">
                      <item objectid="999" name="Ohne Ort"/></play>
                    """ : query.contains("page=2") ? """
                    <play id="102" date="2019-04-01" quantity="1" length="63" location="Frankenthal (Jochen)">
                      <item objectid="13" name="CATAN"/><players><player name="Jens G." win="1"/>
                      <player name="Anonymous player" win="1"/><player name="Jochen" win="1"/>
                      <player username="Lea"/><player name="Tim" win="1"/></players></play>
                    <play id="104" date="2020-04-01" quantity="1" location="Frankenthal (Ellen &amp; Jochen)">
                      <item objectid="13" name="CATAN"/></play>
                    <play id="108" date="2022-06-04" location="Pausiert seit einem Jahr">
                      <item objectid="501" name="Alte Partie"/></play>
                    <play id="109" date="2022-01-02" location="Pausiert seit einem Jahr">
                      <item objectid="501" name="Alte Partie"/></play>
                    <play id="110" date="2022-06-05" quantity="2" location="Nur ein Spieltag">
                      <item objectid="502" name="Einmaliges Treffen"/></play>
                    <play id="111" date="2022-06-05" location="Nur ein Spieltag">
                      <item objectid="502" name="Einmaliges Treffen"/></play>
                    """ : "";
            xml(exchange, "<plays>" + plays + "</plays>");
        });
        server.createContext("/thing", exchange -> {
            coverRequests.add(exchange.getRequestURI().getQuery());
            xml(exchange, """
                    <items><item type="boardgame" id="13"><image>https://cf.geekdo-images.com/W3Bsga_uLP9kO91gZ7H8yw__medium/img/GgwxbZQYfLsZoj_rjx0SAhLVzcE=/fit-in/500x500/filters:no_upscale():strip_icc()/pic2419375.jpg</image></item>
                    <item type="boardgame" id="9209"><thumbnail>https://cf.geekdo-images.com/ZWJg0dCdrWHxVnc0eFXK8w__listitem/img/hhKjqlG2YPBrSOde9GUfMar11bc=/fit-in/175x175/filters:strip_icc()/pic38668.jpg</thumbnail></item></items>
                    """);
        });
        server.start();
        try {
            var config = BggClientConfig.builder().apiKey("test-token")
                    .baseUri(URI.create("http://127.0.0.1:" + server.getAddress().getPort())).build();
            var clock = Clock.fixed(Instant.parse("2023-06-03T22:30:00Z"), ZoneId.of("Europe/Berlin"));
            var page = directory.resolve("Ortsindex #1.html");
            try (var context = new SpringApplicationBuilder(RundenbuchApplication.class)
                    .initializers(application -> {
                        var beans = (GenericApplicationContext) application;
                        beans.registerBean("fixtureClient", BggClient.class,
                                () -> BggClient.builder().config(config).build(), bean -> bean.setPrimary(true));
                        beans.registerBean("fixtureClock", Clock.class, () -> clock, bean -> bean.setPrimary(true));
                    })
                    .run("--bgg.output=" + page, "--bgg.api-key=test-token", "--bgg.names.[Jens G.]=Jens",
                            "--bgg.locations.[Anderswo (Alt)]=Anderswo", "--bgg.locations.[Anderswo (A & B)]=Anderswo")) {
                var settings = context.getBean(ReportSettings.class);
                assertEquals("JensG", settings.username());
                assertEquals(Set.of("Jens", "Anonymous player"), settings.mostPlaysExcludedNames());
                assertEquals(Set.of("Anonymous player"), settings.mostWinsExcludedNames());
                Map.of(
                        "DM Headquarter (Karlsruhe)", "DM Karlsruhe",
                        "Einhausen (Mehlhorn)", "Einhausen",
                        "Ellwangen (Carl & Verena)", "Ellwangen",
                        "Frankenthal (bei uns)", "🏠 Home",
                        "Hassloch (Markerud)", "Haßloch",
                        "Karlsruhe (Jan Baumann)", "Karlsruhe",
                        "Lampertheim (Chris + Nina)", "Lampertheim",
                        "Remote", "Boardgamearena"
                ).forEach((original, name) -> assertEquals(name, settings.locations().get(original), original));
            }
            assertEquals(3, pages.get());
            assertEquals(1, coverRequests.size());
            assertTrue(List.of(coverRequests.element().split("&")).contains("id=13,999,9209"));
            String index = Files.readString(page);
            for (var hidden : List.of("Pausiert seit einem Jahr", "Nur ein Spieltag")) {
                assertFalse(index.contains(hidden), hidden);
            }
            try (var generatedLocations = Files.list(directory.resolve("orte"))) {
                assertEquals(3, generatedLocations.count());
            }
            var frankenthal = locationPage(index, "Frankenthal (Ellen &amp; Jochen)", "Frankenthal (Jochen)");
            var elsewhere = locationPage(index, "Anderswo", "Anderswo (A &amp; B) · Anderswo (Alt)");
            var unknownLocation = locationPage(index, "Ohne Ortsangabe", null);
            assertEquals(2, Pattern.compile("Längste Partie ·").matcher(index).results().count());
            var frankenthalPlay = "<a href=\"https://boardgamegeek.com/play/details/102\">CATAN</a>";
            var elsewherePlay = "<a href=\"https://boardgamegeek.com/play/details/103\">CATAN</a>";
            assertTrue(index.contains("Längste Partie · <strong>" + frankenthalPlay + "</strong> <span>(1 Stunde und 3 Minuten)</span>"));
            assertTrue(index.contains("Längste Partie · <strong>" + elsewherePlay + "</strong> <span>(1 Stunde und 40 Minuten)</span>"));
            assertFalse(Files.readString(unknownLocation).contains(">Längste Partie<"));
            assertTrue(Files.readString(unknownLocation).contains("Ohne Ort"));
            assertTrue(Files.readString(directory.resolve("assets/rundenbuch.css")).contains("--bs-primary:"));
            assertTrue(Files.isRegularFile(directory.resolve("assets/table-sort.js")));

            String html = Files.readString(frankenthal);
            assertTrue(Pattern.compile("<span>Längste Partie</span>\\s*<strong class=\"time-total\">" + Pattern.quote(frankenthalPlay) + "</strong>"
                    + "\\s*<span>1 Stunde und 3 Minuten</span>").matcher(html).find());
            for (var value : List.of("01.04.2019", "05.06.2022", "3 Jahre, 2 Monate und 4 Tage",
                    "1 Tag, 2 Stunden und 48 Minuten", ">2020<", ">2021<", ">Jochen<", ">Torben<",
                    ">Jens<", "Anna &amp; Co.", ">Lea<", ">11</strong>", ">3</strong>", "url(#slice-0)", "<image",
                    "Erste Partie", "Letzte Partie", "Längste Pause", "2 Jahre, 2 Monate und 4 Tage")) {
                assertTrue(html.contains(value), value);
            }
            assertTrue(html.contains("<span>Von</span><strong class=\"time-total\">01.04.2019</strong>"));
            assertTrue(html.contains("<span>Bis</span><strong class=\"time-total\">05.06.2022</strong>"));
            assertTrue(html.contains("<span>Zeitspanne</span><strong class=\"time-total\">3 Jahre, 2 Monate und 4 Tage</strong>"));
            assertTrue(html.contains("src=\"../../assets/table-sort.js\""));
            assertTrue(html.contains("aria-sort=\"descending\">Spieltage</th>"));
            assertTrue(html.contains("data-sort-type=\"number\">Partien</th>"));
            int firstGame = html.indexOf("href=\"spiel-13.html\">CATAN</a>");
            int secondGame = html.indexOf("href=\"spiel-9209.html\">Zug um Zug</a>");
            assertTrue(firstGame >= 0 && secondGame > firstGame);
            var firstGameRow = html.substring(firstGame, html.indexOf("</tr>", firstGame));
            var secondGameRow = html.substring(secondGame, html.indexOf("</tr>", secondGame));
            assertTrue(firstGameRow.contains("data-sort-value=\"795\""));
            assertTrue(firstGameRow.contains("data-sort-value=\"6\">"
                    + "<span class=\"mobile-cell-label\" aria-hidden=\"true\">Partien</span><span>6</span>"));
            assertTrue(secondGameRow.contains("data-sort-value=\"5\">"
                    + "<span class=\"mobile-cell-label\" aria-hidden=\"true\">Partien</span><span>5</span>"));
            assertTrue(secondGameRow.contains("Längste Pause</span><span>-</span>"));
            assertTrue(html.indexOf("class=\"chart\"") < html.indexOf("class=\"game-table\""));
            assertTrue(html.contains("<title>CATAN · 3 Spieltage</title>"));
            assertTrue(html.contains("<title>Zug um Zug · 1 Spieltag</title>"));
            assertTrue(html.contains("class=\"chart-total\" text-anchor=\"middle\">4</text>"));
            for (var value : List.of("Frankenthal (Jochen)", "Nachbar von", "Freundeskreis Jochen", "Anderswo", "/play/details/103", "test-token", "th:text")) {
                assertFalse(html.contains(value), value);
            }
            var georg = history(html, "Georg");
            assertTrue(georg.contains("<strong>2</strong>"));
            assertTrue(georg.contains("CATAN") && georg.contains("05.06.2022") && georg.contains("1 Tag und 10 Minuten"));
            assertTrue(georg.contains(">🏆<") && georg.contains("2 Partien"));
            assertFalse(georg.contains("Zug um Zug"));
            assertTrue(georg.contains("href=\"https://boardgamegeek.com/play/details/101\">CATAN</a>"));
            assertFalse(georg.contains("/play/details/102"));
            var tim = history(html, "Tim");
            assertTrue(tim.contains("href=\"https://boardgamegeek.com/play/details/102\">CATAN</a>"));
            assertTrue(tim.contains("<span>Zug um Zug</span>"));
            assertTrue(tim.contains("<strong>8</strong>"));
            int winningPlay = tim.indexOf("/play/details/102");
            assertFalse(tim.substring(0, winningPlay).contains("🏆"));
            assertTrue(tim.substring(winningPlay).contains(">🏆<"));
            assertFalse(html.contains("Kein Sieg markiert") || html.contains("Sieg nicht erfasst") || html.contains(">Sieg<"));
            assertTrue(tim.indexOf("Zug um Zug") < tim.indexOf("01.04.2019"));

            String catanFrankenthal = Files.readString(frankenthal.resolveSibling("spiel-13.html"));
            String catanElsewhere = Files.readString(elsewhere.resolveSibling("spiel-13.html"));
            String ticketToRide = Files.readString(frankenthal.resolveSibling("spiel-9209.html"));
            assertTrue(catanFrankenthal.contains(">Partien</th>"));
            assertTrue(catanFrankenthal.contains(">Spieltage</th>"));
            assertTrue(catanFrankenthal.contains("src=\"../../assets/table-sort.js\""));
            assertTrue(catanFrankenthal.contains("aria-sort=\"ascending\">Jahr</th>"));
            var highlights = section(catanFrankenthal, "aria-label=\"Bestwerte\"");
            assertTrue(Pattern.compile("Meiste Siege</span>\\s*<strong class=\"time-total\">Jens, Jochen</strong>"
                    + "\\s*<span>2 Einträge mit Sieg</span>")
                    .matcher(highlights).find());
            assertTrue(Pattern.compile("Meiste gespielte Partien</span>\\s*<strong class=\"time-total\">Jochen, Tim</strong>"
                    + "\\s*<span>3 Partien</span>")
                    .matcher(highlights).find());
            assertTrue(Pattern.compile("<time datetime=\"2022-06-05\">05.06.2022</time></strong>\\s*<span>4 Partien</span>")
                    .matcher(highlights).find());
            assertTrue(catanFrankenthal.contains("<span>Anonymous player</span>"));
            var chronicle = section(catanFrankenthal, "id=\"chronik\"");
            assertTrue(chronicle.contains("Die Chronik"));
            assertTrue(chronicle.contains("class=\"month-cell low\" title=\"Juni 2022 · 1 Spieltag\""));
            assertTrue(chronicle.contains("<span>05.06.2022</span><strong>4 Partien</strong>"));
            assertTrue(chronicle.contains("class=\"month-cell empty\" title=\"Juni 2021 · 0 Spieltage\""));
            var locationChronicle = section(html, "id=\"chronik\"");
            assertTrue(locationChronicle.contains("<span>Zug um Zug</span><b>5×</b>"));
            var openYear = Pattern.compile("<details\\b[^>]*\\sopen\\b");
            assertFalse(openYear.matcher(chronicle).find(), "Game chronicle has an open year");
            assertFalse(openYear.matcher(locationChronicle).find(), "Location chronicle has an open year");
            var annualRow = Pattern.compile("<th scope=\"row\" data-sort-value=\"2022\">2022</th>.*?</tr>", Pattern.DOTALL)
                    .matcher(catanFrankenthal);
            assertTrue(annualRow.find());
            assertTrue(annualRow.group().contains("4 Partien") && annualRow.group().contains("1 Spieltag"));
            int durationStart = catanFrankenthal.indexOf("Dauer einzelner Spieltage");
            assertTrue(durationStart >= 0);
            var dayDurations = catanFrankenthal.substring(durationStart, catanFrankenthal.indexOf("</section>", durationStart));
            for (var value : List.of("2 Spieltage mit Zeitangabe", "1 Tag und 55 Minuten", "12 Stunden und 59 Minuten",
                    "2 von 3 Einträgen mit Zeitangabe", "05.06.2022", "01.04.2019")) {
                assertTrue(dayDurations.contains(value), value);
            }
            assertFalse(dayDurations.contains("01.04.2020"));
            var noPlayers = Files.readString(unknownLocation.resolveSibling("spiel-999.html"));
            assertTrue(noPlayers.contains("Für diese Spieltage sind keine Zeiten erfasst."));
            var noPlayerHighlights = section(noPlayers, "aria-label=\"Bestwerte\"");
            assertTrue(noPlayerHighlights.contains("Keine gewerteten Siege"));
            assertTrue(noPlayerHighlights.contains("Keine gewerteten Teilnahmen"));
            assertTrue(noPlayerHighlights.contains("datetime=\"2022-06-05\""));
            for (var id : List.of(101, 102, 104, 105, 106)) {
                assertTrue(catanFrankenthal.contains("https://boardgamegeek.com/play/details/" + id));
            }
            var teamBadge = Pattern.compile("<span>Jochen</span>\\s*<span class=\"detail-team\">.*?Team: Rot &amp; Gold</span>");
            assertTrue(teamBadge.matcher(catanFrankenthal).find());
            var teamAndWin = Pattern.compile("<span>Georg</span>\\s*<span class=\"detail-team\">.*?Nord</span></span>\\s*"
                    + "<span class=\"detail-winner-label\">Sieg</span>");
            assertTrue(teamAndWin.matcher(catanFrankenthal).find());
            assertEquals(2, Pattern.compile("class=\"detail-team\"").matcher(catanFrankenthal).results().count());
            assertFalse(catanFrankenthal.contains("/play/details/103"));
            assertTrue(catanElsewhere.contains("/play/details/103"));
            assertTrue(catanElsewhere.contains("/play/details/107"));
            assertTrue(catanElsewhere.contains("31.12.1998 bis 05.06.2022"));
            assertFalse(catanElsewhere.contains("/play/details/101"));
            assertFalse(ticketToRide.contains("/play/details/"));
            var ticketToRideHighlights = section(ticketToRide, "aria-label=\"Bestwerte\"");
            assertTrue(ticketToRideHighlights.contains("Keine gewerteten Siege"));
            assertTrue(ticketToRideHighlights.contains("<strong class=\"time-total\">Anna &amp; Co., Tim</strong>"));
            assertTrue(catanFrankenthal.contains("href=\"index.html\">Zum Ortsbericht</a>"));
            assertTrue(html.contains("href=\"../../Ortsindex%20%231.html\">Alle Spielorte</a>"));
            assertTrue(catanFrankenthal.contains("href=\"../../assets/rundenbuch.css\""));
            var dateTag = Pattern.compile("Generiert am <time datetime=\"([0-9-]+)\">").matcher(index);
            assertTrue(dateTag.find());
            assertEquals("2023-06-04", dateTag.group(1));
            for (var generated : List.of(html, catanFrankenthal, catanElsewhere, ticketToRide)) {
                assertTrue(generated.contains(dateTag.group()));
            }
        } finally {
            server.stop(0);
        }
    }

    @Test
    void rendersAnEmptySelectionAndSingleGameChart() throws IOException {
        var output = directory.resolve("empty.html");
        new ReportWriter().write(List.of(), output, LocalDate.of(2023, 6, 4), Set.of(), Set.of());
        assertTrue(Files.readString(output).contains("keinen Spielort mit mindestens zwei Spieltagen"));
        var entry = new Report.Entry(null, LocalDate.parse("2026-01-01"), 13, "CATAN", 3, 0,
                List.of(new Report.Participant("Jochen", false, List.of())));
        var report = Report.from(List.of(entry), Map.of());
        assertEquals(3, report.people().getFirst().rounds());
        assertEquals("0 Minuten", report.duration());
        assertEquals("0 Jahre, 0 Monate und 0 Tage", report.span());
        assertEquals(200, PieChart.slices(report).getFirst().width(), 0.0001);
    }

    @Test
    void showsLongestPlayAsTextWhenPlayIdIsMissing() throws IOException {
        var date = LocalDate.of(2026, 1, 1);
        var entry = new Report.Entry(null, date, 13, "CATAN", 1, 60, List.of());
        var location = LocationReport.from("Spieleclub", List.of(), Report.from(List.of(entry), Map.of()));
        var index = directory.resolve("index.html");
        new ReportWriter().write(List.of(location), index, date, Set.of(), Set.of());

        assertTrue(Files.readString(index).contains("Längste Partie · <strong>CATAN</strong>"));
        assertTrue(Pattern.compile("Längste Partie</span>\\s*<strong class=\"time-total\">CATAN</strong>")
                .matcher(Files.readString(directory.resolve(location.href()))).find());
    }

    private Path locationPage(String index, String name, String originalNames) {
        var match = Pattern.compile("<h2><a class=\"stretched-link\" href=\"([^\"]+)\">"
                + Pattern.quote(name) + "</a></h2>(?:\\s*<small class=\"location-card-original\">([^<]+)</small>)?\\s*</div>")
                .matcher(index);
        assertTrue(match.find(), name);
        assertEquals(originalNames, match.group(2), name);
        return directory.resolve(match.group(1));
    }

    private static String history(String html, String name) {
        int start = html.indexOf(">" + name + "</span>");
        assertTrue(start >= 0, name);
        return html.substring(start, html.indexOf("</details>", start));
    }

    private static String section(String html, String attribute) {
        int start = html.indexOf(attribute);
        assertTrue(start >= 0, attribute);
        return html.substring(start, html.indexOf("</section>", start));
    }

    private static void xml(HttpExchange exchange, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/xml; charset=UTF-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (exchange) {
            exchange.getResponseBody().write(bytes);
        }
    }
}
