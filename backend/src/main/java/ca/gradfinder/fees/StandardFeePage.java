package ca.gradfinder.fees;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * Reads one University of Alberta "Instructional Fees for Domestic/International Students" page.
 * The page has a group per admission date ("For international students admitted in Fall 2026 until
 * Summer 2027:"), each with a thesis-based table (yearly program fee) and a course-based table
 * (cost per credit). The rates of a new student are those of the group with the latest year; groups
 * "admitted prior to" are skipped.
 */
public final class StandardFeePage {
  /** Standard rates for one residency. Either may be null if the page does not give it. */
  public record Rates(Fee perYear, Fee perCredit) {
    public static final Rates NONE = new Rates(null, null);

    public Fee forStream(Stream stream) {
      return stream == Stream.THESIS ? perYear : perCredit;
    }

    boolean isEmpty() {
      return perYear == null && perCredit == null;
    }
  }

  private static final Pattern YEAR = Pattern.compile("\\b(20\\d{2})\\b");

  private StandardFeePage() {}

  public static Rates parse(String html) {
    Document doc = Jsoup.parse(html);
    Element main = Optional.ofNullable(doc.selectFirst("main")).orElse(doc.body());
    Group best = null, group = null;
    Stream stream = null;
    for (Element e : main.select("h2, h3, table")) { // document order
      String text = e.text();
      switch (e.normalName()) {
        case "h3" -> {
          best = better(best, group);
          group = text.toLowerCase(Locale.ROOT).contains("admitted") ? new Group(text) : null;
          stream = null;
        }
        case "h2" -> {
          Set<Stream> s = Stream.in(text); // "(1) Thesis-Based Programs with Standard Fees"
          stream =
              s.size() == 1 && text.toLowerCase(Locale.ROOT).contains("-based")
                  ? s.iterator().next()
                  : null;
        }
        default -> {
          if (group != null && stream != null) group.read(e, stream);
        }
      }
    }
    best = better(best, group);
    return best == null ? Rates.NONE : best.rates();
  }

  private static Group better(Group a, Group b) {
    if (b == null || b.score() < 0 || b.rates().isEmpty()) return a;
    return a == null || b.score() > a.score() ? b : a;
  }

  /** One admission group and the rates found under it. */
  private static final class Group {
    private final String heading;
    private Fee perYear, perCredit;

    Group(String heading) {
      this.heading = heading;
    }

    /** The latest year in the heading; -1 for students admitted before a date. */
    int score() {
      if (heading.toLowerCase(Locale.ROOT).contains("prior to")) return -1;
      return YEAR.matcher(heading)
          .results()
          .mapToInt(m -> Integer.parseInt(m.group(1)))
          .max()
          .orElse(0);
    }

    Rates rates() {
      return new Rates(perYear, perCredit);
    }

    void read(Element table, Stream stream) {
      for (Element row : table.select("tr")) {
        List<Element> cells = row.select("td");
        if (cells.size() < 2) continue;
        String label = cells.get(0).text().strip().toLowerCase(Locale.ROOT);
        Optional<java.math.BigDecimal> amount = Fee.amountIn(cells.get(1).text());
        if (amount.isEmpty()) continue;
        if (stream == Stream.THESIS
            && label.startsWith("full-time yearly program fee")
            && perYear == null) perYear = new Fee(amount.get(), Fee.Per.YEAR);
        if (stream == Stream.COURSE && label.startsWith("cost per credit") && perCredit == null)
          perCredit = new Fee(amount.get(), Fee.Per.CREDIT);
      }
    }
  }
}
