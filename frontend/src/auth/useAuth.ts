import { useContext } from 'react'
import { C } from './context'
export const useAuth = () => useContext(C)
