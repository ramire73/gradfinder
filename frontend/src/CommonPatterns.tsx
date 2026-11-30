import { useEffect, useState } from 'react'
import { errorMessage, get } from './api.ts'
import type { PatternCount } from './types.ts'

const label = (type: string) => type.replace(/([A-Z])/g, ' $1').toLowerCase()

/** The most common emails, dates, money amounts and other patterns across all crawled pages. */
export default function CommonPatterns() {
  const [types, setTypes] = useState<string[]>([])
  const [type, setType] = useState('')
  const [found, setFound] = useState<PatternCount[] | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    get<string[]>('/pattern-types').then(t => { setTypes(t); setType(t[0] ?? '') }).catch(e => setError(errorMessage(e)))
  }, [])

  useEffect(() => {
    if (!type) return
    let active = true
    setFound(null)
    get<PatternCount[]>('/patterns/common', { type, limit: 15 })
      .then(f => { if (active) { setFound(f); setError('') } })
      .catch(e => { if (active) setError(errorMessage(e)) })
    return () => { active = false }
  }, [type])

  return (
    <div className="card shadow-sm mt-3">
      <div className="card-body">
        <h2 className="h5">Patterns across all pages</h2>
        <select className="form-select form-select-sm mb-2" aria-label="Pattern type" value={type} onChange={e => setType(e.target.value)}>
          {types.map(t => <option key={t} value={t}>{label(t)}</option>)}
        </select>
        {error && <p className="text-danger small mb-0">{error}</p>}
        {!error && !found && type && <p className="text-secondary small mb-0">Looking for patterns…</p>}
        {found && !found.length && <p className="text-secondary small mb-0">No {label(type)} found.</p>}
        {found && found.length > 0 && (
          <ul className="list-unstyled small mb-0">
            {found.map(f => (
              <li className="d-flex justify-content-between gap-2 py-1 border-top" key={f.match}>
                <span className="text-break">{f.match}</span>
                <span className="text-secondary text-nowrap" title={`${f.occurrences} time${f.occurrences === 1 ? '' : 's'} in all`}>
                  {f.pages} page{f.pages === 1 ? '' : 's'}
                </span>
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  )
}
