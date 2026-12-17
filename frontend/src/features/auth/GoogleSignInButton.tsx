import { useQuery } from '@tanstack/react-query'
import { useEffect, useRef, useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { fetchAuthConfig } from './api'
import { useAuth } from './authContext'
import { describeAuthError } from './errors'

/** Minimal typing of the Google Identity Services API that this component uses. */
interface GoogleIdentityServices {
  accounts: {
    id: {
      initialize: (options: { client_id: string; callback: (response: { credential: string }) => void; ux_mode?: 'popup' }) => void
      renderButton: (parent: HTMLElement, options: Record<string, string | number>) => void
    }
  }
}

declare global {
  interface Window {
    google?: GoogleIdentityServices
  }
}

const GIS_SCRIPT = 'https://accounts.google.com/gsi/client'
let gisLoading: Promise<GoogleIdentityServices> | null = null

function loadGoogleIdentityServices(): Promise<GoogleIdentityServices> {
  if (window.google?.accounts?.id) return Promise.resolve(window.google)
  gisLoading ??= new Promise<GoogleIdentityServices>((resolve, reject) => {
    const script = document.createElement('script')
    script.src = GIS_SCRIPT
    script.async = true
    script.onload = () => (window.google?.accounts?.id ? resolve(window.google) : reject(new Error('Google sign-in unavailable')))
    script.onerror = () => {
      gisLoading = null
      reject(new Error('Google sign-in unavailable'))
    }
    document.head.appendChild(script)
  })
  return gisLoading
}

/**
 * "Continue with Google". Renders nothing unless the server has a Google client ID configured and
 * Google's script loads. On success the auth state flips to authenticated and the page redirects.
 */
export function GoogleSignInButton() {
  const { signInWithGoogle } = useAuth()
  const config = useQuery({ queryKey: ['auth-config'], queryFn: fetchAuthConfig, staleTime: Infinity, retry: false })
  const clientId = config.data?.googleClientId ?? null
  const container = useRef<HTMLDivElement>(null)
  const [unavailable, setUnavailable] = useState(false)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<unknown>(null)

  useEffect(() => {
    if (!clientId) return
    let cancelled = false
    loadGoogleIdentityServices()
      .then((google) => {
        const parent = container.current
        if (cancelled || !parent) return
        google.accounts.id.initialize({
          client_id: clientId,
          ux_mode: 'popup',
          callback: async ({ credential }) => {
            setError(null)
            setPending(true)
            try {
              await signInWithGoogle(credential)
            } catch (failure) {
              setError(failure)
            } finally {
              setPending(false)
            }
          },
        })
        google.accounts.id.renderButton(parent, {
          type: 'standard',
          theme: 'outline',
          size: 'large',
          text: 'continue_with',
          shape: 'pill',
          logo_alignment: 'center',
          width: Math.min(400, Math.max(200, parent.offsetWidth || 320)),
        })
      })
      .catch(() => {
        if (!cancelled) setUnavailable(true)
      })
    return () => {
      cancelled = true
    }
  }, [clientId, signInWithGoogle])

  if (!clientId || unavailable) return null

  return (
    <div className="mb-5 flex flex-col gap-3">
      {error != null && (
        <Alert tone="danger" title="Google sign-in didn’t work">
          {describeAuthError(error)}
        </Alert>
      )}
      <div ref={container} className="flex min-h-11 justify-center" aria-busy={pending} />
      <p className="text-center text-caption text-ink-muted">
        {pending ? 'Signing you in…' : 'By continuing with Google, you accept the Wishmas terms of use.'}
      </p>
      <div className="flex items-center gap-3 text-body-sm text-ink-muted" aria-hidden="true">
        <span className="h-px flex-1 bg-border" />
        or
        <span className="h-px flex-1 bg-border" />
      </div>
    </div>
  )
}
