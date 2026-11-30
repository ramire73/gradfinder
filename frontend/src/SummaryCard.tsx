import { useEffect, useState } from 'react'
import { errorMessage, get } from './api.ts'
import type { DatasetSummary, ValueCount } from './types.ts'

const LIMIT = 8
/** "Other (n)" and "Not given" are not values of the data, so their bars are grey. */
const isRest = (value: string) => value === 'Not given' || value.startsWith('Other (')

function Bars({ title, counts, total }: { title: string; counts: ValueCount[]; total: number }) {
  const max = Math.max(1, ...counts.map(c => c.programs))
  return (
    <section className="col">
      <h4 className="h6">{title}</h4>
      {counts.length === 0 ? <p className="text-secondary small mb-0">No values.</p> : (
        <div role="list">
          {counts.map(c => {
            const share = total ? Math.round((c.programs / total) * 100) : 0
            const tip = `${c.value}: ${c.programs} of ${total} programs (${share}%)`
            return (
              <div className="bar-row small" role="listitem" key={c.value} title={tip} aria-label={tip}>
                <span className={`bar-label ${isRest(c.value) ? 'text-secondary' : ''}`}>{c.value}</span>
                <div className={`bar ${isRest(c.value) ? 'muted' : ''}`} style={{ width: `${(c.programs / max) * 100}%` }} />
                <span className="text-end">{c.programs}</span>
              </div>
            )
          })}
        </div>
      )}
    </section>
  )
}

export default function SummaryCard({ universities }: { universities: string[] }) {
  const [university, setUniversity] = useState('')
  const [summary, setSummary] = useState<DatasetSummary | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true
    get<DatasetSummary>('/dataset/summary', { university, limit: LIMIT })
      .then(s => { if (active) { setSummary(s); setError('') } })
      .catch(e => { if (active) setError(errorMessage(e)) })
    return () => { active = false }
  }, [university])

  return (
    <article className="card shadow-sm mb-3">
      <div className="card-body">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <h2 className="h5 card-title mb-0">Summary</h2>
          <select className="form-select w-auto" aria-label="University" value={university} onChange={e => setUniversity(e.target.value)}>
            <option value="">All universities</option>
            {universities.map(u => <option key={u}>{u}</option>)}
          </select>
        </div>
        {error && <div className="alert alert-danger" role="alert">{error}</div>}
        {summary && (
          <>
            <div className="d-flex flex-wrap gap-4 mb-3">
              <div><div className="fs-3 fw-semibold lh-1">{summary.programs}</div><div className="text-secondary small">programs</div></div>
              <div><div className="fs-3 fw-semibold lh-1">{summary.universities}</div><div className="text-secondary small">{summary.universities === 1 ? 'university' : 'universities'}</div></div>
            </div>
            <div className="row row-cols-1 row-cols-md-2 row-cols-xl-3 g-4">
              {summary.breakdowns.map(b => <Bars key={b.key} title={b.label} counts={b.counts} total={summary.programs} />)}
              <Bars title="Most common fields of study" counts={summary.fields} total={summary.programs} />
            </div>
            <p className="text-secondary small mt-3 mb-0">Number of programs. A program with more than one value (for example both Master's and Doctoral)
              is counted for each. Fields of study come from the subject words of program names and academic units; related forms count as one.</p>
          </>
        )}
      </div>
    </article>
  )
}
