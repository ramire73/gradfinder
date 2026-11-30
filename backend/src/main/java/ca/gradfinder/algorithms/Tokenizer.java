package ca.gradfinder.algorithms;

import ca.gradfinder.common.Regexes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

/** Splits text into lower-case words. */
public final class Tokenizer {
  public List<String> words(String text) {
    List<String> out = new ArrayList<>();
    Matcher m = Regexes.WORD.matcher(text.toLowerCase(Locale.ROOT));
    while (m.find()) out.add(m.group());
    return out;
  }
}
