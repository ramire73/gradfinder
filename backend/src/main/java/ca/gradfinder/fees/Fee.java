package ca.gradfinder.fees;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One tuition amount in Canadian dollars and what it pays for. */
public record Fee(BigDecimal amount, Per per) {
  public enum Per {
    YEAR,
    CREDIT,
    COURSE,
    PROGRAM
  }

  private static final Pattern MONEY = Pattern.compile("\\$\\s?(\\d[\\d,]*(?:\\.\\d+)?)");
  private static final Pattern CREDITS =
      Pattern.compile("(\\d+)\\s*-?\\s*UCW", Pattern.CASE_INSENSITIVE);

  /** The first dollar amount in the text, for example "$10,518.72" -> 10518.72. */
  public static Optional<BigDecimal> amountIn(String text) {
    Matcher m = MONEY.matcher(text == null ? "" : text);
    return m.find() ? Optional.of(new BigDecimal(m.group(1).replace(",", ""))) : Optional.empty();
  }

  /**
   * Reads a unit such as "Per year", "3-UCW", "Per course" or "2-year program". A fee for a course
   * of n credits (UCW) becomes a fee per credit.
   */
  public static Optional<Fee> of(BigDecimal amount, String unit) {
    String u = unit == null ? "" : unit.toLowerCase(Locale.ROOT);
    Matcher credits = CREDITS.matcher(u);
    if (u.contains("program")) return Optional.of(new Fee(amount, Per.PROGRAM));
    if (u.contains("year")) return Optional.of(new Fee(amount, Per.YEAR));
    if (credits.find() && Integer.parseInt(credits.group(1)) > 0)
      return Optional.of(
          new Fee(
              amount.divide(new BigDecimal(credits.group(1)), 2, RoundingMode.HALF_UP),
              Per.CREDIT));
    if (u.contains("course")) return Optional.of(new Fee(amount, Per.COURSE));
    return Optional.empty();
  }

  /** "$826.36" */
  public String text() {
    return "$" + amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
  }
}
