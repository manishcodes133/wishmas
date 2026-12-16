import { Flag, Gift, Pause, Play, Send, Smile, TreePine } from 'lucide-react'
import { useEffect, useLayoutEffect, useMemo, useRef, useState, type KeyboardEvent } from 'react'
import { useSearchParams } from 'react-router'
import { Alert } from '@/components/feedback/Alert'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { Skeleton } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { Badge, type BadgeTone } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { cn } from '@/lib/cn'
import type { SocketState } from '@/services/stompSocket'
import { ReportMessageDialog } from './ReportMessageDialog'
import { useChatSocket, useConversations, useMarkRead, useMessages, useSendMessage, useSetBlocked } from './hooks'
import type { ChatMessage, Conversation } from './types'

const MAX_LENGTH = 1000
const EMOJIS = ['🎄', '🎁', '🎅', '⭐', '❄️', '☃️', '🦌', '🍪', '😊', '😂', '🥰', '🙏', '👍', '❤️']
const time = new Intl.DateTimeFormat(undefined, { hour: '2-digit', minute: '2-digit' })
const day = new Intl.DateTimeFormat(undefined, { weekday: 'short', day: 'numeric', month: 'short' })

const connection: Record<SocketState, { label: string; tone: BadgeTone }> = {
  idle: { label: 'Not connected', tone: 'neutral' },
  connecting: { label: 'Connecting…', tone: 'neutral' },
  connected: { label: 'Live', tone: 'success' },
  reconnecting: { label: 'Reconnecting…', tone: 'warning' },
  offline: { label: 'Offline', tone: 'danger' },
}

/** Anonymous Santa ↔ recipient chat for the current event. */
export function ChatPage() {
  const event = useCurrentEvent()
  const socket = useChatSocket()
  const [params, setParams] = useSearchParams()
  const { data, isPending, isError, error, refetch } = useConversations(event.id)

  if (isPending) {
    return (
      <div aria-busy="true" className="grid gap-4 lg:grid-cols-[18rem_1fr]">
        <Skeleton className="h-40 w-full" />
        <Skeleton className="h-96 w-full" />
      </div>
    )
  }
  if (isError) {
    return <ErrorState title="We couldn’t load your conversations" error={error} onRetry={() => void refetch()} />
  }
  if (data.length === 0) {
    return (
      <EmptyState
        title="No conversations yet"
        description="Chats open once the organizers have run the matching: one with your recipient, and one with your own Secret Santa."
      />
    )
  }

  const selected = data.find((c) => c.id === params.get('c')) ?? data[0]!

  return (
    <div className="grid gap-4 lg:grid-cols-[18rem_1fr]">
      <nav aria-label="Conversations" className="flex flex-col gap-2">
        {data.map((c) => (
          <button
            key={c.id}
            type="button"
            onClick={() => setParams({ c: c.id }, { replace: true })}
            aria-current={c.id === selected.id ? 'true' : undefined}
            className={cn(
              'flex items-start gap-3 rounded-card border p-3 text-left transition-colors focus-visible:outline-2 focus-visible:outline-focus',
              c.id === selected.id ? 'border-primary bg-primary-soft' : 'border-border bg-surface hover:border-primary/50',
            )}
          >
            <span className="mt-0.5 text-primary [&_svg]:size-5">{c.myRole === 'SANTA' ? <Gift aria-hidden="true" /> : <TreePine aria-hidden="true" />}</span>
            <span className="min-w-0 flex-1">
              <span className="block text-helper text-ink-muted">{c.myRole === 'SANTA' ? 'You’re their Secret Santa' : 'Your Secret Santa'}</span>
              <span className="block truncate text-label font-semibold text-ink">{c.title}</span>
              {c.lastMessagePreview && <span className="block truncate text-helper text-ink-muted">{c.lastMessagePreview}</span>}
            </span>
            {c.unread > 0 && (
              <Badge tone="primary">
                {c.unread}
                <span className="sr-only"> unread</span>
              </Badge>
            )}
          </button>
        ))}
        <p className="mt-2 flex items-center gap-2 text-helper text-ink-muted" aria-live="polite">
          <Badge tone={connection[socket].tone}>{connection[socket].label}</Badge>
          {socket !== 'connected' && socket !== 'idle' && 'New messages appear when you’re back online.'}
        </p>
      </nav>
      <ConversationView key={selected.id} conversation={selected} />
    </div>
  )
}

interface Pending {
  clientMessageId: string
  body: string
  failed: boolean
}

function ConversationView({ conversation }: { conversation: Conversation }) {
  const toast = useToast()
  const messages = useMessages(conversation.id)
  const send = useSendMessage(conversation.eventId, conversation.id)
  const markRead = useMarkRead(conversation.eventId)
  const block = useSetBlocked(conversation.eventId)
  const [draft, setDraft] = useState('')
  const [pending, setPending] = useState<Pending[]>([])
  const [reporting, setReporting] = useState<ChatMessage | null>(null)
  const [showEmoji, setShowEmoji] = useState(false)
  const scroller = useRef<HTMLDivElement>(null)
  const requestedRead = useRef(0)
  const stickToBottom = useRef(true)

  const all = useMemo(() => [...(messages.data?.pages ?? [])].reverse().flatMap((p) => p.messages), [messages.data])
  const visiblePending = pending.filter((p) => !all.some((m) => m.clientMessageId === p.clientMessageId))
  const lastMine = [...all].reverse().find((m) => m.mine)

  // Keep the view pinned to the newest message unless the reader scrolled up.
  useLayoutEffect(() => {
    const el = scroller.current
    if (el && stickToBottom.current) el.scrollTop = el.scrollHeight
  }, [all.length, visiblePending.length])

  // Mark as read while the conversation is open and the tab is visible.
  const { mutate: markReadMutate } = markRead
  useEffect(() => {
    const mark = () => {
      const newest = all.at(-1)?.seq ?? 0
      if (document.visibilityState === 'visible' && newest > conversation.myLastReadSeq && newest > requestedRead.current) {
        requestedRead.current = newest
        markReadMutate({ conversationId: conversation.id, upToSeq: newest })
      }
    }
    mark()
    document.addEventListener('visibilitychange', mark)
    return () => document.removeEventListener('visibilitychange', mark)
  }, [all, conversation.id, conversation.myLastReadSeq, markReadMutate])

  const submit = (retry?: Pending) => {
    const body = retry?.body ?? draft.trim()
    if (!body || send.isPending) return
    const item: Pending = retry ? { ...retry, failed: false } : { clientMessageId: crypto.randomUUID(), body, failed: false }
    setPending((list) => [...list.filter((p) => p.clientMessageId !== item.clientMessageId), item])
    if (!retry) setDraft('')
    stickToBottom.current = true
    send.mutate(
      { clientMessageId: item.clientMessageId, body },
      {
        onError: (err) => {
          setPending((list) => list.map((p) => (p.clientMessageId === item.clientMessageId ? { ...p, failed: true } : p)))
          toast.error(describeAuthError(err))
        },
        onSuccess: () => setPending((list) => list.filter((p) => p.clientMessageId !== item.clientMessageId)),
      },
    )
  }

  const onKeyDown = (e: KeyboardEvent<HTMLTextAreaElement>) => {
    if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
      e.preventDefault()
      submit()
    }
  }

  const otherLabel = conversation.title

  return (
    <Card padding="none" className="flex min-h-[32rem] flex-col overflow-hidden">
      <header className="flex flex-wrap items-center gap-3 border-b border-border px-4 py-3">
        <div className="min-w-0 flex-1">
          <h2 className="truncate text-subheading text-ink">{otherLabel}</h2>
          <p className="text-helper text-ink-muted">
            {conversation.myRole === 'SANTA'
              ? `You appear to them as “${conversation.myPersona}”. Don’t give away who you are!`
              : 'Your Secret Santa’s real name stays secret until the reveal.'}
          </p>
        </div>
        {conversation.readOnlyReason === null || conversation.blocked ? (
          <Button
            size="sm"
            variant="ghost"
            leftIcon={conversation.blocked ? <Play aria-hidden="true" /> : <Pause aria-hidden="true" />}
            disabled={conversation.blocked && !conversation.blockedByMe}
            isLoading={block.isPending}
            onClick={() =>
              block.mutate({ conversationId: conversation.id, blocked: !conversation.blocked }, { onError: (err) => toast.error(describeAuthError(err)) })
            }
          >
            {conversation.blocked ? 'Resume chat' : 'Pause chat'}
          </Button>
        ) : null}
      </header>

      <div
        ref={scroller}
        onScroll={(e) => {
          const el = e.currentTarget
          stickToBottom.current = el.scrollHeight - el.scrollTop - el.clientHeight < 80
        }}
        className="flex max-h-[60vh] min-h-72 flex-1 flex-col gap-2 overflow-y-auto bg-surface-muted/40 px-4 py-4"
        role="log"
        aria-live="polite"
        aria-label={`Messages with ${otherLabel}`}
      >
        {messages.isPending ? (
          <div aria-busy="true" className="flex flex-col gap-2">
            <Skeleton className="h-10 w-2/3" />
            <Skeleton className="ml-auto h-10 w-1/2" />
          </div>
        ) : messages.isError ? (
          <ErrorState title="We couldn’t load the messages" error={messages.error} onRetry={() => void messages.refetch()} />
        ) : (
          <>
            {messages.hasNextPage && (
              <div className="flex justify-center">
                <Button
                  size="sm"
                  variant="outline"
                  isLoading={messages.isFetchingNextPage}
                  onClick={() => {
                    stickToBottom.current = false
                    void messages.fetchNextPage()
                  }}
                >
                  Load earlier messages
                </Button>
              </div>
            )}
            {all.length === 0 && visiblePending.length === 0 && (
              <p className="m-auto max-w-xs text-center text-body-sm text-ink-muted">
                {conversation.myRole === 'SANTA'
                  ? 'Say hello! Ask about sizes, favourite colours or anything that helps you pick the perfect gift.'
                  : 'Your Secret Santa may write to you here. You can write to them too.'}
              </p>
            )}
            {all.map((m, i) => (
              <MessageBubble
                key={m.id}
                message={m}
                showDay={i === 0 || new Date(all[i - 1]!.createdAt).toDateString() !== new Date(m.createdAt).toDateString()}
                seen={m.mine && m.id === lastMine?.id && conversation.otherLastReadSeq >= m.seq}
                onReport={() => setReporting(m)}
              />
            ))}
            {visiblePending.map((p) => (
              <div key={p.clientMessageId} className="flex flex-col items-end gap-1">
                <p className={cn('max-w-[80%] rounded-2xl rounded-br-sm px-3 py-2 text-body-sm whitespace-pre-wrap break-words', p.failed ? 'bg-accent/15 text-ink' : 'bg-primary/70 text-primary-ink')}>
                  {p.body}
                </p>
                {p.failed ? (
                  <Button size="sm" variant="ghost" onClick={() => submit(p)}>
                    Not sent — retry
                  </Button>
                ) : (
                  <span className="text-helper text-ink-muted">Sending…</span>
                )}
              </div>
            ))}
          </>
        )}
      </div>

      <footer className="border-t border-border p-3">
        {conversation.readOnlyReason ? (
          <Alert tone="info">
            {conversation.readOnlyReason}
            {conversation.blocked && (conversation.blockedByMe ? ' Resume it whenever you like.' : ' The other person paused it.')}
          </Alert>
        ) : (
          <>
            {showEmoji && (
              <div className="mb-2 flex flex-wrap gap-1" role="group" aria-label="Insert emoji">
                {EMOJIS.map((emoji) => (
                  <button
                    key={emoji}
                    type="button"
                    className="size-9 rounded-md text-lg hover:bg-surface-muted focus-visible:outline-2 focus-visible:outline-focus"
                    onClick={() => setDraft((d) => (d + emoji).slice(0, MAX_LENGTH))}
                  >
                    {emoji}
                  </button>
                ))}
              </div>
            )}
            <div className="flex items-end gap-2">
              <Button size="sm" variant="ghost" aria-label="Emoji" aria-expanded={showEmoji} onClick={() => setShowEmoji((s) => !s)}>
                <Smile aria-hidden="true" />
              </Button>
              <label className="sr-only" htmlFor={`composer-${conversation.id}`}>
                Message
              </label>
              <textarea
                id={`composer-${conversation.id}`}
                rows={2}
                maxLength={MAX_LENGTH}
                value={draft}
                onChange={(e) => setDraft(e.target.value)}
                onKeyDown={onKeyDown}
                placeholder="Write a message… (Enter to send, Shift+Enter for a new line)"
                className="min-h-11 flex-1 resize-none rounded-control border border-border-strong bg-surface px-3 py-2 text-body-sm text-ink focus-visible:outline-2 focus-visible:outline-focus"
              />
              <Button aria-label="Send" disabled={!draft.trim()} onClick={() => submit()}>
                <Send aria-hidden="true" />
              </Button>
            </div>
            {draft.length > MAX_LENGTH - 100 && (
              <p className="mt-1 text-right text-helper text-ink-muted">
                {draft.length} / {MAX_LENGTH}
              </p>
            )}
          </>
        )}
      </footer>

      <ReportMessageDialog conversationId={conversation.id} message={reporting} onClose={() => setReporting(null)} />
    </Card>
  )
}

function MessageBubble({ message, showDay, seen, onReport }: { message: ChatMessage; showDay: boolean; seen: boolean; onReport: () => void }) {
  const at = new Date(message.createdAt)
  return (
    <>
      {showDay && <p className="my-2 text-center text-helper text-ink-muted">{day.format(at)}</p>}
      <div className={cn('group flex flex-col gap-0.5', message.mine ? 'items-end' : 'items-start')}>
        <p
          className={cn(
            'max-w-[80%] rounded-2xl px-3 py-2 text-body-sm whitespace-pre-wrap break-words',
            message.mine ? 'rounded-br-sm bg-primary text-primary-ink' : 'rounded-bl-sm border border-border bg-surface text-ink',
          )}
        >
          {message.body}
        </p>
        <span className="flex items-center gap-2 text-helper text-ink-muted">
          <time dateTime={message.createdAt}>{time.format(at)}</time>
          {seen && <span>· Seen</span>}
          {!message.mine && (
            <button
              type="button"
              onClick={onReport}
              className="inline-flex items-center gap-1 rounded px-1 opacity-70 hover:text-accent hover:opacity-100 focus-visible:opacity-100 focus-visible:outline-2 focus-visible:outline-focus"
            >
              <Flag className="size-3" aria-hidden="true" />
              Report
            </button>
          )}
        </span>
      </div>
    </>
  )
}
