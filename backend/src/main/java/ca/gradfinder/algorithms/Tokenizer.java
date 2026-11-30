package ca.gradfinder.algorithms;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Splits text into lower-case words. */
public final class Tokenizer {
  private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+");

  public List<String> words(String text) {
    List<String> out = new ArrayList<>();
    Matcher m = WORD.matcher(text.toLowerCase(Locale.ROOT));
    while (m.find()) out.add(m.group());
    return out;
  }
}
