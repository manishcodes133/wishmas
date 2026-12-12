import { KeyRound, Ticket, UserPlus } from 'lucide-react'
import { createBrowserRouter, type RouteObject } from 'react-router'
import { AdminAnalyticsPage } from '@/features/admin/AdminAnalyticsPage'
import { AdminOverviewPage } from '@/features/admin/AdminOverviewPage'
import { AdminSystemPage } from '@/features/admin/AdminSystemPage'
import { LandingPage } from '@/features/landing/LandingPage'
import { OrganizerDashboardPage } from '@/features/organizer/OrganizerDashboardPage'
import { ParticipantHomePage } from '@/features/participant/ParticipantHomePage'
import { ModulePlaceholderPage } from '@/features/shell/ModulePlaceholderPage'
import { AdminLayout } from '@/layouts/AdminLayout'
import { EventManagementLayout } from '@/layouts/EventManagementLayout'
import {
  adminNav,
  eventManagementNav,
  organizerNav,
  participantNav,
  type NavItem,
  type NavSection,
} from '@/layouts/navigation'
import { OrganizerLayout } from '@/layouts/OrganizerLayout'
import { ParticipantLayout } from '@/layouts/ParticipantLayout'
import { PublicLayout } from '@/layouts/PublicLayout'
import { ComingSoonPage } from './ComingSoonPage'
import { NotFoundPage } from './NotFoundPage'
import { RouteErrorPage } from './RouteErrorPage'

/**
 * Child routes for every nav destination of an area that has no real page yet. As modules are
 * built, add their real route to `implemented` and the placeholder disappears automatically.
 */
function placeholderRoutes(sections: NavSection[], base: string, implemented: string[]): RouteObject[] {
  return sections
    .flatMap((section) => section.items)
    .filter((item) => item.to !== base && !implemented.includes(item.to))
    .map((item: NavItem) => ({
      path: item.to.slice(base.length + 1),
      element: <ModulePlaceholderPage title={item.label} description={item.description} icon={item.icon} />,
    }))
}

export const routes: RouteObject[] = [
  {
    errorElement: <RouteErrorPage />,
    children: [
      {
        element: <PublicLayout />,
        children: [
          { index: true, element: <LandingPage /> },
          {
            path: 'design-system',
            lazy: async () => {
              const { DesignSystemPage } = await import('@/features/design-system/DesignSystemPage')
              return { Component: DesignSystemPage }
            },
          },
          {
            path: 'login',
            element: <ComingSoonPage title="Sign in" icon={KeyRound} description="Accounts are coming soon. You’ll be able to sign in here to see your events and Secret Santa." />,
          },
          {
            path: 'signup',
            element: <ComingSoonPage title="Create your account" icon={UserPlus} description="Sign-up is coming soon. Once it’s ready you’ll create an account here and set up your first event." />,
          },
          {
            path: 'join',
            element: <ComingSoonPage title="Join an event" icon={Ticket} description="Have an invitation? Joining with an invitation link arrives together with accounts." />,
          },
          { path: '*', element: <NotFoundPage /> },
        ],
      },
      {
        path: 'app',
        element: <ParticipantLayout />,
        children: [{ index: true, element: <ParticipantHomePage /> }, ...placeholderRoutes(participantNav, '/app', [])],
      },
      {
        path: 'organizer',
        element: <OrganizerLayout />,
        children: [
          { index: true, element: <OrganizerDashboardPage /> },
          ...placeholderRoutes(organizerNav, '/organizer', []),
          {
            path: 'events/:eventId',
            element: <EventManagementLayout />,
            children: eventManagementNav.map((item) =>
              item.to
                ? { path: item.to, element: <ModulePlaceholderPage nested title={item.label} description={item.description} icon={item.icon} /> }
                : { index: true, element: <ModulePlaceholderPage nested title={item.label} description={item.description} icon={item.icon} /> },
            ),
          },
        ],
      },
      {
        path: 'admin',
        element: <AdminLayout />,
        children: [
          { index: true, element: <AdminOverviewPage /> },
          { path: 'analytics', element: <AdminAnalyticsPage /> },
          { path: 'system', element: <AdminSystemPage /> },
          ...placeholderRoutes(adminNav, '/admin', ['/admin/analytics', '/admin/system']),
        ],
      },
    ],
  },
]

export function createAppRouter() {
  return createBrowserRouter(routes)
}
