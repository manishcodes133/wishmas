import { createBrowserRouter, Navigate, type RouteObject } from 'react-router'
import { ForgotPasswordPage } from '@/features/auth/ForgotPasswordPage'
import { LoginPage } from '@/features/auth/LoginPage'
import { RegisterPage } from '@/features/auth/RegisterPage'
import { RequireAuth } from '@/features/auth/RequireAuth'
import { ResetPasswordPage } from '@/features/auth/ResetPasswordPage'
import { VerifyEmailPage } from '@/features/auth/VerifyEmailPage'
import { CreateEventPage } from '@/features/events/CreateEventPage'
import { EventDashboardPage } from '@/features/events/EventDashboardPage'
import { EventFrame } from '@/features/events/EventFrame'
import { EventOverviewPage } from '@/features/events/EventOverviewPage'
import { EventSettingsPage } from '@/features/events/EventSettingsPage'
import { OrganizationEventsPage } from '@/features/events/OrganizationEventsPage'
import { JoinEventPage } from '@/features/participants/JoinEventPage'
import { JoinWithLinkPage } from '@/features/participants/JoinWithLinkPage'
import { MyEventsPage } from '@/features/participants/MyEventsPage'
import { ParticipantsPage } from '@/features/participants/ParticipantsPage'
import { WishlistPage } from '@/features/wishlists/WishlistPage'
import { MatchingPage } from '@/features/matching/MatchingPage'
import { MySantaPage } from '@/features/matching/MySantaPage'
import { ChatPage } from '@/features/chat/ChatPage'
import { GiftPage } from '@/features/gifts/GiftPage'
import { WallPage } from '@/features/wall/WallPage'
import { CardsPage } from '@/features/cards/CardsPage'
import { RevealPage } from '@/features/reveal/RevealPage'
import { DailyChallengePage } from '@/features/games/DailyChallengePage'
import { EmojiPage } from '@/features/games/EmojiPage'
import { GamesPage } from '@/features/games/GamesPage'
import { SpinWheelPage } from '@/features/games/SpinWheelPage'
import { TriviaPage } from '@/features/games/TriviaPage'
import { NotificationSettingsPage } from '@/features/notifications/NotificationSettingsPage'
import { NotificationsPage } from '@/features/notifications/NotificationsPage'
import { InvitationPage } from '@/features/invitations/InvitationPage'
import { InvitationsPage } from '@/features/invitations/InvitationsPage'
import { CreateOrganizationPage } from '@/features/organizations/CreateOrganizationPage'
import { MembersPage } from '@/features/organizations/MembersPage'
import { OrganizationFrame } from '@/features/organizations/OrganizationFrame'
import { OrganizationOverviewPage } from '@/features/organizations/OrganizationOverviewPage'
import { OrganizationSettingsPage } from '@/features/organizations/OrganizationSettingsPage'
import { OrganizationsPage } from '@/features/organizations/OrganizationsPage'
import { EditProfilePage } from '@/features/profile/EditProfilePage'
import { ProfileOverviewPage } from '@/features/profile/ProfileOverviewPage'
import { ProfilePage } from '@/features/profile/ProfilePage'
import { OrganizationAnalyticsPage } from '@/features/organizations/OrganizationAnalyticsPage'
import { LandingPage } from '@/features/landing/LandingPage'
import { EventShortcutPage } from '@/features/participant/EventShortcutPage'
import { ParticipantHomePage } from '@/features/participant/ParticipantHomePage'
import { AdminLayout } from '@/layouts/AdminLayout'
import { ParticipantLayout } from '@/layouts/ParticipantLayout'
import { PublicLayout } from '@/layouts/PublicLayout'
import { LegacyOrganizerEventRedirect } from './LegacyOrganizerEventRedirect'
import { NotFoundPage } from './NotFoundPage'
import { RouteErrorPage } from './RouteErrorPage'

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
          { path: 'login', element: <LoginPage /> },
          { path: 'signup', element: <RegisterPage /> },
          { path: 'verify-email', element: <VerifyEmailPage /> },
          { path: 'forgot-password', element: <ForgotPasswordPage /> },
          { path: 'reset-password', element: <ResetPasswordPage /> },
          { path: 'invitations/:token', element: <InvitationPage /> },
          { path: 'join', element: <JoinWithLinkPage /> },
          { path: '*', element: <NotFoundPage /> },
        ],
      },
      {
        path: 'app',
        element: <RequireAuth />,
        children: [
          {
            element: <ParticipantLayout />,
            children: [
              { index: true, element: <ParticipantHomePage /> },
              { path: 'settings', element: <ProfilePage /> },
              { path: 'profile', element: <ProfileOverviewPage /> },
              { path: 'profile/edit', element: <EditProfilePage /> },
              { path: 'organizations', element: <OrganizationsPage /> },
              { path: 'organizations/create', element: <CreateOrganizationPage /> },
              { path: 'organizations/:organizationId/events/create', element: <CreateEventPage /> },
              {
                path: 'organizations/:organizationId',
                element: <OrganizationFrame />,
                children: [
                  { index: true, element: <OrganizationOverviewPage /> },
                  { path: 'members', element: <MembersPage /> },
                  { path: 'events', element: <OrganizationEventsPage /> },
                  { path: 'invitations', element: <InvitationsPage /> },
                  { path: 'settings', element: <OrganizationSettingsPage /> },
                  { path: 'analytics', element: <OrganizationAnalyticsPage /> },
                ],
              },
              { path: 'events', element: <MyEventsPage /> },
              {
                path: 'events/:eventId',
                element: <EventFrame />,
                children: [
                  { index: true, element: <EventOverviewPage /> },
                  { path: 'dashboard', element: <EventDashboardPage /> },
                  { path: 'settings', element: <EventSettingsPage /> },
                  { path: 'participants', element: <ParticipantsPage /> },
                  { path: 'join', element: <JoinEventPage /> },
                  { path: 'wishlist', element: <WishlistPage /> },
                  { path: 'matching', element: <MatchingPage /> },
                  { path: 'my-santa', element: <MySantaPage /> },
                  { path: 'chat', element: <ChatPage /> },
                  { path: 'gift', element: <GiftPage /> },
                  { path: 'wall', element: <WallPage /> },
                  { path: 'games', element: <GamesPage /> },
                  { path: 'games/trivia', element: <TriviaPage /> },
                  { path: 'games/emoji', element: <EmojiPage /> },
                  { path: 'games/daily', element: <DailyChallengePage /> },
                  { path: 'games/spin', element: <SpinWheelPage /> },
                  { path: 'cards', element: <CardsPage /> },
                  { path: 'reveal', element: <RevealPage /> },
                ],
              },
              { path: 'notifications', element: <NotificationsPage /> },
              { path: 'notifications/settings', element: <NotificationSettingsPage /> },
              { path: 'wishlist', element: <EventShortcutPage section="wishlist" /> },
              { path: 'messages', element: <EventShortcutPage section="chat" /> },
              { path: 'gifts', element: <EventShortcutPage section="gift" /> },
            ],
          },
        ],
      },
      // The early organizer area was replaced by organization and event pages under /app.
      { path: 'organizer/events/:eventId/*', element: <LegacyOrganizerEventRedirect /> },
      { path: 'organizer/*', element: <Navigate replace to="/app/organizations" /> },
      {
        path: 'admin',
        // Admin pages load on demand: ordinary users never download them.
        element: <RequireAuth roles={['PLATFORM_ADMIN', 'PLATFORM_MODERATOR']} />,
        children: [
          {
            element: <AdminLayout />,
            children: [
              { index: true, lazy: () => import('@/features/admin/AdminOverviewPage').then((m) => ({ Component: m.AdminOverviewPage })) },
              { path: 'analytics', lazy: () => import('@/features/admin/AdminAnalyticsPage').then((m) => ({ Component: m.AdminAnalyticsPage })) },
              { path: 'system', lazy: () => import('@/features/admin/AdminSystemPage').then((m) => ({ Component: m.AdminSystemPage })) },
              { path: 'moderation', lazy: () => import('@/features/admin/ModerationQueuePage').then((m) => ({ Component: m.ModerationQueuePage })) },
              {
                // Platform admins only (moderators are refused here and by the backend).
                element: <RequireAuth roles={['PLATFORM_ADMIN']} />,
                children: [
                  { path: 'users', lazy: () => import('@/features/admin/AdminUsersPage').then((m) => ({ Component: m.AdminUsersPage })) },
                  { path: 'organizations', lazy: () => import('@/features/admin/AdminOrganizationsPage').then((m) => ({ Component: m.AdminOrganizationsPage })) },
                  { path: 'events', lazy: () => import('@/features/admin/AdminEventsPage').then((m) => ({ Component: m.AdminEventsPage })) },
                  { path: 'audit', lazy: () => import('@/features/admin/AuditLogPage').then((m) => ({ Component: m.AuditLogPage })) },
                ],
              },
            ],
          },
        ],
      },
    ],
  },
]

export function createAppRouter() {
  return createBrowserRouter(routes)
}
