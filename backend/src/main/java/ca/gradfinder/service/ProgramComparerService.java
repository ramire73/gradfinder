package ca.gradfinder.service;

import ca.gradfinder.algorithms.TermVector;
import ca.gradfinder.algorithms.TfIdfModel;
import ca.gradfinder.model.ProgramRecord;
import ca.gradfinder.processing.ProcessedProgram;
import ca.gradfinder.processing.ProgramDataset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Finds similar programs at other universities. Each program is described by the subject words of
 * its name, specialization and academic unit, stemmed (computer = computing) and weighted with
 * TF-IDF; two programs are compared with cosine similarity. Only programs with a degree level in
 * common are compared (a Master's is not matched with a PhD).
 */
@Service
public class ProgramComparerService {
  public static final int MAX_MATCHES = 20;

  /** Below this, programs share little more than a common word. */
  public static final double MIN_SCORE = 0.25;

  private static final String SEPARATOR = "; ";

  public record ProgramOption(String university, String title, String url, String degreeLevel) {}

  public record Match(Map<String, String> program, double score, List<String> sharedWords) {}

  public record Comparison(Map<String, String> program, List<Match> matches) {}

  /**
   * {@code words} maps each stem to the word this program uses for it, to show people real words.
   */
  private record Entry(
      ProgramRecord program,
      Map<String, String> row,
      Set<String> levels,
      TermVector vector,
      Map<String, String> words,
      TextFilterService.Words searchable) {}

  private record Model(
      List<ProcessedProgram> source, List<Entry> entries, Map<String, Entry> byUrl) {}

  private final ProgramDataset dataset;
  private final SubjectWordsService subjects = new SubjectWordsService();
  private final TextFilterService filter = new TextFilterService();
  private volatile Model model = new Model(null, List.of(), Map.of());

  public ProgramComparerService(ProgramDataset dataset) {
    this.dataset = dataset;
  }

  /** Every program that can be compared, by university then name. */
  public List<ProgramOption> options() {
    return options("");
  }

  /**
   * The programs whose name, university, degree level or academic unit match every word of the
   * query, by university then name. A blank query gives every program.
   */
  public List<ProgramOption> options(String query) {
    return current().entries.stream()
        .filter(e -> filter.matches(query, e.searchable))
        .map(e ->
            new ProgramOption(
                e.program.university(),
                e.program.title(),
                e.program.url(),
                e.program.fields().getOrDefault("degreeLevel", "")))
        .toList();
  }

  /**
   * The program at this URL and the most similar programs at other universities, most similar
   * first.
   */
  public Comparison compare(String url, int limit) {
    if (limit < 1 || limit > MAX_MATCHES)
      throw new IllegalArgumentException("Limit must be between 1 and " + MAX_MATCHES + ".");
    Model m = current();
    Entry chosen = m.byUrl.get(url);
    if (chosen == null) throw new NoSuchElementException("That program is not in the dataset.");

    List<Match> matches = new ArrayList<>();
    for (Entry other : m.entries) {
      if (other.program.university().equals(chosen.program.university())
          || !sameLevel(chosen, other)) continue;
      double score = chosen.vector.cosine(other.vector);
      if (score < MIN_SCORE) continue;
      List<String> shared =
          chosen.vector.sharedWords(other.vector, 5).stream()
              .map(stem -> chosen.words.getOrDefault(stem, stem))
              .toList();
      matches.add(new Match(other.row, Math.round(score * 1000) / 1000.0, shared));
    }
    matches.sort(
        Comparator.comparingDouble(Match::score)
            .reversed()
            .thenComparing(x -> x.program().get("University"))
            .thenComparing(x -> x.program().get("Program Name")));
    return new Comparison(chosen.row, matches.stream().limit(limit).toList());
  }

  /** If either level is unknown, the programs are still compared. */
  private static boolean sameLevel(Entry a, Entry b) {
    return a.levels.isEmpty() || b.levels.isEmpty() || !Collections.disjoint(a.levels, b.levels);
  }

  /** Rebuilt only when the dataset was reloaded, for example after a crawl. */
  private Model current() {
    List<ProcessedProgram> programs = dataset.programs();
    Model m = model;
    if (m.source == programs) return m;
    synchronized (this) {
      if (model.source != programs) model = build(programs);
      return model;
    }
  }

  private Model build(List<ProcessedProgram> programs) {
    Map<ProcessedProgram, List<String>> stems = new LinkedHashMap<>();
    Map<ProcessedProgram, Map<String, String>> shown = new HashMap<>();
    for (ProcessedProgram p : programs) {
      List<String> list = new ArrayList<>();
      Map<String, String> words = new HashMap<>();
      for (String word : subjects.words(p.program())) {
        String stem = subjects.stem(word);
        words.putIfAbsent(stem, word);
        list.add(stem);
      }
      stems.put(p, list);
      shown.put(p, Map.copyOf(words));
    }
    TfIdfModel tfIdf = new TfIdfModel(stems.values());
    List<Entry> entries = new ArrayList<>();
    Map<String, Entry> byUrl = new HashMap<>();
    stems.forEach((p, list) -> {
      String level = p.program().fields().getOrDefault("degreeLevel", "");
      Set<String> levels = level.isBlank() ? Set.of() : Set.of(level.split(SEPARATOR));
      Map<String, String> f = p.program().fields();
      TextFilterService.Words searchable =
          filter.prepare(
              String.join(
                  " ",
                  p.program().title(),
                  p.program().university(),
                  level,
                  f.getOrDefault("academicUnit", ""),
                  f.getOrDefault("specialization", "")));
      Entry e =
          new Entry(
              p.program(), dataset.row(p), levels, tfIdf.vector(list), shown.get(p), searchable);
      entries.add(e);
      byUrl.put(p.program().url(), e);
    });
    return new Model(programs, List.copyOf(entries), Map.copyOf(byUrl));
  }
}
