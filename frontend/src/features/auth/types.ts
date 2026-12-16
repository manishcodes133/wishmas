/** Shapes returned by the auth and users APIs. Keep in sync with the backend DTO records. */

/** Platform roles are separate from organization roles (OWNER / ADMIN / MEMBER). */
export type PlatformRole = 'USER' | 'PLATFORM_MODERATOR' | 'PLATFORM_ADMIN'

export function isPlatformStaff(role: PlatformRole | undefined): boolean {
  return role === 'PLATFORM_MODERATOR' || role === 'PLATFORM_ADMIN'
}

export interface UserPreferences {
  timeZone: string
  emailNotifications: boolean
  reminderEmails: boolean
}

/** The signed-in user's own profile. Never contains a password hash or any token. */
export interface UserProfile {
  id: string
  email: string
  fullName: string
  displayName?: string
  effectiveName: string
  emailVerified: boolean
  role: PlatformRole
  hasAvatar: boolean
  avatarVersion?: number
  preferences: UserPreferences
  createdAt: string
}

/** Login / refresh response. The refresh token is NOT here: it lives in an HttpOnly cookie. */
export interface AuthSession {
  accessToken: string
  tokenType: 'Bearer'
  expiresIn: number
  user: UserProfile
}

export interface MessageResponse {
  message: string
}
