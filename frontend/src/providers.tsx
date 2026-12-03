import { ReactNode, useState } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { Toaster } from 'react-hot-toast'
import { AuthProvider } from './auth/AuthContext'
import { I18nProvider } from './i18n'
// Everything except the Router (AuthProvider needs it). Shared by main.tsx and the tests so both exercise the same tree.
export default function Providers({ children }: { children: ReactNode }) {
  const [qc] = useState(() => new QueryClient({ defaultOptions: { queries: { retry: 1, refetchOnWindowFocus: false } } }))
  return <I18nProvider><QueryClientProvider client={qc}><AuthProvider>{children}<Toaster position="bottom-center" /></AuthProvider></QueryClientProvider></I18nProvider>
}
