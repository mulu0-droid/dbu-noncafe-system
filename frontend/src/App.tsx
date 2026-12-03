import { lazy, Suspense } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import ProtectedRoute from './auth/ProtectedRoute'
import StudentLayout from './layouts/StudentLayout'
import { useI18n } from './i18n'
const Landing = lazy(() => import('./pages/Landing'))
const Identify = lazy(() => import('./pages/student/Identify'))
const Otp = lazy(() => import('./pages/student/Otp'))
const Dashboard = lazy(() => import('./pages/student/Dashboard'))
const Eligibility = lazy(() => import('./pages/student/Eligibility'))
const Apply = lazy(() => import('./pages/student/Apply'))
const StaffApp = lazy(() => import('./staff/StaffApp'))
const MyApplication = lazy(() => import('./pages/student/MyApplication'))
const Notifications = lazy(() => import('./pages/student/Notifications'))
export default function App() {
  const { t } = useI18n()
  return <Suspense fallback={<p className="p-6 text-muted" role="status">{t('common.loading')}</p>}><Routes>
    <Route path="/" element={<Landing />} /><Route path="/identify" element={<Identify />} /><Route path="/verify" element={<Otp />} />
    <Route element={<ProtectedRoute roles={['STUDENT']} to="/identify" />}><Route element={<StudentLayout />}>
      <Route path="/dashboard" element={<Dashboard />} /><Route path="/eligibility" element={<Eligibility />} /><Route path="/apply" element={<Apply />} />
      <Route path="/my-application" element={<MyApplication />} /><Route path="/notifications" element={<Notifications />} /></Route></Route>
    <Route path="/staff/*" element={<StaffApp />} />
    <Route path="*" element={<Navigate to="/" replace />} /></Routes></Suspense>
}
