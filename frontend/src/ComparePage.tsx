import { useEffect, useState } from 'react'
import { errorMessage, get } from './api.ts'
import type { Comparison, ProgramOption, ProgramRow } from './types.ts'

const SELECTED_BY_DEFAULT = 3
/** Wait for a pause in typing before asking the backend. */
const SEARCH_DELAY_MS = 250
/** Shown in the column headings, so not repeated as rows. */
const HEADING_COLUMNS = new Set(['University', 'Program Name', 'URL'])

function groupByUniversity(options: ProgramOption[]) {
  const groups = new Map<string, ProgramOption[]>()
  for (const o of options) groups.set(o.university, [...(groups.get(o.university) ?? []), o])
  return groups
}

export default function ComparePage() {
  const [options, setOptions] = useState<ProgramOption[]>([])
  const [query, setQuery] = useState('')
  const [url, setUrl] = useState('')
  const [chosen, setChosen] = useState<ProgramOption | null>(null)
  const [comparison, setComparison] = useState<Comparison | null>(null)
  const [selected, setSelected] = useState<Set<string>>(new Set())
  const [onlyDifferences, setOnlyDifferences] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true
    const timer = setTimeout(() => {
      get<ProgramOption[]>('/compare/programs', { q: query.trim() })
        .then(o => { if (active) { setOptions(o); setError('') } })
        .catch(e => { if (active) setError(errorMessage(e)) })
    }, query ? SEARCH_DELAY_MS : 0)
    return () => { active = false; clearTimeout(timer) }
  }, [query])

  useEffect(() => {
    if (!url) { setComparison(null); return }
    let active = true
    get<Comparison>('/compare', { url, limit: 10 })
      .then(c => {
        if (!active) return
        setComparison(c); setError('')
        setSelected(new Set(c.matches.slice(0, SELECTED_BY_DEFAULT).map(m => m.program.URL)))
      })
      .catch(e => { if (active) { setError(errorMessage(e)); setComparison(null) } })
    return () => { active = false }
  }, [url])

  function choose(next: string) {
    setUrl(next)
    setChosen(options.find(o => o.url === next) ?? null)
  }

  /** The chosen program stays in the list when a new search leaves it out. */
  const shown = chosen && !options.some(o => o.url === chosen.url) ? [chosen, ...options] : options

  function toggle(matchUrl: string) {
    const next = new Set(selected)
    if (next.has(matchUrl)) next.delete(matchUrl); else next.add(matchUrl)
    setSelected(next)
  }

  const columns: ProgramRow[] = comparison
    ? [comparison.program, ...comparison.matches.filter(m => selected.has(m.program.URL)).map(m => m.program)] : []
  const rows = columns.length ? Object.keys(columns[0]).filter(key => {
    if (HEADING_COLUMNS.has(key)) return false
    const values = columns.map(c => c[key] ?? '')
    if (values.every(v => !v)) return false
    return !onlyDifferences || new Set(values).size > 1
  }) : []

  return (
    <>
      {error && <div className="alert alert-danger" role="alert">{error}</div>}
      <article className="card shadow-sm mb-3">
        <div className="card-body">
          <h2 className="h5 card-title">Compare programs</h2>
          <p className="text-secondary small">Pick a program to find similar programs at other universities. Similarity uses the subject words
            of the program name, specialization and academic unit (TF-IDF and cosine similarity), for the same degree level.</p>
          <div className="row g-2">
            <div className="col-md-5">
              <input type="search" className="form-control" placeholder="Search programs, e.g. computing master's" aria-label="Search programs"
                value={query} onChange={e => setQuery(e.target.value)} maxLength={100} />
              <div className="form-text">{options.length} {options.length === 1 ? 'program' : 'programs'}{query.trim() ? ' match' : ''}</div>
            </div>
            <div className="col-md-7">
              <select className="form-select" aria-label="Program" value={url} onChange={e => choose(e.target.value)}>
                <option value="">{shown.length ? 'Choose a program…' : 'No programs match the search'}</option>
                {[...groupByUniversity(shown)].map(([university, list]) => (
                  <optgroup key={university} label={university}>
                    {list.map(o => <option key={o.url} value={o.url}>{o.title}{o.degreeLevel ? ` · ${o.degreeLevel}` : ''}</option>)}
                  </optgroup>
                ))}
              </select>
            </div>
          </div>
        </div>
      </article>

      {comparison && (
        <div className="row g-3">
          <div className="col-lg-4">
            <article className="card shadow-sm">
              <div className="card-body">
                <h3 className="h5 card-title">Similar programs</h3>
                {comparison.matches.length === 0 && <p className="mb-0">No similar programs at other universities.</p>}
                <ul className="list-unstyled mb-0">
                  {comparison.matches.map(m => (
                    <li className="border-top py-2" key={m.program.URL}>
                      <label className="form-check d-flex gap-2 mb-1">
                        <input type="checkbox" className="form-check-input flex-shrink-0" checked={selected.has(m.program.URL)} onChange={() => toggle(m.program.URL)} />
                        <span><span className="fw-semibold">{m.program['Program Name']}</span><br />
                          <span className="text-secondary small">{m.program.University}</span></span>
                      </label>
                      <div className="d-flex align-items-center gap-2 small">
                        <div className="progress flex-grow-1" role="progressbar" aria-label="Similarity" aria-valuenow={Math.round(m.score * 100)} aria-valuemin={0} aria-valuemax={100}>
                          <div className="progress-bar" style={{ width: `${m.score * 100}%` }} />
                        </div>
                        <span className="text-nowrap">{Math.round(m.score * 100)}%</span>
                      </div>
                      <div className="d-flex flex-wrap gap-1 mt-1">
                        {m.sharedWords.map(w => <span className="badge text-bg-light border" key={w}>{w}</span>)}
                      </div>
                    </li>
                  ))}
                </ul>
              </div>
            </article>
          </div>

          <div className="col-lg-8">
            <article className="card shadow-sm">
              <div className="card-body">
                <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                  <h3 className="h5 card-title mb-0">Side by side</h3>
                  <label className="form-check form-switch mb-0">
                    <input type="checkbox" role="switch" className="form-check-input" checked={onlyDifferences} onChange={e => setOnlyDifferences(e.target.checked)} />
                    <span className="form-check-label">Only differences</span>
                  </label>
                </div>
                <div className="table-responsive">
                  <table className="table table-sm align-top mb-0">
                    <thead>
                      <tr>
                        <th scope="col"></th>
                        {columns.map((c, i) => (
                          <th scope="col" key={c.URL} className={i === 0 ? 'table-primary' : ''}>
                            <a href={c.URL} target="_blank" rel="noreferrer">{c['Program Name']}</a>
                            <div className="fw-normal text-secondary small">{c.University}</div>
                          </th>
                        ))}
                      </tr>
                    </thead>
                    <tbody>
                      {rows.map(key => (
                        <tr key={key}>
                          <th scope="row" className="fw-semibold small">{key}</th>
                          {columns.map((c, i) => <td key={c.URL} className={i === 0 ? 'table-primary' : ''}>{c[key] || <span className="text-secondary">—</span>}</td>)}
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
                {rows.length === 0 && <p className="mb-0 mt-2">{onlyDifferences ? 'No differences in the values given.' : 'No values to compare.'}</p>}
              </div>
            </article>
          </div>
        </div>
      )}
    </>
  )
}
