export type NotificationCategory =
  | 'ACCOUNT'
  | 'INVITATIONS'
  | 'REGISTRATION'
  | 'REMINDERS'
  | 'MATCHING'
  | 'CHAT'
  | 'GIFTS'
  | 'ANNOUNCEMENTS'
  | 'EVENT_UPDATES'
  | 'ACTIVITIES'

export type ReminderFrequency = 'NORMAL' | 'MINIMAL' | 'OFF'

export interface AppNotification {
  id: string
  type: string
  category: NotificationCategory
  title: string
  body: string
  /** App-relative path, or null. */
  link: string | null
  eventId: string | null
  read: boolean
  createdAt: string
}

export interface CategoryPreference {
  category: NotificationCategory
  label: string
  email: boolean
  inApp: boolean
  mandatory: boolean
}

export interface NotificationPreferences {
  emailEnabled: boolean
  inAppEnabled: boolean
  reminderFrequency: ReminderFrequency
  categories: CategoryPreference[]
}

export interface PreferencesUpdate {
  emailEnabled: boolean
  inAppEnabled: boolean
  reminderFrequency: ReminderFrequency
  categories: { category: NotificationCategory; email: boolean; inApp: boolean }[]
}
