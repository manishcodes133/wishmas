import { CircleCheck, Server, XCircle } from 'lucide-react'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonGroup, SkeletonText } from '@/components/feedback/Skeleton'
import { Badge } from '@/components/ui/Badge'
import { Card, CardHeader } from '@/components/ui/Card'
import { formatDateTime } from '@/utils/formatDateTime'
import { useHealth, useSystemInfo } from '../hooks'

function StatusBadge({ label, status }: { label: string; status: string }) {
  const up = status === 'UP'
  const Icon = up ? CircleCheck : XCircle
  return (
    <li>
      <Badge tone={up ? 'success' : 'danger'}>
        <Icon className="size-3.5" aria-hidden="true" />
        <span>{label}</span>
        <span className="sr-only">: </span>
        <span>{status}</span>
      </Badge>
    </li>
  )
}

/** Shows whether the frontend can reach the backend and whether its dependencies are healthy. */
export function SystemStatusCard() {
  const info = useSystemInfo()
  const health = useHealth()

  return (
    <Card>
      <section aria-labelledby="system-status-heading">
        <CardHeader icon={<Server aria-hidden="true" />} title={<span id="system-status-heading">System status</span>} />

        {info.isPending && (
          <SkeletonGroup label="Contacting the Wishmas API…">
            <SkeletonText lines={4} />
          </SkeletonGroup>
        )}
        {info.isError && (
          <ErrorState title="Cannot reach the Wishmas API" error={info.error} onRetry={() => void info.refetch()} />
        )}
        {info.isSuccess && (
          <dl className="grid grid-cols-[auto_1fr] gap-x-6 gap-y-1.5 text-body-sm">
            <dt className="text-ink-muted">Service</dt>
            <dd className="text-ink">{info.data.name}</dd>
            <dt className="text-ink-muted">Version</dt>
            <dd className="text-ink">{info.data.version}</dd>
            <dt className="text-ink-muted">Environment</dt>
            <dd className="text-ink">{info.data.environment}</dd>
            <dt className="text-ink-muted">Server time</dt>
            <dd className="text-ink">{formatDateTime(info.data.serverTime)}</dd>
          </dl>
        )}

        {health.isSuccess && (
          <ul className="mt-5 flex flex-wrap gap-2" aria-label="Component health">
            <StatusBadge label="Overall" status={health.data.status} />
            {Object.entries(health.data.components ?? {}).map(([name, component]) => (
              <StatusBadge key={name} label={name} status={component.status} />
            ))}
          </ul>
        )}
      </section>
    </Card>
  )
}
