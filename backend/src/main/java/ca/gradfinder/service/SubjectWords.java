package ca.gradfinder.service;

import ca.gradfinder.algorithms.Stemmer;
import ca.gradfinder.algorithms.Tokenizer;
import ca.gradfinder.model.ProgramRecord;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The subject words of a program: its name without the degree type, its specialization and academic
 * unit, without function words and words too general to tell subjects apart. Used to compare
 * programs and to find the most common fields of study.
 */
public final class SubjectWords {
  /** "Master of Science", "Doctor of Philosophy"...: the type of degree, not its subject. */
  private static final Pattern DEGREE_NAME =
      Pattern.compile(
          "(?i)\\b(master|doctor|bachelor)('?s)? of (applied"
              + " science|science|arts|philosophy|engineering)\\b");

  /**
   * Function words (English and French), degree words, and words so general that sharing only them
   * is no match ("Computer Science" is not like "Biological Sciences").
   */
  private static final Set<String> IGNORED =
      Set.of(
          "a",
          "an",
          "the",
          "of",
          "in",
          "and",
          "or",
          "for",
          "to",
          "with",
          "at",
          "on",
          "de",
          "des",
          "du",
          "en",
          "et",
          "la",
          "le",
          "les",
          "science",
          "sciences",
          "studies",
          "arts",
          "master",
          "masters",
          "doctor",
          "doctoral",
          "doctorate",
          "phd",
          "msc",
          "ma",
          "meng",
          "masc",
          "med",
          "mfa",
          "certificate",
          "certificat",
          "diploma",
          "graduate",
          "program",
          "programs",
          "degree",
          "combined",
          "embedded",
          "faculty",
          "faculté",
          "research",
          "area",
          "leadership",
          "advanced",
          "applied",
          "department",
          "school",
          "institute",
          "centre",
          "center",
          "division",
          "unit");

  private final Tokenizer tokenizer = new Tokenizer();
  private final Stemmer stemmer = new Stemmer();

  /** The subject words as written (lower case), in order. */
  public List<String> words(ProgramRecord p) {
    String title = DEGREE_NAME.matcher(p.title()).replaceAll(" ");
    String text =
        String.join(
            " ",
            title,
            p.fields().getOrDefault("specialization", ""),
            p.fields().getOrDefault("academicUnit", ""));
    return tokenizer.words(text).stream()
        .filter(w -> !IGNORED.contains(w) && w.length() > 1)
        .toList();
  }

  /** The stem used to match related forms: computer and computing are the same subject. */
  public String stem(String word) {
    return stemmer.stem(word);
  }
}
