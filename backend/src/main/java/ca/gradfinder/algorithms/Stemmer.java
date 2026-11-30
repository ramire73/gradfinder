package ca.gradfinder.algorithms;

import java.util.List;
import java.util.Locale;

/**
 * A light suffix-stripping stemmer, so that related forms of a word compare equal: computer /
 * computing / computational become "comput", biology / biological become "biolog". Rules are
 * applied until none matches; a rule is skipped if it would leave a stem that is too short. There
 * is no rule for "-ics", so physics ("physic") stays apart from physical ("phys"). The stem is only
 * used for matching, never shown.
 */
public final class Stemmer {
  private record Rule(String suffix, String replacement, int minStem) {}

  /** Longest suffixes first, so "ations" is tried before "s". */
  private static final List<Rule> RULES =
      List.of(
          new Rule("ations", "", 4),
          new Rule("ation", "", 4),
          new Rule("ments", "", 4),
          new Rule("ment", "", 4),
          new Rule("ings", "", 4),
          new Rule("ing", "", 4),
          new Rule("ical", "", 4),
          new Rule("ies", "y", 3),
          new Rule("ers", "", 4),
          new Rule("er", "", 4),
          new Rule("al", "", 4),
          new Rule("y", "", 4),
          new Rule("s", "", 3));

  public String stem(String word) {
    String w = word.toLowerCase(Locale.ROOT);
    for (int round = 0;
        round < 5;
        round++) { // a few rounds: "computational" -> "computation" -> "comput"
      String next = once(w);
      if (next.equals(w)) break;
      w = next;
    }
    return w;
  }

  private String once(String w) {
    for (Rule r : RULES) {
      if (!w.endsWith(r.suffix)) continue;
      if (r.suffix.equals("s") && (w.endsWith("ss") || w.endsWith("us") || w.endsWith("is")))
        return w; // business, campus, analysis
      int stemLength = w.length() - r.suffix.length();
      if (stemLength >= r.minStem) return w.substring(0, stemLength) + r.replacement;
    }
    return w;
  }
}
