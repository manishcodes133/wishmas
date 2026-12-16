import { Check, Copy } from 'lucide-react'
import { useState } from 'react'
import { Button } from '@/components/ui/Button'
import { useToast } from '@/components/feedback/useToast'

/**
 * Shows a one-time invitation link with a copy button. The link is a secret: it is shown only here,
 * right after it was generated, and the server cannot show it again (it stores only a hash).
 */
export function CopyLink({ link, label }: { link: string; label: string }) {
  const toast = useToast()
  const [copied, setCopied] = useState(false)

  const copy = async () => {
    try {
      await navigator.clipboard.writeText(link)
      setCopied(true)
      toast.success('Link copied')
      window.setTimeout(() => setCopied(false), 2500)
    } catch {
      toast.error('Couldn’t copy automatically', 'Select the link and copy it manually.')
    }
  }

  return (
    <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
      <input
        readOnly
        aria-label={label}
        value={link}
        onFocus={(event) => event.currentTarget.select()}
        className="h-10 min-w-0 flex-1 rounded-control border border-border-strong bg-surface-muted px-3 text-body-sm text-ink"
      />
      <Button type="button" variant="outline" size="sm" onClick={() => void copy()} leftIcon={copied ? <Check aria-hidden="true" /> : <Copy aria-hidden="true" />}>
        {copied ? 'Copied' : 'Copy link'}
      </Button>
    </div>
  )
}

export const LINK_WARNING =
  'Anyone who gets this link may try to use it. It works once, expires, and can only be accepted by a verified account with the invited email address. Share it only with that person.'
