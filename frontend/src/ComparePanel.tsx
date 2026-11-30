import { useEffect, useState } from 'react'
import { errorMessage, get } from './api.ts'
import type { Comparison, ProgramRow } from './types.ts'

const SELECTED_BY_DEFAULT = 3
/** Shown in the column headings, so not repeated as rows. */
const HEADING_COLUMNS = new Set(['University', 'Program Name', 'URL'])

interface Props {
  /** The program picked in the search results. */
  url: string
  onClose: () => void
}

/** Similar programs at other universities, and a side-by-side table of the chosen ones. */
export default function ComparePanel({ url, onClose }: Props) {
  const [comparison, setComparison] = useState<Comparison | null>(null)
  const [selected, setSelected] = useState<Set<string>>(new Set())
  const [onlyDifferences, setOnlyDifferences] = useState(false)
  const [error, setError] = useState('')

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
      <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-2">
        <div>
          <h2 className="h5 mb-1">Compare: {comparison?.program['Program Name'] ?? '…'}</h2>
          <p className="text-secondary small mb-0">Similar programs at other universities, from the subject words of the program name,
            specialization and academic unit (TF-IDF and cosine similarity), for the same degree level.</p>
        </div>
        <button type="button" className="btn-close" aria-label="Close comparison" onClick={onClose} />
      </div>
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
