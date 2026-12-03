// MOCK-BACKED (jsdom) tests for My application / Notifications. They prove the new pages' empty/loaded states and routing,
// NOT the real backend. NOT YET EXECUTED by the author.
import { act, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it } from 'vitest'
import { fast, login, mount } from './helpers'
beforeEach(fast)
const go = async (p: string) => act(async () => { window.history.pushState({}, '', p); window.dispatchEvent(new PopStateEvent('popstate')) })
describe('My application and Notifications', () => {
  it('shows an empty state and a link to check eligibility before any application exists', async () => {
    const u = userEvent.setup(); mount('/identify'); await login(u); await screen.findByRole('heading', { name: 'Eligibility check' })
    await go('/my-application')
    expect(await screen.findByText('You have not submitted an application yet.')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Check eligibility' })).toHaveAttribute('href', '/eligibility')
  })
  it('shows an empty notification list before any application exists', async () => {
    const u = userEvent.setup(); mount('/identify'); await login(u); await screen.findByRole('heading', { name: 'Eligibility check' })
    await go('/notifications')
    expect(await screen.findByText('No notifications yet.')).toBeInTheDocument()
  })
  it('signed-out visitors cannot open My application (protected route)', async () => {
    mount('/my-application')
    expect(await screen.findByRole('heading', { name: 'Verify your identity' })).toBeInTheDocument()
  })
})
