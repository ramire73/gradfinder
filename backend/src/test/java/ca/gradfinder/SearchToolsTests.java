package ca.gradfinder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.gradfinder.model.ProgramRecord;
import ca.gradfinder.processing.ProgramDataset;
import ca.gradfinder.processing.ProgramProcessor;
import ca.gradfinder.service.InputValidatorService;
import ca.gradfinder.service.PatternFinderService;
import ca.gradfinder.service.ProgramStoreService;
import ca.gradfinder.service.SearchEngineService;
import ca.gradfinder.service.SearchHistoryService;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

/** The text tools that the search shows: frequency, index, spelling, formats and page patterns. */
class SearchToolsTests {
  private static SearchEngineService engine(Path dir) throws Exception {
    var json = JsonMapper.builder().build();
    var store = new ProgramStoreService(json, new InputValidatorService(), dir.toString());
    store.save(
        "t",
        List.of(
            new ProgramRecord(
                "U",
                "Data Science",
                "https://u.ca/a",
                "now",
                Map.of(),
                "data science data data. Mail ds@u.ca by January 15, 2027."),
            new ProgramRecord(
                "U",
                "History",
                "https://u.ca/b",
                "now",
                Map.of(),
                "history data. Mail ds@u.ca or info@u.ca, info@u.ca.")));
    var engine =
        new SearchEngineService(
            new ProgramDataset(List.of(store), new ProgramProcessor()),
            new SearchHistoryService(json, dir.toString()),
            new PatternFinderService(),
            new InputValidatorService());
    engine.reload();
    return engine;
  }

  @Test
  void resultsCountEachWordAndTheIndexTotals(@TempDir Path dir) throws Exception {
    var result = engine(dir).search("data science", Map.of(), 0, 10, false);
    assertEquals(1, result.total());
    assertEquals(Map.of("data", 3, "science", 1), result.hits().getFirst().wordCounts());
    assertEquals(
        List.of(
            new SearchEngineService.WordInfo("data", true, 2, 4),
            new SearchEngineService.WordInfo("science", true, 1, 1)),
        result.words());
    assertTrue(result.formats().isEmpty());
  }

  @Test
  void unknownWordsAndFormatsAreReported(@TempDir Path dir) throws Exception {
    var engine = engine(dir);
    var result = engine.search("histry", Map.of(), 0, 10, false);
    assertFalse(result.words().getFirst().known());
    assertEquals(List.of("history"), result.suggestions().get("histry"));
    assertEquals(List.of("postalCode"), engine.search("T6G 2E1", Map.of(), 0, 10, false).formats());
    assertEquals(List.of("email"), engine.search("ds@u.ca", Map.of(), 0, 10, false).formats());
  }

  @Test
  void patternsOfOnePage(@TempDir Path dir) throws Exception {
    var found = engine(dir).pagePatterns("https://u.ca/a");
    assertEquals(Map.of("ds@u.ca", 1), found.get("email"));
    assertEquals(Map.of("January 15, 2027", 1), found.get("date"));
    assertFalse(found.containsKey("gpa"));
  }

  @Test
  void commonPatternsOfAllPagesComeFirst(@TempDir Path dir) throws Exception {
    var engine = engine(dir);
    assertEquals(
        List.of(
            new SearchEngineService.PatternCount("ds@u.ca", 2, 2),
            new SearchEngineService.PatternCount("info@u.ca", 2, 1)),
        engine.commonPatterns("email", 10));
    assertEquals(1, engine.commonPatterns("email", 1).size());
  }
}
