import type { TermsSection } from './types'
// Editor format for Terms: a line starting with "# " begins a new section (its heading); every other non-empty line is a paragraph.
export function parseSections(text: string): TermsSection[] {
  const out: TermsSection[] = []; let cur: TermsSection | null = null
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.trim(); if (!line) continue
    if (line.startsWith('# ')) { cur = { heading: line.slice(2).trim(), paragraphs: [] }; out.push(cur); continue }
    if (!cur) { cur = { paragraphs: [] }; out.push(cur) }
    cur.paragraphs.push(line)
  }
  return out.filter(s => s.paragraphs.length > 0 || s.heading)
}
export const fmt = (iso?: string | null) => iso ? new Date(iso).toLocaleString('en-GB') : '-'
