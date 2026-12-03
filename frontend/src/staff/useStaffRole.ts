import { useOutletContext } from 'react-router-dom'
import type { StaffMe, StaffRole } from './types'
/** The signed-in staff member is passed down by the layout (see StaffApp). */
export const useStaffRole = (): StaffRole | undefined => useOutletContext<StaffMe | undefined>()?.role
