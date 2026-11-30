package ca.gradfinder.service;

import ca.gradfinder.common.Regexes;
import ca.gradfinder.model.ProgramRecord;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Data validation with regular expressions, for user input and for crawled records. */
@Component
public class InputValidatorService {
  private static final Map<String, Pattern> RULES = new LinkedHashMap<>();

  static {
    RULES.put("query", Regexes.VALID_QUERY);
    RULES.put("word", Regexes.VALID_WORD);
    RULES.put("url", Regexes.VALID_URL);
    RULES.put("email", Regexes.VALID_EMAIL);
    RULES.put("phone", Regexes.VALID_PHONE);
    RULES.put("postalCode", Regexes.VALID_POSTAL_CODE);
    RULES.put("date", Regexes.VALID_DATE);
  }

  public Set<String> types() {
    return Collections.unmodifiableSet(RULES.keySet());
  }

  public boolean isValid(String rule, String value) {
    Pattern p = RULES.get(rule);
    if (p == null) throw new IllegalArgumentException("Unknown validation type: " + rule);
    return value != null && value.length() <= 500 && p.matcher(value.strip()).matches();
  }

  /**
   * The data formats the whole value is valid in, for example ["postalCode"] for "T6G 2E1". The
   * general rules "query" and "word" are not formats, so they are left out.
   */
  public List<String> formatsOf(String value) {
    return RULES.keySet().stream()
        .filter(rule -> !rule.equals("query") && !rule.equals("word"))
        .filter(rule -> isValid(rule, value))
        .toList();
  }

  public String require(String rule, String value) {
    if (!isValid(rule, value))
      throw new IllegalArgumentException("Please enter a valid " + rule + ".");
    return value.strip();
  }

  public List<String> problems(ProgramRecord r) {
    List<String> out = new ArrayList<>();
    if (r.university() == null || r.university().isBlank()) out.add("university is missing");
    if (r.title() == null || r.title().isBlank()) out.add("title is missing");
    if (!isValid("url", r.url())) out.add("url is invalid");
    if (r.text().isBlank()) out.add("text is empty");
    String email = r.fields().get("contactEmail");
    if (email != null && !isValid("email", email)) out.add("contactEmail is invalid");
    return out;
  }
}
