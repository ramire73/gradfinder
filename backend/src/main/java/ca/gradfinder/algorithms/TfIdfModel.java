package ca.gradfinder.algorithms;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * TF-IDF weighting. A word weighs more the more often it appears in a document (term frequency) and
 * the fewer documents contain it (inverse document frequency), so "bioinformatics" matters much
 * more than a word every program shares.
 */
public final class TfIdfModel {
  private final Map<String, Integer> documentFrequency = new HashMap<>();
  private final int documents;

  /** Each document is given as its list of words. */
  public TfIdfModel(Collection<List<String>> corpus) {
    Objects.requireNonNull(corpus, "corpus");
    for (List<String> doc : corpus)
      new HashSet<>(doc).forEach(w -> documentFrequency.merge(w, 1, Integer::sum));
    this.documents = corpus.size();
  }

  /** Smoothed IDF: never 0 and defined for words no document contains. */
  public double idf(String word) {
    return Math.log((1.0 + documents) / (1.0 + documentFrequency.getOrDefault(word, 0))) + 1.0;
  }

  /**
   * Term frequency is log-scaled (1 + ln count), so a word repeated many times does not drown out
   * the others.
   */
  public TermVector vector(List<String> words) {
    Map<String, Double> tf = new HashMap<>();
    for (String w : words) tf.merge(w, 1.0, Double::sum);
    tf.replaceAll((w, count) -> (1 + Math.log(count)) * idf(w));
    return TermVector.of(tf);
  }
}
