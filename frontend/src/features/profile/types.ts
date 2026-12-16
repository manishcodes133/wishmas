/** Shapes returned by the profile APIs. Keep in sync with the backend DTO records. */

/** The complete profile, visible only to its owner. */
export interface Profile {
  userId: string
  firstName?: string
  lastName?: string
  fullName: string
  displayName?: string
  effectiveName: string
  username?: string
  email: string
  emailVerified: boolean
  phoneNumber?: string
  bio?: string
  timeZone: string
  preferredLanguage: string
  hasAvatar: boolean
  avatarVersion?: number
  createdAt: string
  updatedAt: string
}

export interface ProfileInput {
  firstName: string
  lastName: string
  displayName: string
  username: string
  phoneNumber: string
  bio: string
  timeZone: string
  preferredLanguage: string
}
