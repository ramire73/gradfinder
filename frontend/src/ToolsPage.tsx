import { useEffect, useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { errorMessage, get, post } from './api.ts'
import type { Counts, Frequency, IndexEntry, PageLink, Spelling } from './types.ts'

type Values = Record<string, string>
const TOOLS = ['Frequency count', 'Spell check', 'Inverted index', 'Find patterns', 'Validate data'] as const
type ToolName = typeof TOOLS[number]
const panelId = (name: string) => 'tool-' + name.toLowerCase().replace(/\s+/g, '-')

interface ToolProps<T> {
  title: ToolName
  active: boolean
  about: string
  children: ReactNode
  action: (values: Values) => Promise<T>
  show: (result: T) => ReactNode
}

function Tool<T>({ title, active, about, children, action, show }: ToolProps<T>) {
  const [result, setResult] = useState<T | null>(null)
  const [error, setError] = useState('')
  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const values: Values = {}
    new FormData(e.currentTarget).forEach((v, k) => { values[k] = String(v) })
    try {
      const answer = await action(values)
      setResult(() => answer); setError('')
    } catch (err) { setError(errorMessage(err)); setResult(null) }
  }
  // Hidden instead of removed, so each tool keeps its inputs and result when switching tabs.
  return (
    <section id={panelId(title)} role="tabpanel" aria-labelledby={panelId(title) + '-tab'} hidden={!active}>
      <h3 className="h5">{title}</h3>
      <p className="text-secondary small">{about}</p>
      <div className="row g-4">
        <form className="col-lg-5 d-grid gap-2 align-content-start" onSubmit={submit}>{children}<button className="btn btn-primary">Run</button></form>
        <div className="col-lg-7 output" aria-live="polite">
          {error && <div className="alert alert-danger mb-0">{error}</div>}
          {result !== null && show(result)}
        </div>
      </div>
    </section>
  )
}

function Rows({ rows }: { rows: [string, number][] }) {
  if (rows.length === 0) return <p className="mb-0">Nothing found.</p>
  return (
    <table className="table table-sm table-striped mb-0">
      <tbody>{rows.map(([k, v], i) => <tr key={i}><td>{k}</td><td className="text-end">{v}</td></tr>)}</tbody>
    </table>
  )
}

export default function ToolsPage() {
  const [pages, setPages] = useState<PageLink[]>([])
  const [patterns, setPatterns] = useState<string[]>([])
  const [rules, setRules] = useState<string[]>([])
  const [error, setError] = useState('')
  const [tab, setTab] = useState<ToolName>('Frequency count')
  const panel = (title: ToolName) => ({ title, active: tab === title })
  useEffect(() => {
    Promise.all([get<PageLink[]>('/pages'), get<string[]>('/pattern-types'), get<string[]>('/validation-types')])
      .then(([p, t, r]) => { setPages(p); setPatterns(t); setRules(r) }).catch(e => setError(errorMessage(e)))
  }, [])
  const pageOptions = pages.map(p => <option key={p.url} value={p.url}>{p.title}</option>)

  return (
    <>
      {error && <div className="alert alert-danger" role="alert">{error}</div>}
      <div className="card shadow-sm">
        <div className="card-header">
          <nav className="nav nav-tabs card-header-tabs flex-nowrap overflow-x-auto" role="tablist">
            {TOOLS.map(t => (
              <button key={t} type="button" role="tab" id={panelId(t) + '-tab'} aria-controls={panelId(t)} aria-selected={t === tab}
                className={`nav-link text-nowrap ${t === tab ? 'active' : ''}`} onClick={() => setTab(t)}>{t}</button>
            ))}
          </nav>
        </div>
        <div className="card-body">
        <Tool {...panel('Frequency count')} about="How often a word occurs on one crawled page."
          action={v => get<Frequency>('/frequency', v)}
          show={r => <p className="mb-0">“{r.word}” occurs <b>{r.count}</b> time{r.count === 1 ? '' : 's'}.</p>}>
          <input className="form-control" name="word" aria-label="Word" placeholder="Word" required />
          <select className="form-select" name="url" aria-label="Page" required>{pageOptions}</select>
        </Tool>
        <Tool {...panel('Spell check')} about="Edit distance against every crawled word."
          action={v => get<Spelling>('/spell', v)}
          show={r => r.correct ? <p className="mb-0">“{r.word}” is in the vocabulary.</p>
            : <p className="mb-0">{r.suggestions.length ? 'Did you mean: ' + r.suggestions.join(', ') + '?' : 'No similar words.'}</p>}>
          <input className="form-control" name="word" aria-label="Word" placeholder="For example reserch" required />
        </Tool>
        <Tool {...panel('Inverted index')} about="Pages that contain a word, most occurrences first."
          action={v => get<IndexEntry[]>('/index', v)}
          show={r => <Rows rows={r.map(x => [x.title, x.count])} />}>
          <input className="form-control" name="word" aria-label="Word" placeholder="Word" required />
        </Tool>
        <Tool {...panel('Find patterns')} about="Regular expressions over the crawled text."
          action={v => get<Counts>('/patterns', v)} show={r => <Rows rows={Object.entries(r)} />}>
          <select className="form-select" name="type" aria-label="Pattern">{patterns.map(p => <option key={p}>{p}</option>)}</select>
          <select className="form-select" name="url" aria-label="Page"><option value="">All pages</option>{pageOptions}</select>
        </Tool>
        <Tool {...panel('Validate data')} about="Checks a value with a regular expression."
          action={v => post<{ valid: boolean }>('/validate', v)}
          show={r => <span className={`badge ${r.valid ? 'text-bg-success' : 'text-bg-danger'}`}>{r.valid ? 'Valid' : 'Not valid'}</span>}>
          <select className="form-select" name="type" aria-label="Type">{rules.map(r => <option key={r}>{r}</option>)}</select>
          <input className="form-control" name="value" aria-label="Value" placeholder="Value" required />
        </Tool>
        </div>
      </div>
    </>
  )
}
