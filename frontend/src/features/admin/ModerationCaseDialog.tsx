import { Eye, EyeOff, Lock, StickyNote, UserX } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { TextareaField } from '@/components/forms/TextareaField'
import { Dialog } from '@/components/overlay/Dialog'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { describeAuthError } from '@/features/auth/errors'
import * as api from './api'
import { useAdminMutation, useModerationCase } from './hooks'
import { dateTime, humanize, moderationStatusLabels, moderationStatusTone, resolutionLabels, sourceLabels } from './labels'
import { ReasonDialog } from './ReasonDialog'
import type { CaseView, ModerationResolution, ModerationSource, ModerationStatus, ModPerson, ReportedContent } from './types'

type Gate = 'content' | 'author' | 'suspend' | null

/**
 * One report. Reported text and the author of chat or anonymous content stay hidden until a
 * justification is written; every such access is recorded in the audit log and shown in the history.
 */
export function ModerationCaseDialog({ source, reportId, onClose }: { source: ModerationSource; reportId: string | null; onClose: () => void }) {
  const query = useModerationCase(source, reportId)
  return (
    <Dialog open={!!reportId} onClose={onClose} size="lg" title={`${sourceLabels[source]} report`} description="Review the report, keep notes and record what was done.">
      {query.isPending ? (
        <SkeletonList rows={4} />
      ) : query.isError ? (
        <ErrorState title="We couldn’t load this report" error={query.error} onRetry={() => void query.refetch()} />
      ) : (
        <CaseBody key={`${source}:${reportId}`} view={query.data} />
      )}
    </Dialog>
  )
}

function CaseBody({ view }: { view: CaseView }) {
  const toast = useToast()
  const item = view.item
  const [note, setNote] = useState('')
  const [gate, setGate] = useState<Gate>(null)
  const [content, setContent] = useState<ReportedContent | null>(null)
  const [author, setAuthor] = useState<ModPerson | null>(null)
  const status = useAdminMutation((v: { status: ModerationStatus; resolution?: ModerationResolution }) =>
    api.setCaseStatus(item.source, item.reportId, { ...v, note: note.trim() || undefined }),
  )
  const addNote = useAdminMutation((body: string) => api.addCaseNote(item.source, item.reportId, body))
  const readContent = useAdminMutation((j: string) => api.viewContent(item.source, item.reportId, j))
  const reveal = useAdminMutation((j: string) => api.revealAuthor(item.source, item.reportId, j))
  const hide = useAdminMutation(() => api.hideContent(item.source, item.reportId, note.trim() || undefined))
  const suspend = useAdminMutation((reason: string) => api.suspendAuthor(item.source, item.reportId, reason))
  const fail = (title: string) => (e: unknown) => toast.error(title, describeAuthError(e))
  const closed = item.status === 'RESOLVED' || item.status === 'DISMISSED'

  const setStatus = (s: ModerationStatus, resolution?: ModerationResolution) =>
    status.mutate({ status: s, resolution }, { onSuccess: () => (setNote(''), toast.success(`Marked ${moderationStatusLabels[s].toLowerCase()}`)), onError: fail('Couldn’t update the report') })

  return (
    <div className="flex flex-col gap-5">
      <dl className="grid gap-x-6 gap-y-2 text-body-sm sm:grid-cols-2">
        <Meta label="Status">
          <Badge tone={moderationStatusTone[item.status]}>{moderationStatusLabels[item.status]}</Badge>
          {item.resolution && <span className="ml-2 text-ink-muted">{resolutionLabels[item.resolution]}</span>}
        </Meta>
        <Meta label="Reason">{humanize(item.reason)}</Meta>
        <Meta label="Reported by">{item.reporter?.name ?? 'Unknown'}</Meta>
        <Meta label="Reported">{dateTime.format(new Date(item.createdAt))}</Meta>
        {item.organization && <Meta label="Organization">{item.organization.name}</Meta>}
        {item.event && <Meta label="Event">{item.event.name}</Meta>}
        <Meta label={item.source === 'USER' ? 'Reported user' : 'Author'}>
          {item.subject ? (
            <>
              {item.subject.name}
              {item.subject.status && item.subject.status !== 'ACTIVE' && <Badge tone="danger" className="ml-2">{humanize(item.subject.status)}</Badge>}
            </>
          ) : author ? (
            <span>
              {author.name} <Badge tone="warning">revealed</Badge>
            </span>
          ) : (
            <span className="inline-flex items-center gap-1 text-ink-muted">
              <Lock aria-hidden="true" className="size-3.5" /> Hidden
            </span>
          )}
        </Meta>
        {item.organizerStatus && <Meta label="Organizers’ handling">{humanize(item.organizerStatus)}</Meta>}
      </dl>
      {item.details && (
        <blockquote className="rounded-control border-l-4 border-gold bg-surface-muted px-4 py-3 text-body-sm text-ink">
          <span className="block text-caption text-ink-muted">Reporter’s details</span>
          <span className="whitespace-pre-line">{item.details}</span>
        </blockquote>
      )}

      {item.contentAvailable && (
        <section aria-label="Reported content" className="flex flex-col gap-2">
          {content ? (
            <div className="rounded-control border border-border px-4 py-3">
              {content.hidden && <Badge tone="neutral" className="mb-2">Hidden</Badge>}
              {content.title && <p className="font-semibold text-ink">{content.title}</p>}
              <p className="whitespace-pre-line text-body text-ink">{content.body || '(no text)'}</p>
            </div>
          ) : (
            <Alert tone="info" title="Reported content is private">
              {item.source === 'CHAT_MESSAGE'
                ? 'Only the reported message can be shown, never the rest of the conversation. Reading it is recorded in the audit log.'
                : 'Reading it is recorded in the audit log.'}
            </Alert>
          )}
          <div className="flex flex-wrap gap-2">
            {!content && (
              <Button size="sm" variant="outline" leftIcon={<Eye aria-hidden="true" />} onClick={() => setGate('content')}>
                View reported content…
              </Button>
            )}
            {item.authorHidden && !author && view.viewerIsAdmin && (
              <Button size="sm" variant="outline" leftIcon={<Lock aria-hidden="true" />} onClick={() => setGate('author')}>
                Reveal author…
              </Button>
            )}
          </div>
        </section>
      )}

      <section aria-label="Actions" className="flex flex-col gap-3 border-t border-border pt-4">
        <TextareaField label="Note (optional, saved with the next action)" rows={2} maxLength={2000} value={note} onChange={(e) => setNote(e.target.value)} />
        <div className="flex flex-wrap gap-2">
          {item.status === 'OPEN' && (
            <Button size="sm" variant="secondary" isLoading={status.isPending} onClick={() => setStatus('IN_REVIEW')}>
              Start review
            </Button>
          )}
          {!closed && (
            <>
              <Button size="sm" isLoading={status.isPending} onClick={() => setStatus('RESOLVED', 'NO_ACTION')}>
                Resolve: no action
              </Button>
              <Button size="sm" variant="secondary" isLoading={status.isPending} onClick={() => setStatus('RESOLVED', 'USER_WARNED')}>
                Resolve: user warned
              </Button>
              <Button size="sm" variant="ghost" isLoading={status.isPending} onClick={() => setStatus('DISMISSED')}>
                Dismiss
              </Button>
              {item.canHide && (
                <Button
                  size="sm"
                  variant="outline"
                  leftIcon={<EyeOff aria-hidden="true" />}
                  isLoading={hide.isPending}
                  onClick={() => hide.mutate(undefined, { onSuccess: () => (setNote(''), toast.success('Content hidden')), onError: fail('Couldn’t hide it') })}
                >
                  Hide content
                </Button>
              )}
              {view.viewerIsAdmin && (
                <Button size="sm" variant="danger" leftIcon={<UserX aria-hidden="true" />} onClick={() => setGate('suspend')}>
                  Suspend {item.source === 'USER' ? 'user' : 'author'}…
                </Button>
              )}
            </>
          )}
          {closed && (
            <Button size="sm" variant="secondary" isLoading={status.isPending} onClick={() => setStatus('OPEN')}>
              Reopen
            </Button>
          )}
          <Button
            size="sm"
            variant="ghost"
            leftIcon={<StickyNote aria-hidden="true" />}
            disabled={!note.trim()}
            isLoading={addNote.isPending}
            onClick={() => addNote.mutate(note.trim(), { onSuccess: () => setNote(''), onError: fail('Couldn’t add the note') })}
          >
            Add note only
          </Button>
        </div>
      </section>

      {view.notes.length > 0 && (
        <section aria-label="Notes" className="flex flex-col gap-2">
          <h3 className="text-label text-ink">Moderator notes</h3>
          <ul className="flex flex-col gap-2">
            {view.notes.map((n) => (
              <li key={n.id} className="rounded-control bg-surface-muted px-3 py-2 text-body-sm">
                <p className="whitespace-pre-line text-ink">{n.body}</p>
                <p className="mt-1 text-caption text-ink-muted">
                  {n.author?.name ?? 'Former staff'} · {dateTime.format(new Date(n.createdAt))}
                </p>
              </li>
            ))}
          </ul>
        </section>
      )}

      {view.history.length > 0 && (
        <section aria-label="History" className="flex flex-col gap-2">
          <h3 className="text-label text-ink">History</h3>
          <ol className="flex flex-col gap-1 text-body-sm">
            {view.history.map((h, i) => (
              <li key={i} className="text-ink-muted">
                <span className="text-ink">{humanize(h.action)}</span> · {h.actor?.name ?? 'System'} · {dateTime.format(new Date(h.occurredAt))}
                {typeof h.details.justification === 'string' && <span className="block pl-3 italic">“{h.details.justification}”</span>}
              </li>
            ))}
          </ol>
        </section>
      )}

      <ReasonDialog
        open={gate === 'content'}
        onClose={() => setGate(null)}
        title="Why do you need to read this?"
        description="Your justification is stored in the audit log with your name."
        label="Justification"
        minLength={20}
        confirmLabel="Show content"
        isPending={readContent.isPending}
        onSubmit={(j) => readContent.mutate(j, { onSuccess: (c) => (setContent(c), setGate(null)), onError: fail('Couldn’t show the content') })}
      />
      <ReasonDialog
        open={gate === 'author'}
        onClose={() => setGate(null)}
        title="Reveal who wrote this?"
        description={
          item.source === 'CHAT_MESSAGE'
            ? 'For a chat message this can reveal who someone’s Secret Santa is. Only do this when necessary to act on the report. It is recorded in the audit log.'
            : 'This reveals the author of anonymous content. It is recorded in the audit log.'
        }
        label="Justification"
        minLength={20}
        confirmLabel="Reveal author"
        tone="danger"
        isPending={reveal.isPending}
        onSubmit={(j) => reveal.mutate(j, { onSuccess: (p) => (setAuthor(p), setGate(null)), onError: fail('Couldn’t reveal the author') })}
      />
      <ReasonDialog
        open={gate === 'suspend'}
        onClose={() => setGate(null)}
        title={`Suspend the ${item.source === 'USER' ? 'reported user' : 'author'}?`}
        description="They are signed out everywhere and can’t sign in until reinstated. Their identity is not shown to you by this action. The report is resolved."
        confirmLabel="Suspend account"
        tone="danger"
        isPending={suspend.isPending}
        onSubmit={(reason) => suspend.mutate(reason, { onSuccess: () => (setGate(null), toast.success('Account suspended')), onError: fail('Couldn’t suspend the account') })}
      />
    </div>
  )
}

function Meta({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div>
      <dt className="text-caption text-ink-muted">{label}</dt>
      <dd className="text-ink">{children}</dd>
    </div>
  )
}
