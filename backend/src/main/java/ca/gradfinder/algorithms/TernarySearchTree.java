package ca.gradfinder.algorithms;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Ternary search tree (a trie that stores one character per node) for word completion.
 *
 * <p>Each node has three children: smaller characters on the left, the next character of the word
 * in the middle, and larger characters on the right. This uses far less memory than a trie with a
 * child map per node. Completions are ordered by word frequency, then alphabetically.
 */
public final class TernarySearchTree {
  private static final class Node {
    final char c;
    Node left, middle, right;
    int frequency; // > 0 when a word ends here

    Node(char c) {
      this.c = c;
    }
  }

  private Node root;
  private int size;

  /** Adds a word, or replaces its frequency if it is already there. */
  public void insert(String word, int frequency) {
    if (word == null || word.isEmpty())
      throw new IllegalArgumentException("Word must not be empty.");
    if (frequency < 1) throw new IllegalArgumentException("Frequency must be at least 1.");
    String key = word.toLowerCase(Locale.ROOT);
    if (root == null) root = new Node(key.charAt(0));
    Node node = root;
    int i = 0;
    while (true) { // iterative, so long words cannot overflow the stack
      char c = key.charAt(i);
      if (c < node.c) node = node.left == null ? (node.left = new Node(c)) : node.left;
      else if (c > node.c) node = node.right == null ? (node.right = new Node(c)) : node.right;
      else if (i < key.length() - 1) {
        i++;
        if (node.middle == null) node.middle = new Node(key.charAt(i));
        node = node.middle;
      } else {
        if (node.frequency == 0) size++;
        node.frequency = frequency;
        return;
      }
    }
  }

  public boolean contains(String word) {
    if (word == null || word.isEmpty()) return false;
    Node node = find(word.toLowerCase(Locale.ROOT));
    return node != null && node.frequency > 0;
  }

  public int size() {
    return size;
  }

  /** Up to {@code limit} words starting with the prefix, most frequent first. */
  public List<String> complete(String input, int limit) {
    if (limit < 1) throw new IllegalArgumentException("Limit must be at least 1.");
    if (input == null || input.isBlank()) return List.of();
    String prefix = input.strip().toLowerCase(Locale.ROOT);
    Node node = find(prefix);
    if (node == null) return List.of();

    List<Map.Entry<String, Integer>> found = new ArrayList<>();
    if (node.frequency > 0)
      found.add(Map.entry(prefix, node.frequency)); // the prefix is itself a word
    collect(node.middle, new StringBuilder(prefix), found);
    found.sort(
        Map.Entry.<String, Integer>comparingByValue().reversed()); // stable: ties stay alphabetical
    return found.stream().limit(limit).map(Map.Entry::getKey).toList();
  }

  /** The node holding the last character of the key, or null. */
  private Node find(String key) {
    Node node = root;
    int i = 0;
    while (node != null) {
      char c = key.charAt(i);
      if (c < node.c) node = node.left;
      else if (c > node.c) node = node.right;
      else if (i == key.length() - 1) return node;
      else {
        node = node.middle;
        i++;
      }
    }
    return null;
  }

  /** In-order walk (left, this, middle, right), which visits words in alphabetical order. */
  private void collect(Node node, StringBuilder word, List<Map.Entry<String, Integer>> out) {
    if (node == null) return;
    collect(node.left, word, out);
    word.append(node.c);
    if (node.frequency > 0) out.add(Map.entry(word.toString(), node.frequency));
    collect(node.middle, word, out);
    word.deleteCharAt(word.length() - 1);
    collect(node.right, word, out);
  }
}
