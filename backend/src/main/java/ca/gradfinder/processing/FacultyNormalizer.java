package ca.gradfinder.processing;

import ca.gradfinder.common.Regexes;

/**
 * Faculty names in the wording of the base file, "Faculty of Science". Some universities give only
 * "Science"; a name that already says what it is ("Alberta School of Business", "Campus
 * Saint-Jean") is kept.
 */
public class FacultyNormalizer extends TextNormalizer {
  @Override
  public NormalizedValue normalize(String raw) {
    NormalizedValue v = super.normalize(raw);
    if (!v.problem().isEmpty()
        || v.value().isEmpty()
        || Regexes.FACULTY_KIND.matcher(v.value()).find()) return v;
    return NormalizedValue.of("Faculty of " + v.value());
  }
}
