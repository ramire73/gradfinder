package ca.gradfinder.algorithms;

import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A sparse vector of word weights, scaled to length 1, so the cosine similarity of two vectors is
 * just their dot product: 1 means the same words in the same proportions, 0 means no word in
 * common.
 */
public final class TermVector {
  public static final TermVector EMPTY = new TermVector(Map.of());
  private final Map<String, Double> weights;

  private TermVector(Map<String, Double> weights) {
    this.weights = weights;
  }

  /** Scales the weights to length 1. Words with a weight of 0 or less are dropped. */
  public static TermVector of(Map<String, Double> raw) {
    double length =
        Math.sqrt(raw.values().stream().filter(w -> w > 0).mapToDouble(w -> w * w).sum());
    if (length == 0) return EMPTY;
    Map<String, Double> unit = new HashMap<>();
    raw.forEach((word, w) -> {
      if (w > 0) unit.put(word, w / length);
    });
    return new TermVector(Collections.unmodifiableMap(unit));
  }

  public boolean isEmpty() {
    return weights.isEmpty();
  }

  public double weight(String word) {
    return weights.getOrDefault(word, 0.0);
  }

  /** Cosine similarity between 0 and 1. Loops over the smaller vector only. */
  public double cosine(TermVector other) {
    TermVector small = weights.size() <= other.weights.size() ? this : other;
    TermVector large = small == this ? other : this;
    double dot = 0;
    for (var e : small.weights.entrySet()) dot += e.getValue() * large.weight(e.getKey());
    return Math.min(1.0, dot); // rounding can give 1.0000000002
  }

  /** The shared words that add most to the similarity, strongest first. */
  public List<String> sharedWords(TermVector other, int limit) {
    return weights.keySet().stream()
        .filter(other.weights::containsKey)
        .sorted(
            Comparator.comparingDouble((String w) -> weight(w) * other.weight(w))
                .reversed()
                .thenComparing(Comparator.naturalOrder()))
        .limit(limit)
        .toList();
  }
}
