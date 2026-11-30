package ca.gradfinder.processing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Maps different wordings to fixed choices. Several choices are written in a fixed order, separated
 * by "; ".
 */
public final class ChoiceNormalizer extends TextNormalizer {
  private final Map<String, String> wordings = new HashMap<>();
  private final List<String> order;
  private final String separators;

  /**
   * @param choices standard name -> other wordings
   */
  public ChoiceNormalizer(String separators, LinkedHashMap<String, List<String>> choices) {
    this.separators = separators;
    this.order = List.copyOf(choices.keySet());
    choices.forEach((name, others) -> {
      wordings.put(name.toLowerCase(Locale.ROOT), name);
      others.forEach(o -> wordings.put(o.toLowerCase(Locale.ROOT), name));
    });
  }

  @Override
  public NormalizedValue normalize(String raw) {
    String text = clean(raw);
    Set<String> found = new TreeSet<>(Comparator.comparingInt(order::indexOf));
    List<String> notes = new ArrayList<>();
    for (String part : text.split(separators)) {
      int at = part.indexOf(" at "); // "In person at UBC Vancouver"
      if (at > 0) {
        notes.add(part.substring(at + 1).strip());
        part = part.substring(0, at);
      }
      String name = wordings.get(part.strip().toLowerCase(Locale.ROOT));
      if (name == null) return NormalizedValue.unclear(text, "unknown choice: " + part.strip());
      found.add(name);
    }
    return new NormalizedValue(String.join("; ", found), String.join("; ", notes), "");
  }
}
