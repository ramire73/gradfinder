package ca.gradfinder.processing;

import ca.gradfinder.common.Regexes;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Writes every full date as YYYY-MM-DD and keeps labels: "August 15, 2026 (Fall 2026)" ->
 * "2026-08-15 (Fall 2026)".
 */
public final class DateNormalizer extends TextNormalizer {
  private static final List<String> MONTHS =
      List.of("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec");
  private static final List<Pattern> FORMATS =
      List.of(Regexes.DAY_MONTH_YEAR, Regexes.MONTH_DAY_YEAR);

  @Override
  public NormalizedValue normalize(String raw) {
    String original = clean(raw), text = original;
    try {
      for (Pattern format : FORMATS) text = format.matcher(text).replaceAll(this::iso);
    } catch (DateTimeException e) {
      return NormalizedValue.unclear(original, "not a real date");
    }
    return Regexes.ISO_DATE_IN_TEXT.matcher(text).find()
        ? NormalizedValue.of(text)
        : NormalizedValue.unclear(original, "no full date");
  }

  private String iso(MatchResult m) {
    int year = Integer.parseInt(m.group("year"));
    int month = MONTHS.indexOf(m.group("month").substring(0, 3).toLowerCase()) + 1;
    return LocalDate.of(year < 100 ? 2000 + year : year, month, Integer.parseInt(m.group("day")))
        .toString();
  }
}
