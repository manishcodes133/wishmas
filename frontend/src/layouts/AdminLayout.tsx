import { useAuth } from '@/features/auth/authContext'
import { AppShell } from './AppShell'
import { adminNav } from './navigation'

/**
 * Layout for platform staff. Moderators see only the moderation, analytics and system pages;
 * the backend checks the platform role on every request regardless of what is shown here.
 */
export function AdminLayout() {
  const { user } = useAuth()
  const admin = user?.role === 'PLATFORM_ADMIN'
  const sections = adminNav
    .map((section) => ({ ...section, items: section.items.filter((item) => admin || !item.adminOnly) }))
    .filter((section) => section.items.length > 0)
  return <AppShell areaLabel="Admin" homeTo="/admin" sections={sections} />
}
