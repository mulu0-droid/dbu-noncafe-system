import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it } from 'vitest'
import { en } from '../src/i18n/en'
import { am } from '../src/i18n/am'
import { fast, login, mount, readyReadTerms } from './helpers'
beforeEach(fast)
const ph = (s: string) => [...s.matchAll(/\{(\w+)\}/g)].map(m => m[1]).sort().join(',')
describe('translations (T28/T29)', () => {
  it('every English key has a non-empty Amharic text with the same placeholders', () => {
    for (const k of Object.keys(en) as (keyof typeof en)[]) { expect(am[k], k).toBeTruthy(); expect(ph(am[k]), `placeholders of ${k}`).toBe(ph(en[k])) }
    expect(Object.keys(am).length).toBe(Object.keys(en).length) })
  it('no Latin-only leftovers in Amharic except brand/format tokens', () => {
    const allowed = new Set(['lang.en', 'logo.alt']); const bad = (Object.keys(am) as (keyof typeof am)[]).filter(k => !allowed.has(k) && !/[\u1200-\u137F]/.test(am[k])); expect(bad).toEqual([]) })
  it('language switch works on the landing page, sets <html lang>, and survives a refresh', async () => {
    const u = userEvent.setup(); const r = mount('/'); expect(await screen.findByRole('heading', { name: /Register as a non-cafe student/ })).toBeInTheDocument()
    await u.click(screen.getByRole('button', { name: 'አማርኛ' })); expect(await screen.findByRole('heading', { name: am['landing.title'] })).toBeInTheDocument()
    expect(document.documentElement.lang).toBe('am'); expect(localStorage.getItem('dbu:lang')).toBe('am'); r.unmount()
    mount('/'); expect(await screen.findByRole('heading', { name: am['landing.title'] })).toBeInTheDocument() })
  it('switching language keeps data identifiers untouched and translates the whole signed-in flow', async () => {
    const u = userEvent.setup(); mount('/identify'); await u.click(await screen.findByRole('button', { name: 'አማርኛ' }))
    await u.type(screen.getByLabelText(am['identify.idLabel']), 'DBU1400001'); await u.click(screen.getByRole('button', { name: am['identify.continue'] }))
    await u.type(await screen.findByLabelText(am['otp.label']), '123456'); await u.click(screen.getByRole('button', { name: am['otp.verify'] }))
    expect(await screen.findByRole('heading', { name: am['elig.title'] })).toBeInTheDocument()
    await u.click(screen.getByRole('link', { name: am['elig.continue'] })); expect(await screen.findByRole('heading', { name: am['apply.title'] })).toBeInTheDocument()
    expect(screen.getByText('DBU1400001')).toBeInTheDocument(); expect(screen.getAllByText('Sample Student').length).toBeGreaterThan(0); expect(screen.getByLabelText(am['apply.cbe'])).toBeInTheDocument()
    await u.type(screen.getByLabelText(am['apply.cbe']), '123'); expect(await screen.findByText(am['val.cbe.length'])).toBeInTheDocument() // validation message translated live
    await u.click(screen.getByRole('button', { name: 'English' })); expect(await screen.findByText(en['val.cbe.length'])).toBeInTheDocument() })
  it('Terms: complete English and Amharic versions, switchable while reading, checkbox never preselected', async () => {
    const u = userEvent.setup(); mount('/identify'); await login(u); await u.click(await screen.findByRole('link', { name: 'Continue to application' }))
    await u.click(await screen.findByLabelText(/Ethio telecom/)); await u.type(screen.getByLabelText(/^Phone number/), '0911223344'); await u.type(screen.getByLabelText(/CBE account number/), '1000123456789')
    await u.upload(document.getElementById('docs') as HTMLInputElement, new File(['x'], 'a.pdf', { type: 'application/pdf' })); await u.click(await screen.findByRole('button', { name: 'Review application' }))
    await u.click(await readyReadTerms()); const dlg = await screen.findByRole('dialog')
    expect(within(dlg).getByText('1. Purpose')).toBeInTheDocument(); expect(within(dlg).getAllByRole('heading', { level: 3 }).length).toBe(9)
    await u.click(within(dlg).getByRole('button', { name: 'አማርኛ' })); expect(await within(dlg).findByText('1. ዓላማ')).toBeInTheDocument(); expect(within(dlg).getAllByRole('heading', { level: 3 }).length).toBe(9)
    expect(within(dlg).getByRole('checkbox')).not.toBeChecked(); expect(within(dlg).getByText(am['terms.version'].replace('{v}', 'sample-1'))).toBeInTheDocument() })
})
