package ca.gradfinder.common;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Every regular expression of the backend, compiled once and named by what it matches. Grouped by
 * the area that uses it; a pattern used by several classes is listed once under "Text".
 */
public final class Regexes {
  private Regexes() {}

  // ---- Text ----------------------------------------------------------------------------------

  /** A run of letters and digits in any language. */
  public static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+");

  /** Any line break: \n, \r\n, \r and the Unicode ones. */
  public static final Pattern LINE_BREAK = Pattern.compile("\\R");

  /** Only \n, for text whose paragraphs are separated by it. */
  public static final Pattern NEWLINE = Pattern.compile("\\n");

  /** Accents and other combining marks, left after Unicode NFD decomposition. */
  public static final Pattern COMBINING_MARK = Pattern.compile("\\p{M}");

  /** Spaces of every kind, including no-break spaces. */
  public static final Pattern SPACES = Pattern.compile("[\\s\\u00A0\\u202F]+");

  /** Text in round brackets, without nested brackets: "(Thesis-based)". */
  public static final Pattern BRACKETED = Pattern.compile("\\([^()]*\\)");

  /** At least two ASCII letters in a row. */
  public static final Pattern LETTERS = Pattern.compile("[A-Za-z]{2,}");

  /** A run of characters other than lower-case ASCII letters and digits. */
  public static final Pattern NOT_LOWER_ALPHANUMERIC = Pattern.compile("[^a-z0-9]+");

  /** A dash at the start or the end. */
  public static final Pattern EDGE_DASH = Pattern.compile("^-|-$");

  /** Every character that is not a digit. */
  public static final Pattern NON_DIGIT = Pattern.compile("\\D");

  /** HTML heading tag names, h1 to h6. */
  public static final Pattern HEADING_TAG = Pattern.compile("h[1-6]");

  /** Characters that make a CSV value need quotes. */
  public static final Pattern CSV_SPECIAL = Pattern.compile("[\",\r\n]");

  /** The ".csv" file extension. */
  public static final Pattern CSV_EXTENSION = Pattern.compile("\\.csv$");

  // ---- Input validation: the whole value must match (InputValidatorService)
  // -------------------------

  public static final Pattern VALID_QUERY =
      Pattern.compile("(?=.*[\\p{L}\\p{N}])[\\p{L}\\p{N} .,'’&()/+@-]{1,100}");
  public static final Pattern VALID_WORD = Pattern.compile("[\\p{L}\\p{N}]{1,40}");
  public static final Pattern VALID_URL =
      Pattern.compile("https?://[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+(:\\d{1,5})?(/[^\\s<>\"]*)?");
  public static final Pattern VALID_EMAIL =
      Pattern.compile(
          "[A-Za-z0-9_%+-]+(\\.[A-Za-z0-9_%+-]+)*@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}");
  public static final Pattern VALID_PHONE =
      Pattern.compile("(\\+?1[ .-]?)?(\\([2-9]\\d{2}\\)|[2-9]\\d{2})[ .-]?[2-9]\\d{2}[ .-]?\\d{4}");
  public static final Pattern VALID_POSTAL_CODE =
      Pattern.compile("(?i)[ABCEGHJ-NPRSTVXY]\\d[ABCEGHJ-NPRSTV-Z][ -]?\\d[ABCEGHJ-NPRSTV-Z]\\d");
  public static final Pattern VALID_DATE =
      Pattern.compile("\\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])");

  // ---- Patterns found inside page text (PatternFinderService)
  // ---------------------------------------

  public static final Pattern EMAIL_IN_TEXT =
      Pattern.compile(
          "\\b[A-Za-z0-9._%+-]{1,64}@[A-Za-z0-9-]{1,63}(?:\\.[A-Za-z0-9-]{1,63})*\\.[A-Za-z]{2,}\\b");
  public static final Pattern PHONE_IN_TEXT =
      Pattern.compile(
          "(?<!\\d)(?:\\+?1[ .-])?(?:\\([2-9]\\d{2}\\) ?|[2-9]\\d{2}[ .-])[2-9]\\d{2}["
              + " .-]\\d{4}(?!\\d)");
  public static final Pattern COURSE_CODE = Pattern.compile("\\b[A-Z]{2,5}(?: [A-Z])? \\d{3}\\b");
  public static final Pattern MONEY_IN_TEXT =
      Pattern.compile("\\$ ?\\d[\\d,]*(?:\\.\\d+)?(?: (?:thousand|million|billion)\\b)?");
  public static final Pattern GPA =
      Pattern.compile("(?i)\\bGPA[^.\\n]{0,40}?\\d\\.\\d{1,2}\\b|\\b\\d\\.\\d{1,2} GPA\\b");
  public static final Pattern DATE_IN_TEXT =
      Pattern.compile(
          "\\b(?:January|February|March|April|May|June|July|August|September|October|November|December)"
              + " \\d{1,2}(?:, \\d{4})?\\b");
  public static final Pattern POSTAL_CODE_IN_TEXT =
      Pattern.compile("\\b[ABCEGHJ-NPRSTVXY]\\d[ABCEGHJ-NPRSTV-Z] ?\\d[ABCEGHJ-NPRSTV-Z]\\d\\b");
  public static final Pattern UNITS = Pattern.compile("\\b\\d+(?:\\.\\d+)? units\\b");

  // ---- Crawler -------------------------------------------------------------------------------

  /** A crawler code such as "ualberta". */
  public static final Pattern CRAWLER_CODE = Pattern.compile("[a-z0-9-]+");

  public static final Pattern TRAILING_SLASHES = Pattern.compile("/+$");

  /** Characters not allowed in saved page file names. */
  public static final Pattern UNSAFE_FILE_NAME_CHAR = Pattern.compile("[^A-Za-z0-9._-]");

  /** A robots.txt comment, from # to the end of the line. */
  public static final Pattern ROBOTS_COMMENT = Pattern.compile("#.*");

  /** The id in a Google Docs link: "/document/d/{id}". */
  public static final Pattern GOOGLE_DOC_ID = Pattern.compile("/document/d/([\\w-]+)");

  // ---- Tuition fees --------------------------------------------------------------------------

  /** A dollar amount; group 1 is the number: "$10,518.72". */
  public static final Pattern FEE_AMOUNT = Pattern.compile("\\$\\s?(\\d[\\d,]*(?:\\.\\d+)?)");

  /** Units of course weight; group 1 is the number: "3 UCW". */
  public static final Pattern UCW_CREDITS =
      Pattern.compile("(\\d+)\\s*-?\\s*UCW", Pattern.CASE_INSENSITIVE);

  /** A year from 2000 to 2099 in a fee page heading; group 1 is the year. */
  public static final Pattern FEE_YEAR = Pattern.compile("\\b(20\\d{2})\\b");

  /** Program pages that state their own tuition. */
  public static final Pattern OWN_TUITION =
      Pattern.compile("(?i)program tuition|non-standard fee|tuition is calculated per course");

  /** A cell of the non-standard fee list that is a unit, not a program name. */
  public static final Pattern FEE_UNIT_CELL = Pattern.compile("(?i)\\bucw\\b|^per\\b|^course$");

  /** The amount at the start of a fee cell, before its unit: "$8,775.12 year". */
  public static final Pattern LEADING_FEE_AMOUNT = Pattern.compile("^.*?\\$\\s?[\\d,.]+");

  /** " - ONLINE" or " - REHAB 535/536/537"; a place such as " – Shenzhen" does not match. */
  public static final Pattern PROGRAM_NAME_SUFFIX =
      Pattern.compile("(?i)\\s[-–—]\\s(?:online|[^-–—]*\\d[^-–—]*)$");

  /** "phd" as a whole word, in lower-case text. */
  public static final Pattern PHD = Pattern.compile("\\bphd\\b");

  // ---- University of Alberta program pages ---------------------------------------------------

  /** Number words, in order, so that the index of a word is its value. */
  public static final List<String> NUMBER_WORDS =
      List.of(
          "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten");

  private static final String N_YEARS =
      "(" + String.join("|", NUMBER_WORDS) + "|\\d+)(?: consecutive)?(?: calendar)? years?";
  private static final String LABELLED_DATE =
      ":\\s*((?:January|February|March|April|May|June|July|August|September|October|November|December)"
          + " \\d{1,2}, \\d{4})";

  public static final Pattern PROGRAM_EMAIL =
      Pattern.compile(
          "Program-specific inquiries(?:(?!General"
              + " inquiries).)*?([A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})",
          Pattern.DOTALL);

  /** Brackets at the end of a title; group 1 is their content. */
  public static final Pattern TRAILING_BRACKETS = Pattern.compile("\\(([^()]+)\\)\\s*$");

  public static final Pattern APPLICATION_FEE =
      Pattern.compile("(?i)application fee[^$:]*:\\s*(\\$[\\d,]+(?:\\.\\d{2})?)");
  public static final Pattern MIN_TIME = Pattern.compile("(?i)minimum of " + N_YEARS);
  public static final Pattern MAX_TIME =
      Pattern.compile("(?i)(?:maximum time to complet.*? is|must not exceed) " + N_YEARS);
  public static final Pattern ADMISSION =
      Pattern.compile("\\b((?:Fall|Winter|Spring|Summer) \\d{4}) Admission\\b");
  public static final Pattern OPENS = Pattern.compile("(?i)applications? opens?" + LABELLED_DATE);
  public static final Pattern CLOSES =
      Pattern.compile("(?i)(?:application deadline|applications? closes?)" + LABELLED_DATE);

  /** Group 1 is the subject: "... specialization in Data Science". */
  public static final Pattern SPECIALIZATION_IN = Pattern.compile("(?i)\\bspecialization in (.+)$");

  /** Group 1 is the subject after "in" (French "en"): "Master of Science in Physics". */
  public static final Pattern SUBJECT_IN = Pattern.compile("^.*? (?:in|en) (.+)$");

  /** The sentence that only says where graduate courses are listed. */
  public static final Pattern COURSE_LIST_NOTE =
      Pattern.compile("(?s)(courses )?graduate courses[^.]* can be found.*");

  public static final Pattern COURSEWORK = Pattern.compile("\\b(coursework|courses?)\\b");
  public static final Pattern CAPSTONE = Pattern.compile("\\b(capstone|capping)\\b");

  // ---- Normalizers of the dataset ------------------------------------------------------------

  private static final String MONTH =
      "(?<month>(?i:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?"
          + "|sept?(?:ember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?))\\.?";
  private static final String DAY = "(?<day>\\d{1,2})(?:st|nd|rd|th)?";

  /** "2-Nov-26", "15 August 2026"; groups day, month and year. */
  public static final Pattern DAY_MONTH_YEAR =
      Pattern.compile("\\b" + DAY + "[- ]" + MONTH + "[-, ]+(?<year>\\d{4}|\\d{2})\\b");

  /** "August 15, 2026"; groups day, month and year. */
  public static final Pattern MONTH_DAY_YEAR =
      Pattern.compile("\\b" + MONTH + " " + DAY + ",? (?<year>\\d{4})\\b");

  public static final Pattern ISO_DATE_IN_TEXT = Pattern.compile("\\b\\d{4}-\\d{2}-\\d{2}\\b");

  /** A whole number, with or without thousands commas. */
  public static final Pattern WHOLE_NUMBER = Pattern.compile("\\d{1,3}(,\\d{3})*|\\d+");

  public static final Pattern FOUR_DIGIT_YEAR = Pattern.compile("\\d{4}");

  /** An academic year: "2025-26", "2025/2026". */
  public static final Pattern ACADEMIC_YEAR =
      Pattern.compile("\\d{4} ?[-/\\u2013] ?(\\d{2}|\\d{4})");

  public static final Pattern FACULTY_KIND =
      Pattern.compile(
          "(?iU)\\b(faculty|faculté|school|college|campus|institute|department|division|centre|center)\\b");

  /** "Fall 2027"; group 1 is the term, group 2 the year. */
  public static final Pattern TERM_YEAR =
      Pattern.compile("(?i)(fall|autumn|winter|spring|summer) (\\d{4})");

  /** "Sep-27"; group 1 is the month, group 2 the year. */
  public static final Pattern MONTH_YEAR =
      Pattern.compile("(?i)(sep(?:t(?:ember)?)?|jan(?:uary)?|may)[- ](\\d{4}|\\d{2})");

  /** Separator of a list: ";" or ",". */
  public static final Pattern LIST_SEPARATOR = Pattern.compile(" ?[;,] ?");

  public static final Pattern SEMICOLON_SEPARATOR = Pattern.compile(" ?; ?");

  /** An amount without a currency sign: "7,600.00". */
  public static final Pattern PLAIN_AMOUNT = Pattern.compile("\\d[\\d,]*(?:\\.\\d{1,2})?");

  /** A dollar amount that is not "$5 million"; group 1 is the number. */
  public static final Pattern DOLLAR_AMOUNT =
      Pattern.compile("\\$ ?((?>\\d[\\d,]*(?:\\.\\d+)?))(?! ?(?:thousand|million|billion|k\\b))");

  public static final Pattern FOREIGN_CURRENCY =
      Pattern.compile("(?i)US\\$|\\bUSD\\b|€|\\bEUR\\b|£");
  public static final Pattern CANADIAN_CURRENCY = Pattern.compile("(?i)\\b(CAD|CA)\\b");

  public static final Pattern PERCENT = Pattern.compile("\\d{1,3}(\\.\\d+)? ?%");
  public static final Pattern PERCENT_SIGN = Pattern.compile("[ %]");

  /** "2 years (thesis-based)"; group 1 is the number, group 2 the label. */
  public static final Pattern YEARS_WITH_LABEL =
      Pattern.compile("(\\d+(?:\\.\\d+)?)(?: years?)?( \\([^()]+\\))?");

  /** Doctoral degrees, in lower-case text. */
  public static final Pattern DOCTORAL = Pattern.compile("\\b(doctor|doctorate|phd)\\b");

  /** Master's degrees, in lower-case text. */
  public static final Pattern MASTERS = Pattern.compile("\\bmasters?\\b");

  /** "Master of Science", "Doctor of Philosophy"...: the type of degree, not its subject. */
  public static final Pattern DEGREE_NAME =
      Pattern.compile(
          "(?i)\\b(master|doctor|bachelor)('?s)? of (applied"
              + " science|science|arts|philosophy|engineering)\\b");
}
