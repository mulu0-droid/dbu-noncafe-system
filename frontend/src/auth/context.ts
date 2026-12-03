import { createContext } from 'react'
import type { Student } from '../types'
export interface Ctx { user: Student | null; loading: boolean; expired: boolean; clearExpired: () => void; setUser: (u: Student | null) => void; logout: () => Promise<void> }
export const C = createContext<Ctx>(null!)
