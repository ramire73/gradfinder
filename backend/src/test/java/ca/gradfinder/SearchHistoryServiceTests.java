package ca.gradfinder;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.gradfinder.model.SearchLogEntry;
import ca.gradfinder.service.SearchHistoryService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class SearchHistoryServiceTests {
  private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");
  private final ObjectMapper json = JsonMapper.builder().build();
  @TempDir Path dir;

  private SearchHistoryService history() {
    return new SearchHistoryService(json, dir.toString(), Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void countsAddUpAndTiesAreAlphabetical() {
    var h = history();
    h.record("data science", List.of("data", "science"));
    h.record("data", List.of("data"));
    h.record("art", List.of("art"));
    assertEquals(List.of("data", "art", "science"), List.copyOf(h.top(10).keySet()));
    assertEquals(Map.of("data", 2, "art", 1, "science", 1), h.top(10));
    assertEquals(Map.of("data", 2), h.top(1));
  }

  @Test
  void everyQueryIsLoggedEvenWithoutKnownWords() {
    var h = history();
    h.record("  reserch  ", List.of());
    assertEquals(List.of(new SearchLogEntry("reserch", NOW)), h.recent(10));
    assertTrue(h.top(10).isEmpty());
  }

  @Test
  void blankQueriesAreIgnored() {
    var h = history();
    h.record("   ", List.of("x"));
    h.record(null, List.of("x"));
    assertTrue(h.recent(10).isEmpty());
    assertTrue(h.top(10).isEmpty());
  }

  @Test
  void logKeepsOnlyTheLatestNewestFirst() {
    var h = history();
    for (int i = 0; i < SearchHistoryService.LOG_SIZE + 10; i++) h.record("q" + i, List.of());
    var log = h.recent(SearchHistoryService.LOG_SIZE);
    assertEquals(SearchHistoryService.LOG_SIZE, log.size());
    assertEquals("q59", log.getFirst().query());
    assertEquals("q10", log.getLast().query());
  }

  @Test
  void survivesARestart() {
    var h = history();
    h.record("thesis", List.of("thesis"));
    h.record("thesis online", List.of("thesis", "online"));
    var reloaded = history();
    assertEquals(h.top(10), reloaded.top(10));
    assertEquals(h.recent(10), reloaded.recent(10));
  }

  @Test
  void corruptedFilesAreIgnored() throws Exception {
    Files.writeString(dir.resolve("search-history.json"), "{ not json");
    Files.writeString(dir.resolve("search-log.json"), "[1, 2");
    var h = assertDoesNotThrow(this::history);
    assertTrue(h.top(10).isEmpty());
    assertTrue(h.recent(10).isEmpty());
    h.record("law", List.of("law")); // the broken files are replaced
    assertEquals(Map.of("law", 1), history().top(10));
  }

  @Test
  void badEntriesInTheFileAreSkipped() throws Exception {
    Files.writeString(
        dir.resolve("search-history.json"),
        "{\"ok\": 3, \"zero\": 0, \"negative\": -2, \"missing\": null}");
    Files.writeString(
        dir.resolve("search-log.json"),
        "[{\"query\": \"ok\", \"searchedAt\": \"2026-11-30T12:00:00Z\"}, {\"query\": null}]");
    var h = history();
    assertEquals(Map.of("ok", 3), h.top(10));
    assertEquals(List.of(new SearchLogEntry("ok", NOW)), h.recent(10));
  }

  @Test
  void aSaveFailureDoesNotStopTheSearch() throws Exception {
    Path blocked =
        Files.writeString(dir.resolve("blocked"), "a file where the data folder should be");
    var h =
        new SearchHistoryService(
            json, blocked.resolve("data").toString(), Clock.fixed(NOW, ZoneOffset.UTC));
    assertDoesNotThrow(() -> h.record("nursing", List.of("nursing")));
    assertEquals(Map.of("nursing", 1), h.top(10)); // still counted in memory
  }

  @Test
  void limitsAreChecked() {
    var h = history();
    assertThrows(IllegalArgumentException.class, () -> h.top(0));
    assertThrows(IllegalArgumentException.class, () -> h.top(SearchHistoryService.MAX_TOP + 1));
    assertThrows(IllegalArgumentException.class, () -> h.recent(0));
    assertThrows(IllegalArgumentException.class, () -> h.recent(SearchHistoryService.LOG_SIZE + 1));
  }
}
