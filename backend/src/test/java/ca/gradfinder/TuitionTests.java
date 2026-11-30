package ca.gradfinder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.gradfinder.algorithms.EditDistance;
import ca.gradfinder.fees.AlbertaTuition;
import ca.gradfinder.fees.Fee;
import ca.gradfinder.fees.NonStandardFeeList;
import ca.gradfinder.fees.ProgramNameMatcher;
import ca.gradfinder.fees.Residency;
import ca.gradfinder.fees.StandardFeePage;
import ca.gradfinder.fees.Stream;
import ca.gradfinder.parser.AlbertaParser;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TuitionTests {
  /** Same layout as the University of Alberta fee pages. */
  private static String feePage(
      String oldYear, String oldCredit, String newYear, String newCredit) {
    return """
    <main><h2>2026-27 Instructional Fees</h2>
    <h3>For students admitted prior to Fall 2020 into:</h3>
    <h2>(1) Thesis-Based Programs with Standard Fees</h2>
    <table><tr><td>Full-Time Yearly Program Fee (*9 per term)</td><td>%s</td></tr><tr><td>• Fall Term</td><td>$1.00</td></tr></table>
    <h2>(2) Course-Based Programs with Standard Fees</h2>
    <table><tr><td>Cost Per Credit</td><td>%s</td></tr></table>
    <h3>For students admitted in Fall 2020 and beyond into:</h3>
    <h2>(1) Thesis-Based Programs with Standard Fees</h2>
    <table><tr><td>Part-Time Yearly Program Fee</td><td>$2.00</td></tr><tr><td>Full-Time Yearly Program Fee</td><td>%s</td></tr></table>
    <h2>(2) Course-Based Programs with Standard Fees</h2>
    <table><tr><td>Cost Per Credit</td><td>%s</td></tr><tr><td>• Each standard *3 course will cost:</td><td>$3.00</td></tr></table>
    <h3>For students admitted into:</h3><h2>Research 900</h2><table><tr><td>Fee</td><td>$9.00</td></tr></table></main>
    """
        .formatted(oldYear, oldCredit, newYear, newCredit);
  }

  private static final String DOMESTIC = feePage("$4317.48", "$200.00", "$5022.12", "$285.20");
  private static final String INTERNATIONAL =
      feePage("$9,000.00", "$700.00", "$10,518.72", "$826.36");

  /** Same layout as the plain-text export of the non-standard fee list. */
  private static final String NON_STANDARD =
      String.join(
          "\n",
          "﻿2026-27 Graduate Programs and Courses with Non-standard Fees",
          "\tProgram Name",
          "\tFee Index ",
          "\t",
          "",
          "\t2026-27",
          "\tUnit Course Weight (UCW)",
          "\tCertificat d'etudes superieures en",
          "administration et leadeurship scolaire",
          "\tFlat Fee ",
          "\tDomestic ",
          "\t$1,794.36",
          "\t3-UCW",
          "\tFlat Fee ",
          "\tInternational ",
          "\t$2,479.08",
          "\t3-UCW",
          "\tMaster of Arts in Communications Technology",
          "\t36 fi (grad non- adjusted) ",
          "\tDomestic ",
          "\t$8,775.12 year",
          "\t$975 per course",
          "\t3-UCW course",
          "\tFlat Fee ",
          "\tInternational ",
          "\t$2,479.08 ",
          "\t3-UCW",
          "\tMaster of Engineering (MENG)",
          "\tFlat Fee ",
          "\tDomestic ",
          "\t$1,004.04",
          "\t3-UCW",
          "\tFlat Fee ",
          "\tInternational ",
          "\t$52,533.36",
          "\tPer program",
          "\tMaster of Nursing (Thesis-based)",
          "\tFlat Fee ",
          "\tDomestic ",
          "\t$5,908.56",
          "\tPer year",
          "\tFlat Fee ",
          "\tInternational ",
          "\t$10,518.72",
          "\tPer year",
          "\tMaster of Nursing (Course-based)",
          "\tFlat Fee ",
          "\tDomestic ",
          "\t$1,006.68",
          "\t3-UCW",
          "\tFlat Fee ",
          "\tInternational ",
          "\t$17,353.56",
          "\tPer year",
          "\tPost-Baccalaureate Certificate in Bridging to Canadian Physical Therapy",
          "\tFlat Fee ",
          "\tBoth",
          "\t$14,099.4",
          "\tPer program");

  private static AlbertaTuition tuition() throws Exception {
    AlbertaTuition t = new AlbertaTuition();
    t.update(DOMESTIC, INTERNATIONAL, NON_STANDARD);
    return t;
  }

  @Test
  void feePageUsesNewestAdmissionGroup() {
    var rates = StandardFeePage.parse(INTERNATIONAL);
    assertEquals(new BigDecimal("10518.72"), rates.perYear().amount());
    assertEquals(new BigDecimal("826.36"), rates.perCredit().amount());
    assertEquals(StandardFeePage.Rates.NONE, StandardFeePage.parse("<main><p>Moved</p></main>"));
  }

  @Test
  void readsNonStandardList() {
    var entries = NonStandardFeeList.parse(NON_STANDARD);
    assertEquals(
        List.of(
            "Certificat d'etudes superieures en administration et leadeurship scolaire",
            "Master of Arts in Communications Technology",
            "Master of Engineering (MENG)",
            "Master of Nursing (Thesis-based)",
            "Master of Nursing (Course-based)",
            "Post-Baccalaureate Certificate in Bridging to Canadian Physical Therapy"),
        entries.stream().map(NonStandardFeeList.Entry::name).toList());
    var comms = entries.get(1).fees();
    assertEquals(new Fee(new BigDecimal("8775.12"), Fee.Per.YEAR), comms.get(Residency.DOMESTIC));
    assertEquals(
        new Fee(new BigDecimal("826.36"), Fee.Per.CREDIT), comms.get(Residency.INTERNATIONAL));
    assertEquals(Stream.COURSE, entries.get(4).stream());
    assertEquals(
        Set.of(Residency.DOMESTIC, Residency.INTERNATIONAL), entries.get(5).fees().keySet());
  }

  @Test
  void namesMatchFromTheStart() {
    var m = new ProgramNameMatcher(new EditDistance());
    assertTrue(
        m.score("Master of Engineering (MENG)", "Master of Engineering (Civil Engineering)") > 0);
    assertEquals(
        0,
        m.score(
            "Master of Engineering (MENG)",
            "Master of Business Administration Master of Engineering Combined Degrees Program"
                + " (Civil Engineering)"));
    assertTrue(
        m.score("Certificate in AI and Health", "Online Graduate Certificate in AI and Health")
            > 0);
    assertTrue(
        m.score(
                "Certificat d'etudes superieures en administration et leadeurship scolaire",
                "Certificat d’études supérieures en administration et leadership scolaire (Faculté"
                    + " Saint-Jean)")
            > 0);
    assertTrue(m.score("PhD in Nursing (Thesis-based)", "Doctor of Philosophy (Nursing)") > 0);
    assertEquals(
        0,
        m.score(
            "Master of Business Administration – Shenzhen", "Master of Business Administration"));
    assertTrue(
        m.score("Master of Education - ONLINE", "Master of Education (Secondary Education)") > 0);
  }

  @Test
  void standardRatesFollowProgramType() throws Exception {
    var t = tuition();
    assertEquals(
        Map.of(
            "tuitionPerYearDomestic",
            "$5022.12",
            "tuitionDomesticFirstYear",
            "$5022.12",
            "tuitionPerYearInternational",
            "$10518.72",
            "tuitionInternationalFirstYear",
            "$10518.72"),
        t.fieldsFor(
            "Doctor of Philosophy (Chemistry)", "Thesis Based", "Assistantships are available."));
    assertEquals(
        Map.of("tuitionPerCreditDomestic", "$285.20", "tuitionPerCreditInternational", "$826.36"),
        t.fieldsFor("Master of Accounting Science (Business)", "Course Based", null));
    var both = t.fieldsFor("Master of Arts (History)", "Course Based, Thesis Based", null);
    assertEquals("$5022.12 (thesis-based)", both.get("tuitionPerYearDomestic"));
    assertEquals("$826.36 (course-based)", both.get("tuitionPerCreditInternational"));
    assertFalse(both.containsKey("tuitionDomesticFirstYear")); // depends on the stream
    assertTrue(t.fieldsFor("Master of Arts (History)", null, null).isEmpty());
  }

  @Test
  void nonStandardProgramsNeverGetStandardRates() throws Exception {
    var t = tuition();
    // Per program: no column, and the standard rate would be wrong
    assertEquals(
        Map.of("tuitionPerCreditDomestic", "$334.68"),
        t.fieldsFor("Master of Engineering (Civil Engineering)", "Course Based", null));
    var nursing = t.fieldsFor("Master of Nursing (Nursing)", "Course Based, Thesis Based", null);
    assertEquals("$5908.56 (thesis-based)", nursing.get("tuitionPerYearDomestic"));
    assertEquals(
        "$10518.72 (thesis-based); $17353.56 (course-based)",
        nursing.get("tuitionPerYearInternational"));
    assertEquals("$335.56 (course-based)", nursing.get("tuitionPerCreditDomestic"));
    assertTrue(
        t.fieldsFor(
                "Online Graduate Certificate in X",
                "Course Based",
                "Estimated Total Program Tuition (2026-27): $9,916.32")
            .isEmpty());
  }

  @Test
  void savesAndReloadsFees(@TempDir Path dir) throws Exception {
    new AlbertaTuition(dir.toString()).update(DOMESTIC, INTERNATIONAL, NON_STANDARD);
    assertTrue(Files.exists(dir.resolve("html/ualberta/fees/non-standard.txt")));
    var reloaded = new AlbertaTuition(dir.toString());
    assertEquals(
        "$285.20",
        reloaded.fieldsFor("Master of X", "Course Based", null).get("tuitionPerCreditDomestic"));
    assertThrows(
        IllegalArgumentException.class,
        () -> reloaded.update("<main></main>", INTERNATIONAL, null));
    assertEquals(
        "$285.20",
        reloaded.fieldsFor("Master of X", "Course Based", null).get("tuitionPerCreditDomestic"));
  }

  @Test
  void parserAddsTuition() throws Exception {
    String html =
        """
        <main><h1>Doctor of Philosophy (Chemistry)</h1><div><p></p><dt>Program Type:</dt> Thesis Based <p></p></div></main>\
        """;
    var f =
        new AlbertaParser(tuition())
            .parse(html, "https://www.ualberta.ca/x.html", "now")
            .getFirst()
            .fields();
    assertEquals("$10518.72", f.get("tuitionPerYearInternational"));
  }
}
