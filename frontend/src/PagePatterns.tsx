import { useEffect, useState } from 'react'
import { errorMessage, get } from './api.ts'
import type { Counts } from './types.ts'

/** Emails, dates, money and the other patterns found on one crawled page. Loaded when first shown. */
export default function PagePatterns({ url }: { url: string }) {
  const [found, setFound] = useState<Record<string, Counts> | null>(null)
  const [error, setError] = useState('')
  useEffect(() => {
    let active = true
    get<Record<string, Counts>>('/patterns/page', { url })
      .then(f => { if (active) setFound(f) })
      .catch(e => { if (active) setError(errorMessage(e)) })
    return () => { active = false }
  }, [url])

  if (error) return <p className="text-danger small mb-0">{error}</p>
  if (!found) return <p className="text-secondary small mb-0">Looking for patterns…</p>
  const types = Object.entries(found)
  if (!types.length) return <p className="text-secondary small mb-0">No patterns found on this page.</p>
  return (
    <dl className="mb-0">
      {types.map(([type, matches]) => (
        <div className="row border-top mx-0 py-2" key={type}>
          <dt className="col-sm-4 px-0">{type.replace(/([A-Z])/g, ' $1')}</dt>
          <dd className="col-sm-8 px-0 mb-0 d-flex flex-wrap gap-1">
            {Object.entries(matches).map(([m, n]) => (
              <span className="badge text-bg-light border fw-normal" key={m}>{m}{n > 1 && <span className="text-secondary"> ×{n}</span>}</span>
            ))}
          </dd>
        </div>
      ))}
    </dl>
  )
}
