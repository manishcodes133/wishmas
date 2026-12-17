import { useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { onSessionEvent, refreshSession, setAccessToken } from '@/services/session'
import * as authApi from './api'
import { AuthContext, type AuthContextValue } from './authContext'
import type { UserProfile } from './types'

type State = Pick<AuthContextValue, 'status' | 'user' | 'signedOutReason'>

const LOADING: State = { status: 'loading', user: null, signedOutReason: null }

/**
 * Owns the authentication state of the SPA.
 *
 * On load there is no access token (it is memory-only), so the provider asks the backend to
 * exchange the HttpOnly refresh cookie for one. If that works the user is signed in; if not they
 * are a guest. Later, an expired session (refresh refused mid-use) flips the state to
 * unauthenticated, and route guards redirect to the login page.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const [state, setState] = useState<State>(LOADING)

  useEffect(() => {
    let active = true
    refreshSession()
      .then((session) => {
        if (active) setState({ status: 'authenticated', user: session.user, signedOutReason: null })
      })
      .catch(() => {
        if (active) setState({ status: 'unauthenticated', user: null, signedOutReason: null })
      })

    const unsubscribe = onSessionEvent((event) => {
      if (!active) return
      if (event.type === 'refreshed') {
        setState({ status: 'authenticated', user: event.session.user, signedOutReason: null })
      } else {
        // Cached server data belongs to the previous session; never show it to the next one.
        queryClient.clear()
        setState({ status: 'unauthenticated', user: null, signedOutReason: 'expired' })
      }
    })
    return () => {
      active = false
      unsubscribe()
    }
  }, [queryClient])

  const signIn = useCallback(async (email: string, password: string) => {
    const session = await authApi.login(email, password)
    setAccessToken(session.accessToken)
    setState({ status: 'authenticated', user: session.user, signedOutReason: null })
    return session.user
  }, [])

  const signInWithGoogle = useCallback(async (credential: string) => {
    const session = await authApi.loginWithGoogle(credential)
    setAccessToken(session.accessToken)
    setState({ status: 'authenticated', user: session.user, signedOutReason: null })
    return session.user
  }, [])

  const signOut = useCallback(async () => {
    try {
      await authApi.logout() // revokes the refresh session server-side and clears the cookie
    } catch {
      // Even if the call fails (offline), end the local session.
    }
    setAccessToken(null)
    queryClient.clear()
    setState({ status: 'unauthenticated', user: null, signedOutReason: null })
  }, [queryClient])

  const updateUser = useCallback((user: UserProfile) => {
    setState((current) => (current.status === 'authenticated' ? { ...current, user } : current))
  }, [])

  const value = useMemo<AuthContextValue>(() => ({ ...state, signIn, signInWithGoogle, signOut, updateUser }), [state, signIn, signInWithGoogle, signOut, updateUser])
  return <AuthContext value={value}>{children}</AuthContext>
}
