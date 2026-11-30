package ca.gradfinder.service;

import ca.gradfinder.model.ProgramRecord;
import ca.gradfinder.processing.ProcessedProgram;
import ca.gradfinder.processing.ProgramDataset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Service;

/**
 * Summary statistics of the dataset: how many programs have each degree level, program type,
 * faculty, mode of delivery and program components, and the most common fields of study. For all
 * universities or one.
 */
@Service
public class DatasetSummaryService {
  public static final String NOT_GIVEN = "Not given";
  public static final String OTHER = "Other";
  public static final int MAX_LIMIT = 50;
  private static final String SEPARATOR = "; ";

  /**
   * A field shown in the summary. Multi-valued fields count a program once for each of its values.
   */
  private record Category(String key, String label, boolean multiValued) {}

  private static final List<Category> CATEGORIES =
      List.of(
          new Category("degreeLevel", "Degree level", true),
          new Category("programType", "Program type", true),
          new Category("deliveryMode", "Mode of delivery", true),
          new Category("programComponents", "Program components", true),
          new Category("faculty", "Faculty", false));

  public record Count(String value, int programs) {}

  /**
   * {@code counts} is sorted by count; the tail is folded into "Other", and "Not given" is always
   * last.
   */
  public record Breakdown(String key, String label, List<Count> counts) {}

  public record Summary(
      String university,
      int programs,
      int universities,
      List<Breakdown> breakdowns,
      List<Count> fields) {}

  private final ProgramDataset dataset;
  private final SubjectWordsService subjects = new SubjectWordsService();

  public DatasetSummaryService(ProgramDataset dataset) {
    this.dataset = dataset;
  }

  /**
   * @param university one university, or blank for all
   * @param limit how many values to show per breakdown before folding the rest into "Other"
   */
  public Summary summarize(String university, int limit) {
    if (limit < 1 || limit > MAX_LIMIT)
      throw new IllegalArgumentException("Limit must be between 1 and " + MAX_LIMIT + ".");
    boolean all = university == null || university.isBlank();
    List<ProgramRecord> programs =
        dataset.programs().stream()
            .map(ProcessedProgram::program)
            .filter(p -> all || p.university().equals(university.strip()))
            .toList();
    if (!all && programs.isEmpty())
      throw new NoSuchElementException("No programs for that university.");

    List<Breakdown> breakdowns =
        CATEGORIES.stream()
            .map(c -> new Breakdown(c.key, c.label, fold(countValues(programs, c), limit)))
            .toList();
    int universities = (int) programs.stream().map(ProgramRecord::university).distinct().count();
    return new Summary(
        all ? "" : university.strip(),
        programs.size(),
        universities,
        breakdowns,
        commonFields(programs, limit));
  }

  private static Map<String, Integer> countValues(List<ProgramRecord> programs, Category c) {
    Map<String, Integer> counts = new HashMap<>();
    for (ProgramRecord p : programs) {
      String value = p.fields().getOrDefault(c.key, "").strip();
      if (value.isEmpty()) {
        counts.merge(NOT_GIVEN, 1, Integer::sum);
        continue;
      }
      Collection<String> values =
          c.multiValued ? new LinkedHashSet<>(List.of(value.split(SEPARATOR))) : List.of(value);
      for (String v : values) if (!v.isBlank()) counts.merge(v.strip(), 1, Integer::sum);
    }
    return counts;
  }

  /**
   * Most common first (ties alphabetical), at most {@code limit} values, then "Other", then "Not
   * given".
   */
  private static List<Count> fold(Map<String, Integer> counts, int limit) {
    Integer notGiven = counts.remove(NOT_GIVEN);
    List<Count> sorted = sorted(counts);
    List<Count> out = new ArrayList<>(sorted.subList(0, Math.min(limit, sorted.size())));
    int rest = sorted.stream().skip(limit).mapToInt(Count::programs).sum();
    if (rest > 0) out.add(new Count(OTHER + " (" + (sorted.size() - limit) + ")", rest));
    if (notGiven != null) out.add(new Count(NOT_GIVEN, notGiven));
    return out;
  }

  /**
   * The fields of study that most programs have in common, from their subject words. Related forms
   * count as one field (computer = computing) and each program counts once per field; the word
   * shown is the form most programs use.
   */
  private List<Count> commonFields(List<ProgramRecord> programs, int limit) {
    Map<String, Integer> programsPerStem = new HashMap<>();
    Map<String, Map<String, Integer>> formsPerStem = new HashMap<>();
    for (ProgramRecord p : programs) {
      Map<String, String> stems = new LinkedHashMap<>();
      for (String word : subjects.words(p)) stems.putIfAbsent(subjects.stem(word), word);
      stems.forEach((stem, word) -> {
        programsPerStem.merge(stem, 1, Integer::sum);
        formsPerStem.computeIfAbsent(stem, k -> new HashMap<>()).merge(word, 1, Integer::sum);
      });
    }
    Map<String, Integer> byWord = new HashMap<>();
    programsPerStem.forEach(
        (stem, n) -> byWord.put(sorted(formsPerStem.get(stem)).getFirst().value(), n));
    return sorted(byWord).stream()
        .filter(c -> c.programs() > 1)
        .limit(limit)
        .toList(); // a field of one program is not "common"
  }

  private static List<Count> sorted(Map<String, Integer> counts) {
    return counts.entrySet().stream()
        .sorted(
            Map.Entry.<String, Integer>comparingByValue()
                .reversed()
                .thenComparing(Map.Entry.comparingByKey()))
        .map(e -> new Count(e.getKey(), e.getValue()))
        .toList();
  }
}
