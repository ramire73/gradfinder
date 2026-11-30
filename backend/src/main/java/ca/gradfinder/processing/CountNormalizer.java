package ca.gradfinder.processing;

import ca.gradfinder.common.Regexes;

/** "1,250" -> 1250 */
public final class CountNormalizer extends TextNormalizer {
  @Override
  public NormalizedValue normalize(String raw) {
    String text = clean(raw);
    return Regexes.WHOLE_NUMBER.matcher(text).matches()
        ? NormalizedValue.of(text.replace(",", ""))
        : NormalizedValue.unclear(text, "not a whole number");
  }
}
