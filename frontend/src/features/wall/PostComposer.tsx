import { Megaphone } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { useToast } from '@/components/feedback/useToast'
import { Checkbox } from '@/components/forms/Checkbox'
import { FileUpload } from '@/components/forms/FileUpload'
import { TextField } from '@/components/forms/TextField'
import { TextareaField } from '@/components/forms/TextareaField'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { ApiClientError } from '@/services/apiClient'
import { useCreatePost } from './hooks'
import { MAX_IMAGE_BYTES, MAX_POST_LENGTH, MAX_TITLE_LENGTH } from './labels'
import type { WallInfo } from './types'

/** New post: text, optional photo, optional anonymity; organizers can publish it as an announcement. */
export function PostComposer({ eventId, wall }: { eventId: string; wall: WallInfo }) {
  const toast = useToast()
  const create = useCreatePost(eventId)
  const [body, setBody] = useState('')
  const [title, setTitle] = useState('')
  const [files, setFiles] = useState<File[]>([])
  const [anonymous, setAnonymous] = useState(false)
  const [announcement, setAnnouncement] = useState(false)
  const image = files[0] ?? null
  const fieldErrors: Record<string, string | undefined> = Object.fromEntries(
    (create.error instanceof ApiClientError ? create.error.fieldErrors : []).map((f) => [f.field, f.message]),
  )
  const canSubmit = announcement ? !!title.trim() : !!body.trim() || !!image

  const reset = () => {
    setBody('')
    setTitle('')
    setFiles([])
    setAnonymous(false)
    setAnnouncement(false)
    create.reset()
  }

  return (
    <Card>
      <form
        className="flex flex-col gap-3"
        onSubmit={(e) => {
          e.preventDefault()
          if (!canSubmit) return
          create.mutate(
            {
              title: announcement ? title.trim() : undefined,
              body: body.trim(),
              anonymous: !announcement && wall.canPostAnonymously && anonymous,
              announcement,
              image,
            },
            {
              onSuccess: () => {
                toast.success(announcement ? 'Announcement published' : 'Posted to the wall')
                reset()
              },
            },
          )
        }}
      >
        <h2 className="text-subheading text-ink">{announcement ? 'New announcement' : 'Share something festive'}</h2>
        {create.isError && (
          <Alert tone="danger" title="That didn’t post">
            {describeAuthError(create.error)}
          </Alert>
        )}
        {announcement && (
          <TextField label="Title" maxLength={MAX_TITLE_LENGTH} value={title} error={fieldErrors.title} onChange={(e) => setTitle(e.target.value)} />
        )}
        <TextareaField
          label={announcement ? 'Message' : 'Your post'}
          hideLabel={!announcement}
          placeholder={announcement ? undefined : 'Season’s greetings, a festive photo, a thank-you…'}
          rows={3}
          maxLength={MAX_POST_LENGTH}
          showCount
          optional={announcement}
          value={body}
          error={fieldErrors.body}
          onChange={(e) => setBody(e.target.value)}
        />
        <FileUpload
          label="Photo"
          variant="image"
          accept="image/png,image/jpeg"
          maxFiles={1}
          maxSizeBytes={MAX_IMAGE_BYTES}
          hint="PNG or JPEG, up to 5 MB. Location data and other metadata are removed."
          value={files}
          error={fieldErrors.image}
          onChange={setFiles}
        />
        <div className="flex flex-col gap-1 sm:flex-row sm:flex-wrap sm:gap-x-6">
          {wall.canAnnounce && (
            <Checkbox
              label={
                <span className="inline-flex items-center gap-1.5">
                  <Megaphone className="size-4 text-gold-ink" aria-hidden="true" />
                  Post as an announcement
                </span>
              }
              description="Notifies all participants. Always shows your name."
              checked={announcement}
              onChange={(e) => setAnnouncement(e.target.checked)}
            />
          )}
          {wall.canPostAnonymously && !announcement && (
            <Checkbox
              label="Post anonymously"
              description="Nobody sees your name, organizers included."
              checked={anonymous}
              onChange={(e) => setAnonymous(e.target.checked)}
            />
          )}
        </div>
        <div className="flex justify-end gap-2">
          {(body || title || image) && (
            <Button type="button" variant="ghost" onClick={reset} disabled={create.isPending}>
              Clear
            </Button>
          )}
          <Button type="submit" disabled={!canSubmit} isLoading={create.isPending}>
            {announcement ? 'Publish announcement' : 'Post'}
          </Button>
        </div>
      </form>
    </Card>
  )
}
