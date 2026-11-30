package ca.gradfinder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.gradfinder.algorithms.Stemmer;
import ca.gradfinder.algorithms.TermVector;
import ca.gradfinder.algorithms.TfIdfModel;
import ca.gradfinder.model.ProgramRecord;
import ca.gradfinder.processing.ProgramDataset;
import ca.gradfinder.processing.ProgramProcessor;
import ca.gradfinder.service.ProgramComparerService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;

class ProgramComparerServiceTests {
  private static ProgramRecord program(
      String university, String title, String url, String level, String unit) {
    Map<String, String> fields = new HashMap<>();
    if (level != null) fields.put("degreeLevel", level);
    if (unit != null) fields.put("academicUnit", unit);
    return new ProgramRecord(university, title, url, "now", fields, "");
  }

  private static final List<ProgramRecord> PROGRAMS =
      List.of(
          program(
              "UBC",
              "Master of Science in Computer Science (MSc)",
              "https://ubc.ca/cs-msc",
              "Master's",
              "Computer Science"),
          program(
              "UBC",
              "Doctor of Philosophy in Computer Science (PhD)",
              "https://ubc.ca/cs-phd",
              "Doctoral",
              "Computer Science"),
          program(
              "UBC",
              "Master of Science in Botany (MSc)",
              "https://ubc.ca/botany",
              "Master's",
              "Botany"),
          program(
              "Alberta",
              "Master of Science (Computing Science)",
              "https://ua.ca/cs-msc",
              "Master's",
              "Computing Science"),
          program(
              "Alberta",
              "Doctor of Philosophy (Computing Science)",
              "https://ua.ca/cs-phd",
              "Doctoral",
              "Computing Science"),
          program(
              "Alberta",
              "Master of Science (Plant Biology)",
              "https://ua.ca/plants",
              "Master's",
              "Biological Sciences"),
          program(
              "Alberta",
              "Master of Arts (History)",
              "https://ua.ca/history",
              "Master's",
              "History"),
          program(
              "Alberta",
              "Master of Science (Computer Engineering)",
              "https://ua.ca/ece",
              null,
              "Electrical and Computer Engineering"));

  private static ProgramComparerService comparer(List<ProgramRecord> programs) {
    var dataset = new ProgramDataset(List.of(() -> programs), new ProgramProcessor());
    dataset.reload();
    return new ProgramComparerService(dataset);
  }

  private static List<String> urls(ProgramComparerService.Comparison c) {
    return c.matches().stream().map(m -> m.program().get("URL")).toList();
  }

  @Test
  void searchFiltersTheProgramList() {
    var c = comparer(PROGRAMS);
    java.util.function.Function<String, List<String>> find =
        q -> c.options(q).stream().map(ProgramComparerService.ProgramOption::url).toList();
    assertEquals(PROGRAMS.size(), find.apply("").size());
    assertEquals(
        List.of("https://ua.ca/cs-phd", "https://ua.ca/ece", "https://ua.ca/cs-msc"),
        find.apply("comp sci alberta"));
    assertEquals(
        List.of("https://ua.ca/cs-phd"), find.apply("comp alberta doctoral")); // degree level
    assertEquals(List.of("https://ua.ca/plants"), find.apply("biological")); // academic unit
    assertTrue(find.apply("computers").contains("https://ubc.ca/cs-msc")); // by stem
    assertEquals(List.of("https://ua.ca/history"), find.apply("HISTÓRY"));
    assertTrue(find.apply("chemistry").isEmpty());
  }

  @Test
  void bestMatchIsTheSameSubjectAtAnotherUniversity() {
    var c = comparer(PROGRAMS).compare("https://ubc.ca/cs-msc", 5);
    assertEquals("https://ubc.ca/cs-msc", c.program().get("URL"));
    assertEquals("https://ua.ca/cs-msc", urls(c).getFirst());
    assertEquals(
        List.of("computer"),
        c.matches().getFirst().sharedWords()); // "science" is too general to count
  }

  @Test
  void onlyOtherUniversitiesAndTheSameDegreeLevel() {
    var found = urls(comparer(PROGRAMS).compare("https://ubc.ca/cs-msc", 20));
    assertTrue(found.stream().noneMatch(u -> u.startsWith("https://ubc.ca")));
    assertFalse(found.contains("https://ua.ca/cs-phd")); // doctoral
    assertTrue(found.contains("https://ua.ca/ece")); // unknown level is still compared
    assertEquals(
        List.of("https://ua.ca/cs-phd"),
        urls(comparer(PROGRAMS).compare("https://ubc.ca/cs-phd", 5)));
  }

  @Test
  void unrelatedProgramsAreLeftOut() {
    var found = urls(comparer(PROGRAMS).compare("https://ubc.ca/cs-msc", 20));
    assertFalse(found.contains("https://ua.ca/history"));
    assertFalse(found.contains("https://ua.ca/plants"));
    assertTrue(comparer(PROGRAMS).compare("https://ua.ca/history", 5).matches().isEmpty());
  }

  @Test
  void scoresAreSortedAndBetweenZeroAndOne() {
    var scores =
        comparer(PROGRAMS).compare("https://ubc.ca/cs-msc", 20).matches().stream()
            .mapToDouble(ProgramComparerService.Match::score)
            .toArray();
    for (int i = 0; i < scores.length; i++) {
      assertTrue(
          scores[i] >= ProgramComparerService.MIN_SCORE && scores[i] <= 1, "score " + scores[i]);
      if (i > 0) assertTrue(scores[i - 1] >= scores[i]);
    }
  }

  @Test
  void limitIsApplied() {
    assertEquals(1, comparer(PROGRAMS).compare("https://ubc.ca/cs-msc", 1).matches().size());
    assertThrows(
        IllegalArgumentException.class,
        () -> comparer(PROGRAMS).compare("https://ubc.ca/cs-msc", 0));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            comparer(PROGRAMS)
                .compare("https://ubc.ca/cs-msc", ProgramComparerService.MAX_MATCHES + 1));
  }

  @Test
  void unknownProgramIsReported() {
    assertThrows(
        NoSuchElementException.class, () -> comparer(PROGRAMS).compare("https://nowhere.ca/x", 5));
  }

  @Test
  void optionsListEveryProgram() {
    var options = comparer(PROGRAMS).options();
    assertEquals(PROGRAMS.size(), options.size());
    assertEquals("Alberta", options.getFirst().university()); // sorted by university
  }

  @Test
  void followsTheDatasetAfterAReload() {
    List<ProgramRecord> current = new ArrayList<>(PROGRAMS.subList(0, 1));
    var dataset = new ProgramDataset(List.of(() -> List.copyOf(current)), new ProgramProcessor());
    dataset.reload();
    var comparer = new ProgramComparerService(dataset);
    assertTrue(comparer.compare("https://ubc.ca/cs-msc", 5).matches().isEmpty());
    current.add(PROGRAMS.get(3));
    dataset.reload();
    assertEquals(
        List.of("https://ua.ca/cs-msc"), urls(comparer.compare("https://ubc.ca/cs-msc", 5)));
  }

  @Test
  void degreeNamesAloneMatchNothing() {
    // "Master of Science" is the type of degree, so these programs have no subject words to
    // compare.
    var degreeOnly =
        List.of(
            program("A", "Master of Science", "https://a.ca/x", "Master's", null),
            program("B", "Master of Science (MSc)", "https://b.ca/x", "Master's", null));
    assertTrue(comparer(degreeOnly).compare("https://a.ca/x", 5).matches().isEmpty());
    // ...but the subject still counts.
    var subject =
        List.of(
            program("A", "Master of Science in Data Science", "https://a.ca/y", "Master's", null),
            program("B", "Master of Data Science (MDS)", "https://b.ca/y", "Master's", null));
    assertEquals(1, comparer(subject).compare("https://a.ca/y", 5).matches().size());
  }

  // Stemming, TF-IDF and cosine similarity

  @Test
  void relatedFormsShareAStem() {
    var s = new Stemmer();
    for (var group :
        List.of(
            List.of("computer", "computing", "computational", "computers"),
            List.of("biology", "biological"),
            List.of("engineer", "engineering", "engineers"),
            List.of("history", "historical"),
            List.of("economics", "economic")))
      for (String w : group) assertEquals(s.stem(group.getFirst()), s.stem(w), w);
    assertEquals("business", s.stem("business")); // not "busines"
    assertEquals("analysis", s.stem("analysis"));
    assertEquals("data", s.stem("data")); // too short to strip
    assertEquals(s.stem("art"), s.stem("arts"));
    assertEquals(s.stem("Computing"), s.stem("computing"));
    assertNotEquals(s.stem("physics"), s.stem("physical")); // Physics is not Physical Therapy
  }

  @Test
  void sharedWordsAreRealWordsNotStems() {
    var words =
        comparer(PROGRAMS).compare("https://ubc.ca/cs-msc", 5).matches().getFirst().sharedWords();
    assertTrue(words.contains("computer"), words.toString());
    assertTrue(words.stream().noneMatch(w -> w.equals("comput")));
  }

  @Test
  void cosineOfSameAndDisjointVectors() {
    var tfIdf = new TfIdfModel(List.of(List.of("data", "science"), List.of("history")));
    var a = tfIdf.vector(List.of("data", "science"));
    assertEquals(1.0, a.cosine(tfIdf.vector(List.of("science", "data"))), 1e-9);
    assertEquals(0.0, a.cosine(tfIdf.vector(List.of("history"))), 1e-9);
    assertEquals(0.0, a.cosine(TermVector.EMPTY), 1e-9);
    assertEquals(
        a.cosine(tfIdf.vector(List.of("data"))),
        tfIdf.vector(List.of("data")).cosine(a),
        1e-12); // symmetric
  }

  @Test
  void rareWordsWeighMore() {
    var corpus =
        List.of(
            List.of("science", "computer"),
            List.of("science", "botany"),
            List.of("science", "physics"));
    var tfIdf = new TfIdfModel(corpus);
    assertTrue(tfIdf.idf("botany") > tfIdf.idf("science"));
    var query = tfIdf.vector(List.of("science", "botany"));
    assertTrue(
        query.cosine(tfIdf.vector(List.of("botany")))
            > query.cosine(tfIdf.vector(List.of("science"))));
    assertEquals(
        List.of("botany", "science"),
        query.sharedWords(tfIdf.vector(List.of("science", "botany")), 5));
  }

  @Test
  void unknownWordsAndEmptyInput() {
    var tfIdf = new TfIdfModel(List.of(List.of("a")));
    assertTrue(tfIdf.idf("never-seen") > tfIdf.idf("a"));
    assertTrue(tfIdf.vector(List.of()).isEmpty());
    assertThrows(NullPointerException.class, () -> new TfIdfModel(null));
  }
}
