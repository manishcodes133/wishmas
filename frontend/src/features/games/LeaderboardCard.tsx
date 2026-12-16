import { Trophy } from 'lucide-react'
import { Skeleton } from '@/components/feedback/Skeleton'
import { Avatar } from '@/components/ui/Avatar'
import { Card, CardHeader } from '@/components/ui/Card'
import { cn } from '@/lib/cn'
import { useUserAvatarUrl } from '@/features/profile/useUserAvatarUrl'
import { useLeaderboard } from './hooks'
import type { LeaderboardActivity, LeaderboardEntry } from './types'

/** Top players of one game, scored by the server. Hidden entirely when the organizers turned it off. */
export function LeaderboardCard({ eventId, activity, title }: { eventId: string; activity: LeaderboardActivity; title: string }) {
  const board = useLeaderboard(eventId, activity)
  if (board.isError || (board.data && !board.data.enabled)) return null
  return (
    <Card>
      <CardHeader icon={<Trophy aria-hidden="true" />} title={title} description={board.data?.scoreLabel} />
      {board.isPending ? (
        <div className="mt-4 flex flex-col gap-2">
          <Skeleton className="h-9 w-full" />
          <Skeleton className="h-9 w-full" />
        </div>
      ) : board.data.entries.length === 0 ? (
        <p className="mt-4 text-body-sm text-ink-muted">No scores yet. Be the first!</p>
      ) : (
        <ol className="mt-4 flex flex-col gap-1">
          {board.data.entries.map((e) => (
            <Row key={e.userId} entry={e} />
          ))}
          {board.data.mine && !board.data.entries.some((e) => e.me) && (
            <>
              <li aria-hidden="true" className="px-2 text-center text-ink-subtle">
                ⋯
              </li>
              <Row entry={board.data.mine} />
            </>
          )}
        </ol>
      )}
    </Card>
  )
}

const medals = ['🥇', '🥈', '🥉']

function Row({ entry }: { entry: LeaderboardEntry }) {
  const src = useUserAvatarUrl(entry.userId, entry.hasAvatar)
  return (
    <li className={cn('flex items-center gap-3 rounded-control px-2 py-1.5', entry.me && 'bg-primary-soft')}>
      <span className="w-7 text-center text-label text-ink-muted">
        {entry.rank <= 3 ? <span aria-label={`Rank ${entry.rank}`}>{medals[entry.rank - 1]}</span> : entry.rank}
      </span>
      <Avatar name={entry.displayName} src={src} size="sm" />
      <span className="min-w-0 flex-1 truncate text-body-sm text-ink">
        {entry.displayName}
        {entry.me && <span className="text-ink-subtle"> (you)</span>}
      </span>
      <span className="text-label font-semibold text-ink">{entry.score}</span>
    </li>
  )
}
