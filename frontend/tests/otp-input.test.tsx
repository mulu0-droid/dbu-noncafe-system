// MOCK-BACKED (jsdom) tests for the one-time-code input. They do NOT prove delivery or verification against the real backend.
import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it } from 'vitest'
import { enterId, fast, mount } from './helpers'
beforeEach(fast)
describe('one-time code input', () => {
  it('accepts a pasted code containing a space (it used to be cut to 5 digits) and shows the waiting guidance', async () => {
    const u = userEvent.setup(); mount('/identify'); await enterId(u, 'DBU1400001')
    const input = await screen.findByLabelText('Verification code')
    await u.click(input); await u.paste('123 456')
    expect(input).toHaveValue('123456')
    expect(screen.getByRole('button', { name: 'Verify' })).toBeEnabled()
    expect(screen.getByText(/only the newest email works/i)).toBeInTheDocument()
  })
  it('drops letters and never keeps more than six digits', async () => {
    const u = userEvent.setup(); mount('/identify'); await enterId(u, 'DBU1400001')
    const input = await screen.findByLabelText('Verification code')
    await u.click(input); await u.paste('ab12cd345678')
    expect(input).toHaveValue('123456')
  })
})
