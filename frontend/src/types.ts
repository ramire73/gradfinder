// Shapes of the JSON sent by the backend (see ApiController).
export interface Program {
  university: string
  title: string
  url: string
  crawledAt: string
  fields: Record<string, string>
}
export interface SearchResult {
  total: number
  hits: { program: Program; score: number; wordCounts: Counts }[] // occurrences of each searched word on the page
  suggestions: Record<string, string[]>
  words: WordInfo[] // what the inverted index and the spell checker know about each searched word
  formats: string[] // data formats the whole query is valid in, for example "postalCode"
}
export interface WordInfo { word: string; known: boolean; pages: number; occurrences: number }
export type Counts = Record<string, number>
export interface PatternCount { match: string; occurrences: number; pages: number }
export interface SearchLogEntry { query: string; searchedAt: string }
export type FilterOptions = Record<string, string[]>
export type Filters = Record<string, string>
export interface CrawlStatus { running: boolean; message: string; saved: number }
export interface Stats { programs: number; vocabulary: number }
export interface DatasetReport {
  programs: number
  programsPerUniversity: Counts
  filledPerColumn: Counts
  issues: { university: string; program: string; column: string; value: string; reason: string }[]
}
export type ProgramRow = Record<string, string> // one row of the dataset, keyed by column heading
export interface ProgramOption { university: string; title: string; url: string; degreeLevel: string }
export interface Comparison {
  program: ProgramRow
  matches: { program: ProgramRow; score: number; sharedWords: string[] }[]
}
export interface ValueCount { value: string; programs: number }
export interface DatasetSummary {
  university: string // empty for all universities
  programs: number
  universities: number
  breakdowns: { key: string; label: string; counts: ValueCount[] }[]
  fields: ValueCount[] // most common fields of study
}
