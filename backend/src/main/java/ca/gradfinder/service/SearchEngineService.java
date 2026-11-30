package ca.gradfinder.service;

import ca.gradfinder.algorithms.EditDistance;
import ca.gradfinder.algorithms.InvertedIndex;
import ca.gradfinder.algorithms.PageRanker;
import ca.gradfinder.algorithms.SpellChecker;
import ca.gradfinder.algorithms.TernarySearchTree;
import ca.gradfinder.algorithms.Tokenizer;
import ca.gradfinder.algorithms.WordCounter;
import ca.gradfinder.model.ProgramRecord;
import ca.gradfinder.processing.ProgramDataset;
import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Combines the index, ranking, spell checking and completion over all loaded programs. */
@Service
public class SearchEngineService {
  private static final Set<String> STOP_WORDS =
      Set.of("a", "an", "the", "of", "in", "and", "or", "for", "to", "with", "at", "on");
  private static final List<String> FILTERS =
      List.of("faculty", "degreeLevel", "programType", "deliveryMode");

  private record State(
      List<ProgramRecord> docs,
      Map<String, ProgramRecord> byUrl,
      InvertedIndex index,
      SpellChecker spelling,
      TernarySearchTree completion,
      int vocabularySize) {}

  /**
   * One result. {@code wordCounts} is how often each searched word occurs on the page (frequency
   * count); the score is their sum.
   */
  public record Hit(ProgramRecord program, int score, Map<String, Integer> wordCounts) {}

  /**
   * What the inverted index and the spell checker know about one searched word: the number of pages
   * that contain it and its occurrences over all pages.
   */
  public record WordInfo(String word, boolean known, int pages, int occurrences) {}

  /**
   * A page of results. {@code formats} are the data formats the whole query is valid in, for
   * example "postalCode" (data validation).
   */
  public record Result(
      int total,
      List<Hit> hits,
      Map<String, List<String>> suggestions,
      List<WordInfo> words,
      List<String> formats) {}

  private final ProgramDataset dataset;
  private final SearchHistoryService history;
  private final PatternFinderService patternFinder;
  private final InputValidatorService validator;
  private final Tokenizer tokenizer = new Tokenizer();
  private final PageRanker ranker = new PageRanker();
  private final WordCounter counter = new WordCounter();
  private volatile State state; // replaced in one step, so searches never see a half-built index

  public SearchEngineService(
      ProgramDataset dataset,
      SearchHistoryService history,
      PatternFinderService patternFinder,
      InputValidatorService validator) {
    this.dataset = dataset;
    this.history = history;
    this.patternFinder = patternFinder;
    this.validator = validator;
  }

  @PostConstruct
  public void reload() {
    build(dataset.reload());
  }

  void build(List<ProgramRecord> docs) {
    InvertedIndex index = new InvertedIndex(tokenizer);
    Map<String, ProgramRecord> byUrl = new HashMap<>();
    for (int i = 0; i < docs.size(); i++) {
      index.add(i, docs.get(i).text());
      byUrl.put(docs.get(i).url(), docs.get(i));
    }
    Map<String, Integer> vocabulary = index.vocabulary();
    TernarySearchTree completion = new TernarySearchTree();
    vocabulary.forEach(completion::insert);
    state =
        new State(
            docs,
            byUrl,
            index,
            new SpellChecker(vocabulary, new EditDistance()),
            completion,
            vocabulary.size());
  }

  public Result search(
      String query, Map<String, String> filters, int page, int size, boolean record) {
    State s = state;
    List<String> words = new ArrayList<>(new LinkedHashSet<>(tokenizer.words(query)));
    List<String> important = words.stream().filter(w -> !STOP_WORDS.contains(w)).toList();
    if (!important.isEmpty()) words = important;

    Map<Integer, Integer> scores;
    if (words.isEmpty()) { // browse everything
      scores = new HashMap<>();
      for (int i = 0; i < s.docs.size(); i++) scores.put(i, 0);
    } else {
      scores = new HashMap<>(s.index.findAll(words));
      if (record) // every query is logged; unknown words are usually typing mistakes, so they are
        // not counted
        history.record(query, words.stream().filter(s.spelling::isKnown).toList());
    }
    Map<String, List<String>> suggestions = new LinkedHashMap<>();
    if (scores.isEmpty())
      for (String w : words)
        if (!s.spelling.isKnown(w)) suggestions.put(w, s.spelling.suggest(w, 5));

    scores.keySet().removeIf(id -> !matches(s.docs.get(id), filters));
    var ranked = ranker.top(scores, (page + 1) * size);
    Map<String, Map<Integer, Integer>> postings = new LinkedHashMap<>();
    for (String w : words) postings.put(w, s.index.postings(w));
    var hits =
        ranked.stream()
            .skip((long) page * size)
            .map(r ->
                new Hit(
                    withoutText(s.docs.get(r.documentId())),
                    r.score(),
                    wordCounts(postings, r.documentId())))
            .toList();
    List<WordInfo> info = new ArrayList<>();
    postings.forEach((w, p) ->
        info.add(
            new WordInfo(
                w,
                s.spelling.isKnown(w),
                p.size(),
                p.values().stream().mapToInt(Integer::intValue).sum())));
    List<String> formats = query.isBlank() ? List.of() : validator.formatsOf(query);
    return new Result(scores.size(), hits, suggestions, info, formats);
  }

  private static Map<String, Integer> wordCounts(
      Map<String, Map<Integer, Integer>> postings, int documentId) {
    Map<String, Integer> out = new LinkedHashMap<>();
    postings.forEach((w, p) -> out.put(w, p.getOrDefault(documentId, 0)));
    return out;
  }

  private static boolean matches(ProgramRecord p, Map<String, String> filters) {
    return filters.entrySet().stream()
        .allMatch(f ->
            f.getValue() == null
                || f.getValue().isBlank()
                || filterValues(p, f.getKey()).contains(f.getValue()));
  }

  /** One program can have several values; the dataset separates them with "; ". */
  private static List<String> filterValues(ProgramRecord p, String key) {
    String value = key.equals("university") ? p.university() : p.fields().get(key);
    if (value == null) return List.of();
    return switch (key) {
      case "degreeLevel", "programType", "deliveryMode" -> List.of(value.split("; "));
      default -> List.of(value);
    };
  }

  private static ProgramRecord withoutText(ProgramRecord p) {
    return new ProgramRecord(p.university(), p.title(), p.url(), p.crawledAt(), p.fields(), "");
  }

  public Map<String, Set<String>> filterOptions() {
    Map<String, Set<String>> out = new LinkedHashMap<>();
    out.put(
        "university",
        state.docs.stream()
            .map(ProgramRecord::university)
            .collect(Collectors.toCollection(TreeSet::new)));
    for (String f : FILTERS)
      out.put(
          f,
          state.docs.stream()
              .flatMap(p -> filterValues(p, f).stream())
              .collect(Collectors.toCollection(TreeSet::new)));
    return out;
  }

  public List<String> complete(String prefix) {
    return state.completion.complete(prefix, 8);
  }

  public Map<String, Object> spell(String word) {
    boolean known = state.spelling.isKnown(word);
    return Map.of(
        "word",
        word,
        "correct",
        known,
        "suggestions",
        known ? List.of() : state.spelling.suggest(word, 5));
  }

  public Map<String, Object> frequency(String word, String url) {
    return Map.of("word", word, "url", url, "count", counter.count(page(url).text(), word));
  }

  /** Where a word occurs according to the inverted index. */
  public List<Map<String, Object>> indexLookup(String word) {
    State s = state;
    return ranker.top(s.index.postings(word), 50).stream()
        .map(r ->
            Map.<String, Object>of(
                "title",
                s.docs.get(r.documentId()).title(),
                "url",
                s.docs.get(r.documentId()).url(),
                "count",
                r.score()))
        .toList();
  }

  public Map<String, Integer> patterns(String type, String url) {
    if (url != null && !url.isBlank()) return patternFinder.find(type, page(url).text());
    Map<String, Integer> out = new TreeMap<>();
    for (ProgramRecord p : state.docs)
      patternFinder.find(type, p.text()).forEach((k, v) -> out.merge(k, v, Integer::sum));
    return out;
  }

  /** One text found by a pattern: how often it occurs and on how many pages. */
  public record PatternCount(String match, int occurrences, int pages) {}

  /**
   * The texts of one pattern type that occur on the most pages of the dataset, then the most often,
   * at most {@code limit} of them.
   */
  public List<PatternCount> commonPatterns(String type, int limit) {
    Map<String, int[]> counts = new HashMap<>(); // match -> {occurrences, pages}
    for (ProgramRecord p : state.docs)
      patternFinder
          .find(type, p.text())
          .forEach((match, n) -> {
            int[] c = counts.computeIfAbsent(match, k -> new int[2]);
            c[0] += n;
            c[1]++;
          });
    return counts.entrySet().stream()
        .map(e -> new PatternCount(e.getKey(), e.getValue()[0], e.getValue()[1]))
        .sorted(
            Comparator.comparingInt(PatternCount::pages)
                .thenComparingInt(PatternCount::occurrences)
                .reversed()
                .thenComparing(PatternCount::match))
        .limit(Math.max(0, limit))
        .toList();
  }

  /** Every pattern found on one page, by pattern type; types with no match are left out. */
  public Map<String, Map<String, Integer>> pagePatterns(String url) {
    String text = page(url).text();
    Map<String, Map<String, Integer>> out = new LinkedHashMap<>();
    for (String type : patternFinder.types()) {
      Map<String, Integer> found = patternFinder.find(type, text);
      if (!found.isEmpty()) out.put(type, found);
    }
    return out;
  }

  /**
   * Only pages that were already crawled can be used, so the server never opens a URL typed by a
   * user.
   */
  private ProgramRecord page(String url) {
    ProgramRecord p = state.byUrl.get(url);
    if (p == null) throw new NoSuchElementException("That URL has not been crawled.");
    return p;
  }

  public List<Map<String, String>> pages() {
    return state.docs.stream().map(p -> Map.of("title", p.title(), "url", p.url())).toList();
  }

  public Map<String, Integer> stats() {
    return Map.of("programs", state.docs.size(), "vocabulary", state.vocabularySize);
  }
}
