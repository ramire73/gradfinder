package ca.gradfinder.fees;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/** The two kinds of graduate program, which are charged differently. */
public enum Stream {
  THESIS("thesis-based"),
  COURSE("course-based");

  private final String label;

  Stream(String label) {
    this.label = label;
  }

  public String label() {
    return label;
  }

  /** "Course Based, Thesis Based" -> both streams. Unknown text gives none. */
  public static Set<Stream> in(String text) {
    Set<Stream> out = EnumSet.noneOf(Stream.class);
    String t = text == null ? "" : text.toLowerCase(Locale.ROOT);
    if (t.contains("thesis")) out.add(THESIS);
    if (t.contains("course")) out.add(COURSE);
    return out;
  }
}
