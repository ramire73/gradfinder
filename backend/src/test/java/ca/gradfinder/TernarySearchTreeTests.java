package ca.gradfinder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.gradfinder.algorithms.TernarySearchTree;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class TernarySearchTreeTests {
  private static TernarySearchTree tree(Object... wordsAndCounts) {
    var t = new TernarySearchTree();
    for (int i = 0; i < wordsAndCounts.length; i += 2)
      t.insert((String) wordsAndCounts[i], (Integer) wordsAndCounts[i + 1]);
    return t;
  }

  @Test
  void findsEveryWordWithThePrefix() {
    var t = tree("data", 1, "database", 1, "datum", 1, "dance", 1, "art", 1);
    assertEquals(Set.of("data", "database", "datum"), Set.copyOf(t.complete("dat", 10)));
    assertEquals(List.of("art"), t.complete("a", 10));
  }

  @Test
  void mostFrequentFirstThenAlphabetical() {
    var t = tree("computer", 2, "computing", 7, "compute", 2, "biology", 9);
    assertEquals(List.of("computing", "compute", "computer"), t.complete("comp", 10));
  }

  @Test
  void prefixThatIsAWordIsIncluded() {
    var t = tree("art", 5, "arts", 3, "artificial", 1);
    assertEquals(List.of("art", "arts", "artificial"), t.complete("art", 10));
    assertEquals(List.of("artificial"), t.complete("artificial", 10));
  }

  @Test
  void ignoresCaseAndSpaces() {
    var t = tree("Thesis", 1);
    assertEquals(List.of("thesis"), t.complete("  THE ", 10));
    assertTrue(t.contains("THESIS"));
  }

  @Test
  void noMatchesGivesAnEmptyList() {
    var t = tree("data", 1);
    assertTrue(t.complete("xyz", 10).isEmpty());
    assertTrue(t.complete("datas", 10).isEmpty()); // longer than any word
    assertTrue(t.complete("", 10).isEmpty());
    assertTrue(t.complete(null, 10).isEmpty());
    assertTrue(new TernarySearchTree().complete("a", 10).isEmpty());
  }

  @Test
  void limitKeepsTheTopResults() {
    var t = tree("a1", 1, "a2", 2, "a3", 3, "a4", 4);
    assertEquals(List.of("a4", "a3"), t.complete("a", 2));
    assertThrows(IllegalArgumentException.class, () -> t.complete("a", 0));
  }

  @Test
  void insertingAgainReplacesTheFrequency() {
    var t = tree("law", 1, "lab", 5);
    t.insert("law", 9);
    assertEquals(List.of("law", "lab"), t.complete("la", 10));
    assertEquals(2, t.size());
  }

  @Test
  void prefixesOfWordsAreNotWords() {
    var t = tree("database", 1);
    assertFalse(t.contains("data"));
    assertTrue(t.contains("database"));
    assertEquals(1, t.size());
  }

  @Test
  void rejectsBadInput() {
    var t = new TernarySearchTree();
    assertThrows(IllegalArgumentException.class, () -> t.insert("", 1));
    assertThrows(IllegalArgumentException.class, () -> t.insert(null, 1));
    assertThrows(IllegalArgumentException.class, () -> t.insert("word", 0));
    assertFalse(t.contains(null));
  }

  @Test
  void matchesASimpleScanOnManyWords() {
    var random = new Random(42);
    var t = new TernarySearchTree();
    Map<String, Integer> words = new TreeMap<>();
    for (int i = 0; i < 2000; i++) {
      var w = new StringBuilder();
      for (int n = 1 + random.nextInt(8); n > 0; n--) w.append((char) ('a' + random.nextInt(5)));
      int f = 1 + random.nextInt(20);
      words.put(w.toString(), f);
      t.insert(w.toString(), f);
    }
    assertEquals(words.size(), t.size());
    for (String prefix : List.of("a", "ab", "cde", "eeee", "b")) {
      var expected =
          words.entrySet().stream()
              .filter(e -> e.getKey().startsWith(prefix))
              .sorted(
                  Map.Entry.<String, Integer>comparingByValue()
                      .reversed()
                      .thenComparing(Map.Entry.comparingByKey()))
              .limit(15)
              .map(Map.Entry::getKey)
              .toList();
      assertEquals(expected, t.complete(prefix, 15), prefix);
    }
  }
}
