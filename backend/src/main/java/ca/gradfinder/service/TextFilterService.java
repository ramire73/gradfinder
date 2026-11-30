package ca.gradfinder.service;

import ca.gradfinder.algorithms.Stemmer;
import ca.gradfinder.algorithms.Tokenizer;
import ca.gradfinder.common.Regexes;
import java.text.Normalizer;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Filters short texts such as program names while someone types. Every word of the query must match
 * a word of the text, either as its beginning ("comp" matches "Computing") or by stem ("computer"
 * matches "Computing"). Accents and case are ignored, so "etudes" matches "Études".
 */
public final class TextFilterService {
  private final Tokenizer tokenizer = new Tokenizer();
  private final Stemmer stemmer = new Stemmer();

  /** The words of a text, prepared once and then tested against many queries. */
  public record Words(List<String> words, Set<String> stems) {}

  public Words prepare(String text) {
    List<String> words = tokenizer.words(plain(text));
    Set<String> stems = new HashSet<>();
    for (String w : words) stems.add(stemmer.stem(w));
    return new Words(List.copyOf(words), Set.copyOf(stems));
  }

  /** A blank query matches everything. */
  public boolean matches(String query, Words text) {
    for (String q : tokenizer.words(plain(query))) {
      boolean found =
          text.stems().contains(stemmer.stem(q))
              || text.words().stream().anyMatch(w -> w.startsWith(q));
      if (!found) return false;
    }
    return true;
  }

  private static String plain(String text) {
    return Regexes.COMBINING_MARK
        .matcher(Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFD))
        .replaceAll("");
  }
}
