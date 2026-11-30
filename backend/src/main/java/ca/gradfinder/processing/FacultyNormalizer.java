package ca.gradfinder.processing;

import java.util.regex.Pattern;

/**
 * Faculty names in the wording of the base file, "Faculty of Science". Some universities give only
 * "Science"; a name that already says what it is ("Alberta School of Business", "Campus
 * Saint-Jean") is kept.
 */
public class FacultyNormalizer extends TextNormalizer {
  private static final Pattern HAS_KIND =
      Pattern.compile(
          "(?iU)\\b(faculty|faculté|school|college|campus|institute|department|division|centre|center)\\b");

  @Override
  public NormalizedValue normalize(String raw) {
    NormalizedValue v = super.normalize(raw);
    if (!v.problem().isEmpty() || v.value().isEmpty() || HAS_KIND.matcher(v.value()).find())
      return v;
    return NormalizedValue.of("Faculty of " + v.value());
  }
}
