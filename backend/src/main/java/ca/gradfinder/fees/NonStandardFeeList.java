package ca.gradfinder.fees;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the plain-text export of the University of Alberta "Programs with Non-standard Fees"
 * document. Each table cell is on its own line starting with a tab; a line without a tab continues
 * the cell above. A program is a name cell followed by rows of: fee index ("Flat Fee"), residency,
 * amount, unit.
 */
public final class NonStandardFeeList {
  /** One listed program. The stream is null when the entry applies to the whole program. */
  public record Entry(String name, Stream stream, Map<Residency, Fee> fees) {}

  private static final Pattern BRACKETS = Pattern.compile("\\([^()]*\\)");
  private static final Pattern UNIT_CELL = Pattern.compile("(?i)\\bucw\\b|^per\\b|^course$");
  private static final Pattern LETTERS = Pattern.compile("[A-Za-z]{2,}");

  private NonStandardFeeList() {}

  public static List<Entry> parse(String text) {
    List<String> cells = cells(text);
    Map<String, Entry> entries = new LinkedHashMap<>();
    Set<Integer> used = new HashSet<>();
    String name = null;
    for (int i = 0; i < cells.size(); i++) {
      List<Residency> who = residency(cells.get(i));
      if (who.isEmpty() || i + 1 >= cells.size()) continue;
      if (i >= 2 && !used.contains(i - 2) && isName(cells.get(i - 2))) name = cells.get(i - 2);
      String amountCell = cells.get(i + 1);
      Optional<BigDecimal> amount = Fee.amountIn(amountCell);
      used.add(i);
      used.add(i + 1);
      if (name == null || amount.isEmpty()) continue;
      String unit = amountCell.replaceFirst("^.*?\\$\\s?[\\d,.]+", "").strip(); // "$8,775.12 year"
      if (!LETTERS.matcher(unit).find() && i + 2 < cells.size()) {
        unit = cells.get(i + 2);
        used.add(i + 2);
      }
      // An unknown unit is kept as a program total: the residency is still listed, so standard
      // rates are not used.
      Fee fee = Fee.of(amount.get(), unit).orElse(new Fee(amount.get(), Fee.Per.PROGRAM));
      Entry entry =
          entries.computeIfAbsent(
              name, n -> new Entry(n, stream(n), new EnumMap<>(Residency.class)));
      for (Residency r : who) entry.fees().putIfAbsent(r, fee);
    }
    return List.copyOf(entries.values());
  }

  /** Cell texts, with wrapped lines joined back. */
  private static List<String> cells(String text) {
    List<String> out = new ArrayList<>();
    for (String line : text.replace("﻿", "").split("\\R")) {
      boolean continues = !line.startsWith("\t") && !out.isEmpty() && !line.isBlank();
      if (continues) out.set(out.size() - 1, out.getLast() + " " + line.strip());
      else if (!line.isBlank()) out.add(line.strip());
    }
    return out;
  }

  private static List<Residency> residency(String cell) {
    return switch (cell.strip().toLowerCase(Locale.ROOT)) {
      case "domestic" -> List.of(Residency.DOMESTIC);
      case "international" -> List.of(Residency.INTERNATIONAL);
      case "both" -> List.of(Residency.DOMESTIC, Residency.INTERNATIONAL);
      default -> List.of();
    };
  }

  private static boolean isName(String cell) {
    return !cell.contains("$") && !UNIT_CELL.matcher(cell).find() && LETTERS.matcher(cell).find();
  }

  /** "Master of Nursing (Thesis-based)" -> THESIS */
  private static Stream stream(String name) {
    Matcher m = BRACKETS.matcher(name);
    while (m.find()) {
      Set<Stream> s = Stream.in(m.group());
      if (s.size() == 1) return s.iterator().next();
    }
    return null;
  }
}
