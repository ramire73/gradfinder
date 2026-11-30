package ca.gradfinder.processing;

import ca.gradfinder.common.Regexes;

/** "2025-26" and "2025/26" -> 2025, the year in which the academic year starts. */
public final class EnrolmentYearNormalizer extends TextNormalizer {
  @Override
  public NormalizedValue normalize(String raw) {
    String text = clean(raw);
    if (Regexes.FOUR_DIGIT_YEAR.matcher(text).matches()) return NormalizedValue.of(text);
    if (Regexes.ACADEMIC_YEAR.matcher(text).matches())
      return new NormalizedValue(text.substring(0, 4), text, "");
    return NormalizedValue.unclear(text, "not a year");
  }
}
