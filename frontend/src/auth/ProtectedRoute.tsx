import { Navigate, Outlet } from 'react-router-dom'
import { useAuth } from './useAuth'
import { useI18n } from '../i18n'
import type { Role } from '../types'
// UI gating only. The Spring Boot backend MUST enforce authorization on every endpoint.
export default function ProtectedRoute({ roles, to }: { roles: Role[]; to: string }) {
  const { user, loading } = useAuth(); const { t } = useI18n()
  if (loading) return <p className="p-10 text-muted" role="status">{t('common.loading')}</p>
  return user && roles.includes(user.role) ? <Outlet /> : <Navigate to={to} replace />
}
