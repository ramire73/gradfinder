# gradfinder

## Java format rules

Google Java Style, applied by google-java-format through Spotless (`backend/pom.xml`).
Every build runs `spotless:check` and Checkstyle (`backend/config/checkstyle.xml`) and fails on a violation.

- After changing Java code, run `./mvnw spotless:apply` in `backend`; do not format by hand.
- 2-space indent, +4 for continuation lines, 100-character lines. Long string literals are reflowed at spaces;
  a literal without spaces (a regex) may stay longer.
- No wildcard imports; static imports first, then the others, in ASCII order, with no blank lines between groups.
- Names: `UPPER_SNAKE` constants (loggers are `log`), `camelCase` methods, fields, parameters and record components,
  `PascalCase` types. One top-level type per file, named like the file.
- Modifiers in the standard order; no redundant modifiers (for example `public` in an interface).

## Design

- Object-oriented: features live in backend classes; the frontend only displays what the API returns.
- Each class starts with a Javadoc saying what it is for.
- Every type in the `service` package ends in `Service`, for example `SearchEngineService`.
- Regular expressions are `Pattern` constants in `common/Regexes`, named by what they match; classes use
  `Regexes.NAME.matcher(...)` instead of `String.matches`, `replaceAll`, `replaceFirst` or `split` with a regex.
