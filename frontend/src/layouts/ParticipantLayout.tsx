import { AppShell } from './AppShell'
import { participantBottomNav, participantNav } from './navigation'

/** Layout for people taking part in events (default signed-in experience). */
export function ParticipantLayout() {
  return (
    <AppShell
      areaLabel="Participant"
      homeTo="/app"
      sections={participantNav}
      bottomNav={participantBottomNav}
      notificationsTo="/app/notifications"
    />
  )
}
