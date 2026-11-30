package ca.gradfinder.processing;

import ca.gradfinder.common.Regexes;
import java.math.BigDecimal;
import java.util.List;
import java.util.regex.MatchResult;

/**
 * "$7,600.00 (2026-27 Fall/Winter)" -> 7600.00, with "2026-27 Fall/Winter" kept as a note. Canadian
 * dollars only.
 */
public final class MoneyNormalizer extends TextNormalizer {
  @Override
  public NormalizedValue normalize(String raw) {
    String text = clean(raw);
    if (text.equalsIgnoreCase("No application fee")) return new NormalizedValue("0.00", text, "");
    if (Regexes.PLAIN_AMOUNT.matcher(text).matches()) return NormalizedValue.of(number(text));
    if (Regexes.FOREIGN_CURRENCY.matcher(text).find())
      return NormalizedValue.unclear(text, "not in Canadian dollars");
    List<MatchResult> amounts = Regexes.DOLLAR_AMOUNT.matcher(text).results().toList();
    if (amounts.size() != 1 || text.indexOf('$') != text.lastIndexOf('$'))
      return NormalizedValue.unclear(
          text, amounts.isEmpty() ? "no amount found" : "more than one amount");
    MatchResult m = amounts.getFirst();
    if (!Regexes.PLAIN_AMOUNT.matcher(m.group(1)).matches())
      return NormalizedValue.unclear(text, "more than two decimals");
    String rest =
        Regexes.CANADIAN_CURRENCY
            .matcher(text.substring(0, m.start()) + " " + text.substring(m.end()))
            .replaceAll("")
            .strip();
    if (Regexes.BRACKETED.matcher(rest).matches()) rest = rest.substring(1, rest.length() - 1);
    else if (!rest.isEmpty()) rest = text; // a sentence only makes sense as a whole
    return new NormalizedValue(number(m.group(1)), clean(rest), "");
  }

  private String number(String amount) {
    return new BigDecimal(amount.replace(",", "")).setScale(2).toPlainString();
  }
}
