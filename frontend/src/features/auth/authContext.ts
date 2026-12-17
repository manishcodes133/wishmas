import { createContext, useContext } from 'react'
import type { UserProfile } from './types'

export type AuthStatus = 'loading' | 'authenticated' | 'unauthenticated'

export interface AuthContextValue {
  status: AuthStatus
  /** The signed-in user; null unless `status === 'authenticated'`. */
  user: UserProfile | null
  /** Why the user is signed out, so the login page can explain it. */
  signedOutReason: 'expired' | null
  signIn: (email: string, password: string) => Promise<UserProfile>
  /** Signs in with the ID token Google Identity Services returned. */
  signInWithGoogle: (credential: string) => Promise<UserProfile>
  signOut: () => Promise<void>
  /** Replace the cached profile after an edit (the server's response is the source of truth). */
  updateUser: (user: UserProfile) => void
}

export const AuthContext = createContext<AuthContextValue | null>(null)

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext)
  if (!value) throw new Error('useAuth must be used inside <AuthProvider>')
  return value
}

/** For routes behind RequireAuth, where a user is guaranteed. */
export function useCurrentUser(): UserProfile {
  const { user } = useAuth()
  if (!user) throw new Error('useCurrentUser must be used inside <RequireAuth>')
  return user
}
