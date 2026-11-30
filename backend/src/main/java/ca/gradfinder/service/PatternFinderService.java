package ca.gradfinder.service;

import ca.gradfinder.common.Regexes;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Finds patterns inside page text with regular expressions. */
@Component
public class PatternFinderService {
  private static final Map<String, Pattern> PATTERNS = new LinkedHashMap<>();

  static {
    PATTERNS.put("email", Regexes.EMAIL_IN_TEXT);
    PATTERNS.put("phone", Regexes.PHONE_IN_TEXT);
    PATTERNS.put("courseCode", Regexes.COURSE_CODE);
    PATTERNS.put("money", Regexes.MONEY_IN_TEXT);
    PATTERNS.put("gpa", Regexes.GPA);
    PATTERNS.put("date", Regexes.DATE_IN_TEXT);
    PATTERNS.put("postalCode", Regexes.POSTAL_CODE_IN_TEXT);
    PATTERNS.put("units", Regexes.UNITS);
  }

  public Set<String> types() {
    return Collections.unmodifiableSet(PATTERNS.keySet());
  }

  public Map<String, Integer> find(String type, String text) {
    Pattern p = PATTERNS.get(type);
    if (p == null) throw new IllegalArgumentException("Unknown pattern type: " + type);
    Map<String, Integer> out = new TreeMap<>();
    Matcher m = p.matcher(text);
    while (m.find()) out.merge(m.group().strip(), 1, Integer::sum);
    return out;
  }
}
