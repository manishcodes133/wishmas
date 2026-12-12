import { AppShell } from './AppShell'
import { adminNav } from './navigation'

/** Layout for platform administrators. Access is enforced by the backend and route guards (auth phase). */
export function AdminLayout() {
  return <AppShell areaLabel="Admin" homeTo="/admin" sections={adminNav} />
}
