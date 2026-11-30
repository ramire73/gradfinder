package ca.gradfinder.fees;

import ca.gradfinder.algorithms.StringDistance;
import ca.gradfinder.common.Regexes;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Decides whether a name from a fee list names a program page title, for example "Certificate in AI
 * and Health" and "Online Graduate Certificate in AI and Health". The listed words must begin the
 * title, so "Master of Engineering" matches "Master of Engineering (Civil Engineering)" but not
 * "Master of Business Administration Master of Engineering Combined Degrees Program". Long words
 * may differ by one letter, which allows typos and plurals.
 */
public final class ProgramNameMatcher {
  private static final Set<String> IGNORED =
      Set.of(
          "of",
          "in",
          "and",
          "the",
          "en",
          "et",
          "de",
          "des",
          "du",
          "la",
          "le",
          "graduate",
          "online",
          "program",
          "programme",
          "specialization");
  private final StringDistance distance;

  public ProgramNameMatcher(StringDistance distance) {
    this.distance = distance;
  }

  /**
   * Number of listed words that begin the title, or 0 if the name does not match. A longer match is
   * more specific.
   */
  public int score(String listedName, String title) {
    List<String> name =
        words(
            Regexes.PROGRAM_NAME_SUFFIX
                .matcher(Regexes.BRACKETED.matcher(listedName).replaceAll(" "))
                .replaceFirst(""));
    List<String> page = words(title);
    if (name.isEmpty() || name.size() > page.size()) return 0;
    for (int i = 0; i < name.size(); i++) if (!same(name.get(i), page.get(i))) return 0;
    return name.size();
  }

  private boolean same(String a, String b) {
    return a.equals(b) || (Math.min(a.length(), b.length()) >= 6 && distance.between(a, b) <= 1);
  }

  static List<String> words(String text) {
    String unaccented =
        Regexes.COMBINING_MARK
            .matcher(Normalizer.normalize(text, Normalizer.Form.NFD))
            .replaceAll("")
            .toLowerCase(Locale.ROOT)
            .replace("&", " and ");
    String plain = Regexes.PHD.matcher(unaccented).replaceAll("doctor of philosophy");
    List<String> out = new ArrayList<>();
    for (String w : Regexes.NOT_LOWER_ALPHANUMERIC.split(plain))
      if (w.length() > 1 && !IGNORED.contains(w)) out.add(w);
    return out;
  }
}
