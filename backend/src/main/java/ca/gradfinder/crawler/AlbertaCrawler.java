package ca.gradfinder.crawler;

import ca.gradfinder.fees.AlbertaTuition;
import ca.gradfinder.parser.AlbertaParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.openqa.selenium.By;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Selenium crawler for University of Alberta graduate programs. The program list is drawn by
 * JavaScript (Coveo), so a real browser is needed.
 */
@Component
public final class AlbertaCrawler extends SeleniumCrawler {
  private static final String HOST = "https://www.ualberta.ca";
  private static final String LIST = HOST + "/en/graduate-programs/index.html";
  private static final String PROGRAM_PREFIX = HOST + "/en/graduate-programs/";
  private static final By LINKS = By.cssSelector(".CoveoResult a.CoveoResultLink");
  private static final By TOTAL = By.cssSelector(".coveo-highlight-total-count");
  private static final String FEES = HOST + "/en/graduate-studies/fees-funding/tuition-fees/";

  /**
   * The non-standard fee list is a Google Doc linked from the fees site; its id changes each year.
   */
  private static final By DOC_LINK = By.cssSelector("main a[href*='docs.google.com/document/d/']");

  private static final Pattern DOC_ID = Pattern.compile("/document/d/([\\w-]+)");
  private static final String DOCS = "https://docs.google.com";
  private final AlbertaTuition tuition;
  private final HttpClient http =
      HttpClient.newBuilder()
          .followRedirects(HttpClient.Redirect.NORMAL)
          .connectTimeout(Duration.ofSeconds(30))
          .build();

  public AlbertaCrawler(
      @Value("${gradfinder.crawl-delay-seconds}") int delaySeconds, AlbertaTuition tuition) {
    super(delaySeconds);
    this.tuition = tuition;
  }

  @Override
  public String code() {
    return AlbertaParser.CODE;
  }

  @Override
  public String university() {
    return AlbertaParser.UNIVERSITY;
  }

  @Override
  protected String host() {
    return HOST;
  }

  @Override
  protected String listUrl() {
    return LIST;
  }

  @Override
  protected By pageReady() {
    return By.cssSelector("main h1");
  }

  /**
   * Tuition is not on the program pages, so the fee pages are read first. If that fails, the last
   * saved fees are used.
   */
  @Override
  protected void beforeLinks(WebDriver driver, RobotsTxt robots, Consumer<String> log)
      throws InterruptedException {
    try {
      String domestic = feePage(driver, robots, FEES + "instructional-fees-domestic.html");
      String international =
          feePage(driver, robots, FEES + "instructional-fees-international.html");
      String nonStandard = nonStandardList(driver, robots, log);
      tuition.update(domestic, international, nonStandard);
      log.accept("Read the tuition fee pages");
    } catch (IOException | RuntimeException e) {
      log.accept(
          "Could not read the tuition fees, so the last saved fees are used: "
              + String.valueOf(e.getMessage()).lines().findFirst().orElse(""));
    }
  }

  private String feePage(WebDriver driver, RobotsTxt robots, String url)
      throws IOException, InterruptedException {
    if (!robots.isAllowed(URI.create(url).getPath()))
      throw new IOException("robots.txt does not allow " + url);
    pause();
    open(driver, url);
    new WebDriverWait(driver, Duration.ofSeconds(20))
        .until(ExpectedConditions.presenceOfElementLocated(By.cssSelector("main table")));
    return driver.getPageSource();
  }

  /** Plain-text export of the Google Doc, or null if the link or the document cannot be read. */
  private String nonStandardList(WebDriver driver, RobotsTxt robots, Consumer<String> log)
      throws IOException, InterruptedException {
    String page = FEES + "non-standard.html";
    if (!robots.isAllowed(URI.create(page).getPath())) return null;
    pause();
    open(driver, page);
    new WebDriverWait(driver, Duration.ofSeconds(20))
        .until(ExpectedConditions.presenceOfElementLocated(By.cssSelector("main h1")));
    Matcher id =
        driver.findElements(DOC_LINK).stream()
            .map(e -> DOC_ID.matcher(String.valueOf(e.getAttribute("href"))))
            .filter(Matcher::find)
            .findFirst()
            .orElse(null);
    if (id == null) {
      log.accept("No link to the non-standard fee list was found");
      return null;
    }
    String path = "/document/d/" + id.group(1) + "/export";
    HttpResponse<String> rules = get(DOCS + "/robots.txt");
    if (rules.statusCode() != 200 || !new RobotsTxt(rules.body()).isAllowed(path)) return null;
    pause();
    HttpResponse<String> doc = get(DOCS + path + "?format=txt");
    if (doc.statusCode() == 200) return doc.body();
    log.accept("The non-standard fee list could not be read (HTTP " + doc.statusCode() + ")");
    return null;
  }

  private HttpResponse<String> get(String url) throws IOException, InterruptedException {
    HttpRequest request =
        HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30)).GET().build();
    return http.send(
        request, HttpResponse.BodyHandlers.ofString(java.nio.charset.StandardCharsets.UTF_8));
  }

  @Override
  protected List<String> collectLinks(
      WebDriver driver, int limit, Set<String> done, RobotsTxt robots, Consumer<String> log)
      throws InterruptedException, IOException {
    Set<String> seen = new LinkedHashSet<>();
    List<String> wanted = new ArrayList<>();
    WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(30));
    wait.ignoring(StaleElementReferenceException.class);
    int offset = 0, total = Integer.MAX_VALUE;
    while (offset < total && wanted.size() < limit) {
      if (offset > 0) pause();
      open(driver, LIST + "#first=" + offset + "&sort=%40ua__grad_sub%20ascending");
      String expected = Integer.toString(offset + 1);
      // Wait for "Results 25-48 of 297". The summary is hidden by CSS, so getText() would be empty.
      wait.until(d ->
          d.findElement(By.cssSelector(".coveo-highlight-first"))
              .getAttribute("textContent")
              .replace(",", "")
              .equals(expected));
      List<String> hrefs =
          wait.until(d -> {
            List<String> h =
                d.findElements(LINKS).stream().map(e -> e.getAttribute("href")).toList();
            return h.isEmpty() ? null : h;
          });
      total =
          Integer.parseInt(
              driver.findElement(TOTAL).getAttribute("textContent").replaceAll("\\D", ""));
      for (String url : hrefs)
        if (url.startsWith(PROGRAM_PREFIX)
            && robots.isAllowed(URI.create(url).getPath())
            && seen.add(url)
            && !done.contains(url)
            && wanted.size() < limit) wanted.add(url);
      offset += hrefs.size();
      log.accept("Read program list: " + Math.min(offset, total) + " of " + total);
    }
    return wanted;
  }
}
