import { Search } from 'lucide-react'
import { useEffect, useState } from 'react'
import { SelectField } from '@/components/forms/SelectField'
import { TextField } from '@/components/forms/TextField'

/** Search box (debounced) and up to two filters, in one row above a list. */
export function ListToolbar({
  searchLabel,
  onSearch,
  filters,
}: {
  searchLabel: string
  onSearch: (q: string) => void
  filters: { label: string; value: string; options: { value: string; label: string }[]; onChange: (v: string) => void }[]
}) {
  const [text, setText] = useState('')
  useEffect(() => {
    const id = window.setTimeout(() => onSearch(text.trim()), 300)
    return () => window.clearTimeout(id)
  }, [text, onSearch])
  return (
    <div className="mb-4 grid gap-3 sm:grid-cols-[minmax(0,2fr)_repeat(2,minmax(0,1fr))]">
      <TextField
        label={searchLabel}
        hideLabel
        placeholder={searchLabel}
        value={text}
        onChange={(e) => setText(e.target.value)}
        leading={<Search aria-hidden="true" />}
      />
      {filters.map((f) => (
        <SelectField key={f.label} label={f.label} hideLabel value={f.value} options={f.options} onChange={(e) => f.onChange(e.target.value)} />
      ))}
    </div>
  )
}
