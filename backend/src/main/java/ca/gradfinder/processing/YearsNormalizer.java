package ca.gradfinder.processing;

import ca.gradfinder.common.Regexes;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;

/** "1 years" -> "1 year". Labels are kept: "4 years (thesis-based); 6 years (course-based)". */
public final class YearsNormalizer extends TextNormalizer {
  @Override
  public NormalizedValue normalize(String raw) {
    String text = clean(raw);
    List<String> out = new ArrayList<>();
    for (String part : Regexes.SEMICOLON_SEPARATOR.split(text)) {
      Matcher m = Regexes.YEARS_WITH_LABEL.matcher(part);
      if (!m.matches()) return NormalizedValue.unclear(text, "not a number of years");
      out.add(
          m.group(1)
              + (m.group(1).equals("1") ? " year" : " years")
              + (m.group(2) == null ? "" : m.group(2)));
    }
    return NormalizedValue.of(String.join("; ", out));
  }
}
