package ca.gradfinder.processing;

import ca.gradfinder.common.Regexes;
import java.math.BigDecimal;

/** "100.00%" -> 100% */
public final class PercentNormalizer extends TextNormalizer {
  @Override
  public NormalizedValue normalize(String raw) {
    String text = clean(raw);
    if (!Regexes.PERCENT.matcher(text).matches())
      return NormalizedValue.unclear(text, "not a percentage");
    BigDecimal value = new BigDecimal(Regexes.PERCENT_SIGN.matcher(text).replaceAll(""));
    if (value.compareTo(BigDecimal.valueOf(100)) > 0)
      return NormalizedValue.unclear(text, "more than 100%");
    return NormalizedValue.of(value.stripTrailingZeros().toPlainString() + "%");
  }
}
