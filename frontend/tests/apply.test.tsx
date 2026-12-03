// MOCK-BACKED (jsdom). Backend re-validation is simulated by api/mock.ts, not the real Spring Boot service.
import { screen, within, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it } from 'vitest'
import { fast, login, mount, path, readyReadTerms } from './helpers'
const pdf = () => new File(['%PDF-1.4 sample'], 'letter.pdf', { type: 'application/pdf' })
async function openForm(u: ReturnType<typeof userEvent.setup>, id = 'DBU1400001') {
  mount('/identify'); await login(u, id); await u.click(await screen.findByRole('link', { name: 'Continue to application' })); await screen.findByRole('heading', { name: 'Non-cafe application' }) }
async function fill(u: ReturnType<typeof userEvent.setup>, o: { net?: string; phone?: string; cbe?: string; file?: boolean } = {}) {
  const { net = 'Ethio telecom', phone = '0911223344', cbe = '1000123456789', file = true } = o
  await u.click(screen.getByRole('radio', { name: new RegExp(net) })); await u.type(screen.getByLabelText(/^Phone number/), phone); await u.type(screen.getByLabelText(/CBE account number/), cbe)
  if (file) await u.upload(document.getElementById('docs') as HTMLInputElement, pdf()) }
beforeEach(fast)
describe('application form', () => {
  it('official name, ID, department are read-only (no inputs) and CBE is the only bank field', async () => {
    const u = userEvent.setup(); await openForm(u)
    expect(screen.getAllByText('Sample Student').length).toBeGreaterThan(0); expect(screen.getByText('DBU1400001')).toBeInTheDocument()
    for (const v of ['Sample Student', 'DBU1400001', 'Computer Science']) expect(screen.queryByDisplayValue(v)).toBeNull()
    expect(screen.queryByLabelText(/bank name|account holder/i)).toBeNull() })
  it('T16 missing required fields keep Review disabled; missing document is flagged', async () => {
    const u = userEvent.setup(); await openForm(u); const review = screen.getByRole('button', { name: 'Review application' }); expect(review).toBeDisabled()
    await fill(u, { file: false }); await waitFor(() => expect(review).toBeEnabled()); await u.click(review); expect(await screen.findByText('Add at least one document.')).toBeInTheDocument() })
  it('T17 invalid CBE numbers are rejected with specific messages', async () => {
    const u = userEvent.setup(); await openForm(u); const f = screen.getByLabelText(/CBE account number/)
    const cases: [string, RegExp][] = [['12345', /exactly 13 digits/], ['2000123456789', /must start with 1000/], ['1000abc456789', /Use digits only: no letters/]]
    for (const [v, re] of cases) { await u.clear(f); await u.type(f, v); expect(await screen.findByText(re)).toBeInTheDocument() } })
  it('T18 phone must match the selected network prefix', async () => {
    const u = userEvent.setup(); await openForm(u); await u.click(screen.getByRole('radio', { name: /Safaricom/ })); await u.type(screen.getByLabelText(/^Phone number/), '0911223344')
    expect(await screen.findByText(/Safaricom Ethiopia numbers must start with 07/)).toBeInTheDocument() })
  it('T19 Terms: checkbox is NOT preselected, Accept disabled until the student ticks it, Submit disabled until accepted', async () => {
    const u = userEvent.setup(); await openForm(u); await fill(u); await u.click(screen.getByRole('button', { name: 'Review application' }))
    const submit = await screen.findByRole('button', { name: 'Submit Application' }); expect(submit).toBeDisabled()
    await u.click(await readyReadTerms()); const dlg = await screen.findByRole('dialog')
    const box = within(dlg).getByRole('checkbox'); expect(box).not.toBeChecked(); expect(within(dlg).getByRole('button', { name: 'Accept and Continue' })).toBeDisabled()
    expect(submit).toBeDisabled(); await u.click(box); await u.click(within(dlg).getByRole('button', { name: 'Accept and Continue' }))
    await waitFor(() => expect(screen.getByRole('button', { name: 'Submit Application' })).toBeEnabled()); expect(screen.getByText(/Accepted \(version sample-1\)/)).toBeInTheDocument() })
  it('T15/T20 successful submission shows a reference, bank result, and masks the account number on review', async () => {
    const u = userEvent.setup(); await openForm(u); await fill(u); await u.click(screen.getByRole('button', { name: 'Review application' }))
    expect(await screen.findByText('•••• 6789')).toBeInTheDocument(); expect(screen.queryByText('1000123456789')).toBeNull()
    await u.click(await readyReadTerms()); const dlg = await screen.findByRole('dialog'); await u.click(within(dlg).getByRole('checkbox')); await u.click(within(dlg).getByRole('button', { name: 'Accept and Continue' }))
    await u.click(await screen.findByRole('button', { name: 'Submit Application' })); expect(await screen.findByRole('heading', { name: 'Application submitted' })).toBeInTheDocument()
    expect(screen.getByText(/NC-2026-\d{4}/)).toBeInTheDocument(); expect(screen.getByText(/Finance will verify your account/)).toBeInTheDocument() })
  it('T14 duplicate: after a successful submit, eligibility now says "already applied" (cache invalidated)', async () => {
    const u = userEvent.setup(); await openForm(u); await fill(u); await u.click(screen.getByRole('button', { name: 'Review application' }))
    await u.click(await readyReadTerms()); const dlg = await screen.findByRole('dialog'); await u.click(within(dlg).getByRole('checkbox')); await u.click(within(dlg).getByRole('button', { name: 'Accept and Continue' }))
    await u.click(await screen.findByRole('button', { name: 'Submit Application' })); await screen.findByRole('heading', { name: 'Application submitted' })
    await u.click(screen.getAllByRole('link', { name: 'Eligibility' })[0]); expect(await screen.findByRole('heading', { name: 'You already applied' })).toBeInTheDocument() })
  it('direct visit to /apply for an ineligible student shows the blocked state, never the form', async () => {
    const u = userEvent.setup(); mount('/identify'); await login(u, 'DBU1400003'); await screen.findByRole('heading', { name: 'Registration is closed' })
    await u.click(screen.getAllByRole('link', { name: 'Apply' })[0]); expect(await screen.findByRole('heading', { name: 'Registration is closed' })).toBeInTheDocument(); expect(screen.queryByLabelText(/CBE account/)).toBeNull(); expect(path()).toBe('/apply') })
  it('My application page shows the empty state when the student has not applied', async () => {
    const u = userEvent.setup()
    mount('/identify')
    await login(u)
    await u.click((await screen.findAllByRole('link', { name: 'My application' }))[0])

    expect(await screen.findByRole('heading', { name: 'My application' })).toBeInTheDocument()
    expect(await screen.findByText('You have not submitted an application yet.')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Check eligibility' })).toBeInTheDocument()
  })
})