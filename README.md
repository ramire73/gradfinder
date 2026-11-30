# GradFinder

Search graduate programs at Canadian universities. Spring Boot (Java 25) and React (TypeScript, Bootstrap).

## Technology stack

| Part | Technology | Version | Used for |
|---|---|---|---|
| Backend | Java (JDK) | 25 | All features |
| | Spring Boot (Web MVC, Validation) | 4.2.0 | REST API and request checks |
| | Selenium with Google Chrome | 4.54.0 | Web crawler |
| | Jsoup | 1.24.1 | HTML parser |
| | Jackson | 3.1.8 | Reading and writing JSON |
| | Maven (wrapper included) | 3.10.1 | Build |
| Tests | JUnit, Spring Boot Test | Set by Spring Boot | Backend tests |
| Frontend | React | 19.3.1 | Displaying results |
| | TypeScript | 7.0.2 | Frontend code, with type checking |
| | Bootstrap | 5.3.9 | Styling |
| | Vite | 8.3.8 | Development server and build |
| Storage | JSON and HTML files in `backend/data` | | Programs, crawled pages and search history; no database |

The features are implemented in the backend. The frontend calls its REST API under `/api` and displays the answers.

## Run

Needs JDK 25, Google Chrome and Node.js LTS.

Start the backend:

    cd backend
    .\mvnw.cmd spring-boot:run

Start the frontend in a second terminal:

    cd frontend
    npm install
    npm run dev

Open http://localhost:5173, or the address that Vite prints if that port is in use.

### IntelliJ IDEA

Run `GradfinderApplication`. In **Run > Edit Configurations**, set **Working directory** to the `backend` folder.
From any other folder the app starts but finds no data and shows 0 programs.

### Eclipse

Use an Eclipse version that supports Java 25.

1. Choose **File > Import > Maven > Existing Maven Projects**, select the `backend` folder and click **Finish**.
   Wait for Maven to download the dependencies.
2. In **Window > Preferences > Java > Installed JREs**, add JDK 25 and tick it.
3. Right-click the project and choose **Maven > Update Project**, then **OK**.
4. Open `src/main/java/ca/gradfinder/GradfinderApplication.java`, right-click it and choose **Run As > Java Application**.
5. If the app shows 0 programs, open **Run > Run Configurations > Arguments** and set **Working directory** to the
   `backend` folder. The default, the project folder, is correct.

To run the tests, right-click the project and choose **Run As > JUnit Test** or **Run As > Maven test**.
Start the frontend from a terminal as shown above.

### Check and fix

- http://localhost:8080/api/stats shows how many programs are loaded.
- "Port 8080 was already in use" means another copy of the backend is running. Stop it first.

### Test and build

    cd backend
    .\mvnw.cmd test

    cd frontend
    npm run build

The frontend build also checks the TypeScript types.

## Project structure

| Folder | Contents |
|---|---|
| `backend/src/main/java/ca/gradfinder` | Backend code, one package per area |
| `backend/data/csv` | CSV files from earlier crawls, one per university, named after it (input) |
| `backend/data/output` | CSV made from each website crawled by this app, for example `ualberta_programs.csv` |
| `backend/data/programs` | Crawled program data, one JSON file per university |
| `backend/data/html` | Saved copies of crawled pages (local only) |
| `backend/data/search-history.json` | Search frequency (local only) |
| `backend/data/search-log.json` | Last 50 search queries with time (local only) |
| `frontend/src` | React pages: `SearchPage` (with `ComparePanel`, `PagePatterns` and `CommonPatterns`), `CrawlerPage`, `DatasetPage` |

## User interface

| Tab | Shows |
|---|---|
| Search | Search with the text tools built in: word completion, spell check (unknown words and "did you mean"), inverted index (pages and occurrences of each searched word), frequency count (each word's occurrences on every result), data validation (says when the query is a valid postal code, phone number, email, web address or date), filters, most searched words, recent searches, patterns across all pages (the most common emails, dates, money amounts and so on, by type). Each result's **Details** lists its fields and the patterns found on the page; **Compare similar** shows similar programs at other universities side by side |
| Crawler | Starts the crawler of the chosen university and shows its progress |
| Dataset | Combined dataset, summary statistics (degree levels, program types, delivery, components, faculties, most common fields of study; all universities or one), filled columns, values to check, CSV download |

## Where each feature is

Paths are under `backend/src/main/java/ca/gradfinder`.

| Feature | Code | Method |
|---|---|---|
| Web crawler | `crawler/UniversityCrawler`, `crawler/SeleniumCrawler`, `crawler/AlbertaCrawler` | Selenium, robots.txt, delay between pages |
| HTML parser | `parser/ProgramParser`, `parser/HtmlProgramParser`, `parser/AlbertaParser` | Jsoup |
| Spell checking | `algorithms/SpellChecker`, `algorithms/EditDistance` | Dynamic programming |
| Word completion | `algorithms/TernarySearchTree` | Ternary search tree (a trie with three children per node) |
| Frequency count | `algorithms/WordCounter` | Knuth-Morris-Pratt |
| Search frequency | `service/SearchHistoryService` | Red-black tree (`java.util.TreeMap`) for counts, deque for the query log, saved as JSON |
| Page ranking | `algorithms/PageRanker` | Min-heap on occurrences |
| Inverted indexing | `algorithms/InvertedIndex` | Hash map of word to page counts |
| Compare similar programs | `service/ProgramComparerService`, `algorithms/TfIdfModel`, `algorithms/TermVector`, `algorithms/Stemmer` | TF-IDF vectors (sparse hash maps) and cosine similarity over stemmed subject words, same degree level |
| Summary statistics | `service/DatasetSummaryService`, `service/SubjectWordsService` | Hash-map counts sorted by frequency, tail folded into "Other"; fields of study from stemmed subject words |
| Data validation | `service/InputValidatorService` | Regular expressions (all kept in `common/Regexes`) |
| Finding patterns | `service/PatternFinderService` | Regular expressions (all kept in `common/Regexes`) |
| Data processing and organization | `processing/ProgramProcessor`, `processing/ProgramDataset` | One normalizer per kind of value |

## Data processing and organization

The base format is the University of British Columbia file: its 38 columns, their order and its wording for
Program Components. Every other university is fitted to it (`model/ProgramFields`).

1. Values are kept as the source writes them. Each `ProgramSourceService` supplies programs:
   `CsvProgramSourceService` reads `backend/data/csv/<university name>.csv`, and `ProgramStoreService` reads crawled programs
   from `backend/data/programs`. For the same URL, crawled values win and the CSV fills the gaps.
2. `ProgramProcessor` puts every value into the base format below.
3. `ProgramDataset` combines all universities. Every row has the same columns in the same order; missing values are empty.
   University comes first; Degree Level, Program Type, Notes and Crawled At follow the base columns.

After a crawl, `UniversityCsvExporter` saves the CSV of that website in `backend/data/output`, with exactly the base columns.

Search, filters, the Dataset tab and the CSV all use this dataset. It is rebuilt at startup and after a crawl.

| Kind of value | Common format | Example |
|---|---|---|
| Money | Canadian dollars, two decimals; other details go to Notes | `$7,600.00 (2026-27)` becomes `7600.00` |
| Dates | `YYYY-MM-DD`, keeping labels | `2-Nov-26` becomes `2026-11-02` |
| Intake | Term and year (September = Fall, January = Winter, May = Summer) | `Sep-27` becomes `Fall 2027` |
| Mode of delivery | In person, Online, Hybrid | `On Campus or Online` becomes `In person; Online` |
| Program type, degree level | Fixed names; if not given, they come from the title and the components | `Course Based, Thesis Based` becomes `Course Based; Thesis Based` |
| Program components | Wording of the base file | `Coursework + Thesis` becomes `Coursework + Thesis required` |
| Percentages, years | Plain numbers with their unit | `100.00%` becomes `100%`, `1 years` becomes `1 year` |
| Counts | Whole numbers | `1,250` becomes `1250` |
| Text | Same spaces, apostrophes and accents | |

A value that does not fit is kept as it is and listed as needing a check; nothing is guessed.

## Object-oriented design

| Principle | Where |
|---|---|
| Abstraction | `UniversityCrawler`, `ProgramParser`, `ProgramSourceService`, `StringDistance` and `FieldNormalizer` interfaces |
| Inheritance | `AlbertaCrawler` extends `SeleniumCrawler`; `AlbertaParser` extends `HtmlProgramParser` |
| Polymorphism | `CrawlService` uses any crawler and parser; `SpellChecker` uses any `StringDistance` |
| Encapsulation | Private state and rules, for example in `TernarySearchTree`, `InvertedIndex` and `InputValidatorService` |
| Dependency injection | Objects are passed to constructors, mostly by Spring |
| Design patterns | Template method (`SeleniumCrawler`, `HtmlProgramParser`), strategy (`StringDistance`, `FieldNormalizer`) |

## REST API

The frontend uses these, and they also work without it. Paths start with `/api`.

| Feature | Request |
|---|---|
| Search and page ranking | `GET /search?q=anthropology` (add `&record=true` to count the search). Each hit has `wordCounts`; the result also has `words` (pages and occurrences per word, from the index), `suggestions` and `formats` |
| Filter options | `GET /filters` |
| Word completion | `GET /complete?prefix=anth` |
| Spell checking | `GET /spell?word=reserch` |
| Frequency count | `GET /frequency?word=capstone&url=<page URL>` |
| Search frequency | `GET /history` (top 20 words), `GET /history/log` (10 most recent queries) |
| Inverted index | `GET /index?word=thesis` |
| Finding patterns | `GET /patterns?type=money` (all pages or `&url=`); `GET /patterns/page?url=<page URL>` for every type on one page; `GET /patterns/common?type=email&limit=15` for the matches on the most pages |
| Compare similar programs | `GET /compare/programs` for the list (add `?q=comp sci master` to search it); `GET /compare?url=<program URL>&limit=5` |
| Data validation | `POST /validate` with `{"type": "postalCode", "value": "T6G 2E1"}` |
| Crawler | `POST /crawl` with `{"university": "ualberta", "limit": 10, "refresh": false}`; `GET /crawl` for progress; `GET /crawlers` for the universities |
| Combined dataset | `GET /dataset`, `GET /dataset.csv`, `GET /dataset/report` |
| Summary statistics | `GET /dataset/summary` (add `?university=University of Alberta` for one, `&limit=8` values per breakdown) |
| CSV of one university | `GET /dataset.csv?university=University of Alberta` |
| Crawled pages and totals | `GET /pages`, `GET /stats` |
| Pattern and validation types | `GET /pattern-types`, `GET /validation-types` |

## Current data

| University | Source | Coverage |
|---|---|---|
| British Columbia | CSV from an earlier crawl | 61 master's programs in Science and Applied Science |
| Alberta | Crawler | Part of the program list; deadline and enrolment columns are mostly not on its pages. Tuition comes from the Graduate Studies fee pages and the non-standard fee list, read at the start of each crawl and saved in `backend/data/html/ualberta/fees` |

## Adding another university

Write two classes and mark both with `@Component`. Nothing else changes: the backend finds them when it starts
and the Crawler tab lists the university.

| Interface | Class to write | Job |
|---|---|---|
| `crawler/UniversityCrawler` | `WindsorCrawler` | Find the program pages and download their HTML |
| `parser/ProgramParser` | `WindsorParser` | Turn one page into one or more `ProgramRecord` objects |

Both return the same `code()`, for example `uwindsor`, and use the same university name.
Usually it is easiest to extend `SeleniumCrawler` and `HtmlProgramParser`, which already do the shared steps
(browser, robots.txt, delay, page text). `AlbertaCrawler` and `AlbertaParser` are the examples to follow.
If one page has several degrees, give each record its own URL by adding a fragment: `url + "#ma"`.

### Without a crawler

Put a CSV with the base columns in `backend/data/csv/<university name>.csv` and restart the backend.
Degrees that share a page get their own URL automatically.

Or put a JSON array, with page text, in `backend/data/programs/<name>.json`:

    [{
      "university": "University of Windsor",
      "title": "Master of ...",
      "url": "https://...",
      "crawledAt": "2026-11-24T15:00:00Z",
      "fields": { "faculty": "...", "degreeLevel": "Master's" },
      "text": "All visible text of the page"
    }]

Use the keys in `model/ProgramFields` for the agreed columns; extra keys are allowed.
Each record needs its own URL; if two share one, only the last is kept.
Leave out fields that the website does not give. Records that fail validation are skipped and logged.
