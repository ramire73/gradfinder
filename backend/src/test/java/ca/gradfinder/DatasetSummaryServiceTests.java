package ca.gradfinder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.gradfinder.model.ProgramRecord;
import ca.gradfinder.processing.FacultyNormalizer;
import ca.gradfinder.processing.ProgramDataset;
import ca.gradfinder.processing.ProgramProcessor;
import ca.gradfinder.service.DatasetSummaryService;
import ca.gradfinder.service.DatasetSummaryService.Count;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DatasetSummaryServiceTests {
  private static ProgramRecord program(String university, String title, String... fields) {
    Map<String, String> f = new HashMap<>();
    for (int i = 0; i < fields.length; i += 2) f.put(fields[i], fields[i + 1]);
    return new ProgramRecord(
        university, title, "https://" + university + ".ca/" + title.hashCode(), "now", f, "");
  }

  private static final List<ProgramRecord> PROGRAMS =
      List.of(
          program(
              "UBC",
              "Master of Science in Computer Science",
              "degreeLevel",
              "Master's",
              "faculty",
              "Faculty of Science",
              "deliveryMode",
              "In person"),
          program(
              "UBC",
              "Doctor of Philosophy in Computer Science",
              "degreeLevel",
              "Doctoral",
              "faculty",
              "Science"),
          program(
              "UBC",
              "Master of Arts in History",
              "degreeLevel",
              "Master's",
              "faculty",
              "Arts",
              "deliveryMode",
              "In person; Online"),
          program(
              "Alberta",
              "Master of Science (Computing Science)",
              "degreeLevel",
              "Master's",
              "faculty",
              "Science"),
          program(
              "Alberta",
              "Master of Science (Computer Engineering)",
              "degreeLevel",
              "Master's, Doctoral",
              "faculty",
              "Engineering"),
          program("Alberta", "Certificate in History", "faculty", "Arts"));

  private static DatasetSummaryService summary() {
    var dataset = new ProgramDataset(List.of(() -> PROGRAMS), new ProgramProcessor());
    dataset.reload();
    return new DatasetSummaryService(dataset);
  }

  private static List<Count> breakdown(DatasetSummaryService.Summary s, String key) {
    return s.breakdowns().stream()
        .filter(b -> b.key().equals(key))
        .findFirst()
        .orElseThrow()
        .counts();
  }

  @Test
  void countsDegreeLevelsMostCommonFirst() {
    var s = summary().summarize("", 10);
    assertEquals(6, s.programs());
    assertEquals(2, s.universities());
    assertEquals("", s.university());
    // "Master's, Doctoral" counts for both; "Certificate in History" gets its level from the title
    assertEquals(
        List.of(new Count("Master's", 4), new Count("Doctoral", 2), new Count("Certificate", 1)),
        breakdown(s, "degreeLevel"));
  }

  @Test
  void missingValuesAreCountedLast() {
    var delivery = breakdown(summary().summarize("", 10), "deliveryMode");
    assertEquals(
        List.of(new Count("In person", 2), new Count("Online", 1), new Count("Not given", 4)),
        delivery);
  }

  @Test
  void singleValuedFieldsAreNotSplit() {
    var faculty = breakdown(summary().summarize("", 10), "faculty");
    assertEquals(
        List.of(
            new Count("Faculty of Science", 3),
            new Count("Faculty of Arts", 2),
            new Count("Faculty of Engineering", 1)),
        faculty);
  }

  @Test
  void tailIsFoldedIntoOther() {
    var faculty = breakdown(summary().summarize("", 1), "faculty");
    assertEquals(List.of(new Count("Faculty of Science", 3), new Count("Other (2)", 3)), faculty);
  }

  @Test
  void oneUniversity() {
    var s = summary().summarize("Alberta", 10);
    assertEquals(3, s.programs());
    assertEquals(1, s.universities());
    assertEquals("Alberta", s.university());
    assertEquals(
        List.of(
                new Count("Faculty of Science", 1),
                new Count("Faculty of Engineering", 1),
                new Count("Faculty of Arts", 1))
            .stream()
            .sorted(Comparator.comparing(Count::value))
            .toList(),
        breakdown(s, "faculty")); // ties are alphabetical
  }

  @Test
  void commonFieldsJoinRelatedWordsAndSkipDegreeWords() {
    var fields = summary().summarize("", 10).fields();
    // computer + computing are one field; "science", "master", "doctor" are not fields
    assertEquals(new Count("computer", 4), fields.getFirst());
    assertTrue(fields.contains(new Count("history", 2)));
    assertTrue(
        fields.stream()
            .noneMatch(
                c -> Set.of("science", "master", "doctor", "philosophy").contains(c.value())));
    assertTrue(
        fields.stream().allMatch(c -> c.programs() > 1)); // "engineering" is in only one program
  }

  @Test
  void facultiesUseTheBaseWording() {
    var f = new FacultyNormalizer();
    assertEquals("Faculty of Science", f.normalize("Science").value());
    assertEquals("Faculty of Science", f.normalize(" Faculty of  Science ").value());
    assertEquals("Alberta School of Business", f.normalize("Alberta School of Business").value());
    assertEquals("Faculté Saint-Jean", f.normalize("Faculté Saint-Jean").value());
    assertEquals("Campus Saint-Jean", f.normalize("Campus Saint-Jean").value());
  }

  @Test
  void badInput() {
    assertThrows(NoSuchElementException.class, () -> summary().summarize("Nowhere", 10));
    assertThrows(IllegalArgumentException.class, () -> summary().summarize("", 0));
    assertThrows(
        IllegalArgumentException.class,
        () -> summary().summarize("", DatasetSummaryService.MAX_LIMIT + 1));
    assertEquals(3, summary().summarize("  Alberta ", 10).programs());
  }

  @Test
  void emptyDataset() {
    var dataset = new ProgramDataset(List.of(List::of), new ProgramProcessor());
    dataset.reload();
    var s = new DatasetSummaryService(dataset).summarize("", 5);
    assertEquals(0, s.programs());
    assertTrue(s.fields().isEmpty());
    assertTrue(s.breakdowns().stream().allMatch(b -> b.counts().isEmpty()));
  }
}
