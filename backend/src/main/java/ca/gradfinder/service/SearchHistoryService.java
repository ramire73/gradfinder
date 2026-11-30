package ca.gradfinder.service;

import ca.gradfinder.model.SearchLogEntry;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Search frequency: how many times each word was searched, kept in a red-black tree (TreeMap), plus
 * a log of the most recent queries. Both are saved to disk between restarts. A broken or unwritable
 * file never stops the app or a search: the problem is logged instead.
 */
@Service
public class SearchHistoryService {
  public static final int LOG_SIZE = 50;
  public static final int MAX_TOP = 100;
  private static final Logger log = LoggerFactory.getLogger(SearchHistoryService.class);

  private final TreeMap<String, Integer> counts =
      new TreeMap<>(); // red-black tree: O(log n) updates
  private final Deque<SearchLogEntry> recent = new ArrayDeque<>(); // newest first
  private final ObjectMapper json;
  private final Path countsFile;
  private final Path logFile;
  private final Clock clock;

  @Autowired
  public SearchHistoryService(ObjectMapper json, @Value("${gradfinder.data-dir}") String dataDir) {
    this(json, dataDir, Clock.systemUTC());
  }

  public SearchHistoryService(ObjectMapper json, String dataDir, Clock clock) {
    this.json = json;
    this.clock = clock;
    this.countsFile = Path.of(dataDir, "search-history.json");
    this.logFile = Path.of(dataDir, "search-log.json");
    load(countsFile, new TypeReference<Map<String, Integer>>() {})
        .ifPresent(saved ->
            saved.forEach((word, count) -> {
              if (word != null && count != null && count > 0) counts.put(word, count);
            }));
    load(logFile, new TypeReference<List<SearchLogEntry>>() {})
        .ifPresent(saved ->
            saved.stream()
                .filter(e -> e != null && e.query() != null && e.searchedAt() != null)
                .limit(LOG_SIZE)
                .forEach(recent::addLast));
  }

  /** Logs the query and adds one to the count of each word in it. */
  public synchronized void record(String query, Collection<String> words) {
    if (query == null || query.isBlank()) return;
    recent.addFirst(new SearchLogEntry(query.strip(), clock.instant()));
    while (recent.size() > LOG_SIZE) recent.removeLast();
    words.forEach(w -> counts.merge(w, 1, Integer::sum));
    save(countsFile, counts);
    save(logFile, recent);
  }

  /** The most searched words, highest count first; ties in alphabetical order. */
  public synchronized Map<String, Integer> top(int limit) {
    if (limit < 1 || limit > MAX_TOP)
      throw new IllegalArgumentException("Limit must be between 1 and " + MAX_TOP + ".");
    Map<String, Integer> out = new LinkedHashMap<>();
    counts.entrySet().stream() // TreeMap is already alphabetical, and the sort is stable
        .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
        .limit(limit)
        .forEach(e -> out.put(e.getKey(), e.getValue()));
    return out;
  }

  /** The most recent queries, newest first. */
  public synchronized List<SearchLogEntry> recent(int limit) {
    if (limit < 1 || limit > LOG_SIZE)
      throw new IllegalArgumentException("Limit must be between 1 and " + LOG_SIZE + ".");
    return recent.stream().limit(limit).toList();
  }

  private <T> Optional<T> load(Path file, TypeReference<T> type) {
    if (!Files.exists(file)) return Optional.empty();
    try {
      return Optional.ofNullable(json.readValue(file.toFile(), type));
    } catch (JacksonException e) {
      log.warn("Ignoring unreadable {} and starting empty: {}", file, e.getOriginalMessage());
      return Optional.empty();
    }
  }

  private void save(Path file, Object value) {
    try {
      Files.createDirectories(file.toAbsolutePath().getParent());
      Files.writeString(file, json.writeValueAsString(value));
    } catch (IOException | JacksonException e) {
      log.warn("Could not save {}; keeping it in memory only: {}", file, e.getMessage());
    }
  }
}
