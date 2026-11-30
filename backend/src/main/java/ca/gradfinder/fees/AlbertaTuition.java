package ca.gradfinder.fees;

import ca.gradfinder.algorithms.EditDistance;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Tuition of University of Alberta graduate programs. Program pages do not list it, so the crawler
 * reads the standard fee pages and the non-standard fee list once per crawl and hands them to
 * {@link #update}. The sources are saved, so later parses (and restarts) use the last fees read.
 *
 * <p>A program on the non-standard list gets its listed fees and never the standard rates. Fees per
 * program or per course are left out, because there is no column for them.
 */
@Component
public class AlbertaTuition {
  private static final Logger log = LoggerFactory.getLogger(AlbertaTuition.class);
  private static final String DOMESTIC = "domestic.html",
      INTERNATIONAL = "international.html",
      NON_STANDARD = "non-standard.txt";

  /**
   * Program pages that state their own tuition, for example "Estimated Total Program Tuition
   * (2026-27): $9,916.32".
   */
  private static final Pattern OWN_TUITION =
      Pattern.compile("(?i)program tuition|non-standard fee|tuition is calculated per course");

  private record Sources(
      StandardFeePage.Rates domestic,
      StandardFeePage.Rates international,
      List<NonStandardFeeList.Entry> nonStandard) {}

  private final Path dir;
  private final ProgramNameMatcher matcher = new ProgramNameMatcher(new EditDistance());
  private volatile Sources sources =
      new Sources(StandardFeePage.Rates.NONE, StandardFeePage.Rates.NONE, List.of());

  /** Without saved fees; nothing is written to disk. */
  public AlbertaTuition() {
    this.dir = null;
  }

  @Autowired
  public AlbertaTuition(@Value("${gradfinder.data-dir}") String dataDir) {
    this.dir = Path.of(dataDir, "html", "ualberta", "fees");
    try {
      if (Files.exists(dir.resolve(DOMESTIC)) && Files.exists(dir.resolve(INTERNATIONAL)))
        sources =
            parse(
                Files.readString(dir.resolve(DOMESTIC)),
                Files.readString(dir.resolve(INTERNATIONAL)),
                Files.exists(dir.resolve(NON_STANDARD))
                    ? Files.readString(dir.resolve(NON_STANDARD))
                    : null);
    } catch (IOException | RuntimeException e) {
      log.warn("Could not read the saved University of Alberta fees: {}", e.getMessage());
    }
  }

  /**
   * Replaces the fees. A null non-standard list keeps the one read before.
   *
   * @throws IllegalArgumentException if a fee page has no standard rates (the page changed), and
   *     nothing is replaced
   */
  public void update(String domesticHtml, String internationalHtml, String nonStandardText)
      throws IOException {
    Sources next = parse(domesticHtml, internationalHtml, nonStandardText);
    if (next.domestic().isEmpty() || next.international().isEmpty())
      throw new IllegalArgumentException("No standard rates found on the fee pages");
    if (dir != null) {
      Files.createDirectories(dir);
      Files.writeString(dir.resolve(DOMESTIC), domesticHtml);
      Files.writeString(dir.resolve(INTERNATIONAL), internationalHtml);
      if (nonStandardText != null) Files.writeString(dir.resolve(NON_STANDARD), nonStandardText);
    }
    sources = next;
  }

  private Sources parse(String domesticHtml, String internationalHtml, String nonStandardText) {
    List<NonStandardFeeList.Entry> list =
        nonStandardText == null ? sources.nonStandard() : NonStandardFeeList.parse(nonStandardText);
    return new Sources(
        StandardFeePage.parse(domesticHtml), StandardFeePage.parse(internationalHtml), list);
  }

  /**
   * Tuition fields (keys from ProgramFields) for one program.
   *
   * @param programType for example "Course Based, Thesis Based"
   * @param feesText the "Tuition and Fees" text of the program page, may be null
   */
  public Map<String, String> fieldsFor(String title, String programType, String feesText) {
    Sources s = sources;
    List<NonStandardFeeList.Entry> listed = bestMatches(s.nonStandard(), title);
    boolean standard =
        listed.isEmpty() && (feesText == null || !OWN_TUITION.matcher(feesText).find());
    Set<Stream> streams = Stream.in(programType);
    Map<String, List<String>> out = new LinkedHashMap<>();
    if (streams.isEmpty()) { // unknown type: only an entry for the whole program can be used
      listed.stream()
          .filter(e -> e.stream() == null)
          .findFirst()
          .ifPresent(e -> add(out, e.fees(), null, true));
      return join(out);
    }
    for (Stream stream : streams) {
      Map<Residency, Fee> fees = new EnumMap<>(Residency.class);
      if (standard) {
        Optional.ofNullable(s.domestic().forStream(stream))
            .ifPresent(f -> fees.put(Residency.DOMESTIC, f));
        Optional.ofNullable(s.international().forStream(stream))
            .ifPresent(f -> fees.put(Residency.INTERNATIONAL, f));
      } else {
        listed.stream()
            .filter(e -> e.stream() == stream)
            .findFirst()
            .or(() -> listed.stream().filter(e -> e.stream() == null).findFirst())
            .ifPresent(e -> fees.putAll(e.fees()));
      }
      add(out, fees, streams.size() > 1 ? stream : null, streams.size() == 1);
    }
    return join(out);
  }

  /** The entries with the longest matching name; several when the list has one per stream. */
  private List<NonStandardFeeList.Entry> bestMatches(
      List<NonStandardFeeList.Entry> list, String title) {
    int best = 0;
    List<NonStandardFeeList.Entry> out = new ArrayList<>();
    for (NonStandardFeeList.Entry e : list) {
      int score = matcher.score(e.name(), title);
      if (score > best) {
        best = score;
        out.clear();
      }
      if (score > 0 && score == best) out.add(e);
    }
    return out;
  }

  private static void add(
      Map<String, List<String>> out, Map<Residency, Fee> fees, Stream label, boolean firstYear) {
    fees.forEach((residency, fee) -> {
      String text = fee.text() + (label == null ? "" : " (" + label.label() + ")");
      switch (fee.per()) {
        case YEAR -> {
          out.computeIfAbsent("tuitionPerYear" + residency.column(), k -> new ArrayList<>())
              .add(text);
          if (firstYear)
            out.computeIfAbsent(
                    "tuition" + residency.column() + "FirstYear", k -> new ArrayList<>())
                .add(text);
        }
        case CREDIT ->
            out.computeIfAbsent("tuitionPerCredit" + residency.column(), k -> new ArrayList<>())
                .add(text);
        default -> {} // per course or per program: no column
      }
    });
  }

  private static Map<String, String> join(Map<String, List<String>> values) {
    Map<String, String> out = new LinkedHashMap<>();
    values.forEach((key, list) -> out.put(key, String.join("; ", list)));
    return out;
  }
}
