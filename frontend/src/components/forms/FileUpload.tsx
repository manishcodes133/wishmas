import { FileText, ImagePlus, Trash2, Upload } from 'lucide-react'
import { AnimatePresence, motion } from 'framer-motion'
import { useEffect, useId, useMemo, useState, type DragEvent, type ReactNode } from 'react'
import { cn } from '@/lib/cn'
import { formatBytes, matchesAccept } from '@/utils/files'

export interface FileUploadProps {
  label: ReactNode
  value: File[]
  onChange: (files: File[]) => void
  /** Same syntax as the input `accept` attribute, e.g. "image/png,image/jpeg". */
  accept?: string
  multiple?: boolean
  maxFiles?: number
  maxSizeBytes?: number
  hint?: ReactNode
  /** External error, e.g. from form validation or the server. */
  error?: string
  disabled?: boolean
  /** "image" shows thumbnail previews in a grid; "file" shows a list. */
  variant?: 'image' | 'file'
}

/** Object URLs for image previews, revoked when files change or the component unmounts. */
function usePreviewUrls(files: File[]): Map<File, string> {
  const urls = useMemo(() => {
    const map = new Map<File, string>()
    for (const file of files) {
      if (file.type.startsWith('image/') && typeof URL.createObjectURL === 'function') {
        map.set(file, URL.createObjectURL(file))
      }
    }
    return map
  }, [files])

  useEffect(() => () => urls.forEach((url) => URL.revokeObjectURL(url)), [urls])
  return urls
}

/**
 * Drag-and-drop or click-to-browse upload with client-side type/size/count validation and
 * previews. It only selects files; uploading is the caller's job (server-side validation is
 * still required).
 */
export function FileUpload({
  label,
  value,
  onChange,
  accept,
  multiple = false,
  maxFiles = multiple ? 10 : 1,
  maxSizeBytes,
  hint,
  error,
  disabled,
  variant = 'image',
}: FileUploadProps) {
  const inputId = useId()
  const hintId = `${inputId}-hint`
  const errorId = `${inputId}-error`
  const [isDragging, setIsDragging] = useState(false)
  const [rejection, setRejection] = useState<string | null>(null)
  const previews = usePreviewUrls(value)
  const shownError = error ?? rejection ?? undefined

  const addFiles = (incoming: FileList | File[]) => {
    const list = Array.from(incoming)
    const problems: string[] = []
    const accepted = list.filter((file) => {
      if (!matchesAccept(file, accept)) {
        problems.push(`${file.name}: file type not allowed`)
        return false
      }
      if (maxSizeBytes && file.size > maxSizeBytes) {
        problems.push(`${file.name}: larger than ${formatBytes(maxSizeBytes)}`)
        return false
      }
      return true
    })
    let next = multiple ? [...value, ...accepted] : accepted.slice(0, 1)
    if (next.length > maxFiles) {
      problems.push(`You can add up to ${maxFiles} file${maxFiles === 1 ? '' : 's'}`)
      next = next.slice(0, maxFiles)
    }
    setRejection(problems.length ? problems.join('. ') : null)
    if (accepted.length) onChange(next)
  }

  const handleDrop = (event: DragEvent<HTMLLabelElement>) => {
    event.preventDefault()
    setIsDragging(false)
    if (!disabled) addFiles(event.dataTransfer.files)
  }

  const removeFile = (file: File) => {
    onChange(value.filter((f) => f !== file))
    setRejection(null)
  }

  const Icon = variant === 'image' ? ImagePlus : Upload
  const describedBy = [hint ? hintId : null, shownError ? errorId : null].filter(Boolean).join(' ') || undefined

  return (
    <div className="flex flex-col gap-2">
      <span className="text-label text-ink" id={`${inputId}-label`}>
        {label}
      </span>
      <label
        htmlFor={inputId}
        onDragOver={(event) => {
          event.preventDefault()
          if (!disabled) setIsDragging(true)
        }}
        onDragLeave={() => setIsDragging(false)}
        onDrop={handleDrop}
        className={cn(
          'flex cursor-pointer flex-col items-center justify-center gap-2 rounded-card border-2 border-dashed px-6 py-8 text-center transition-colors',
          'has-[:focus-visible]:outline-2 has-[:focus-visible]:outline-offset-2 has-[:focus-visible]:outline-focus',
          isDragging ? 'border-primary bg-primary-soft' : 'border-border-strong bg-surface hover:border-primary hover:bg-primary-soft/60',
          shownError && 'border-danger',
          disabled && 'pointer-events-none opacity-55',
        )}
      >
        <span className="flex size-11 items-center justify-center rounded-full bg-secondary-soft text-primary">
          <Icon className="size-5" aria-hidden="true" />
        </span>
        <span className="text-body-sm text-ink">
          <span className="font-semibold text-primary">Choose {multiple ? 'files' : 'a file'}</span> or drag and drop
        </span>
        <input
          id={inputId}
          type="file"
          className="sr-only"
          accept={accept}
          multiple={multiple}
          disabled={disabled}
          aria-labelledby={`${inputId}-label`}
          aria-describedby={describedBy}
          aria-invalid={shownError ? true : undefined}
          onChange={(event) => {
            if (event.target.files) addFiles(event.target.files)
            event.target.value = '' // allow re-selecting the same file
          }}
        />
      </label>
      {hint && (
        <p id={hintId} className="text-helper text-ink-muted">
          {hint}
        </p>
      )}
      {shownError && (
        <p id={errorId} role="alert" className="text-helper font-medium text-danger">
          {shownError}
        </p>
      )}

      {value.length > 0 && (
        <ul
          aria-label="Selected files"
          className={cn(variant === 'image' ? 'grid grid-cols-3 gap-3 sm:grid-cols-4' : 'flex flex-col gap-2')}
        >
          <AnimatePresence initial={false}>
            {value.map((file) => {
              const preview = previews.get(file)
              return (
                <motion.li
                  key={`${file.name}-${file.size}-${file.lastModified}`}
                  layout
                  initial={{ opacity: 0, scale: 0.95 }}
                  animate={{ opacity: 1, scale: 1 }}
                  exit={{ opacity: 0, scale: 0.95 }}
                  transition={{ duration: 0.15 }}
                  className={cn(
                    'relative overflow-hidden rounded-control border border-border bg-surface',
                    variant === 'image' ? 'aspect-square' : 'flex items-center gap-3 p-2.5',
                  )}
                >
                  {variant === 'image' && preview ? (
                    <img src={preview} alt={file.name} className="size-full object-cover" />
                  ) : (
                    <>
                      <FileText className="size-5 shrink-0 text-ink-muted" aria-hidden="true" />
                      <span className="min-w-0 flex-1">
                        <span className="block truncate text-body-sm text-ink">{file.name}</span>
                        <span className="text-caption text-ink-muted">{formatBytes(file.size)}</span>
                      </span>
                    </>
                  )}
                  <button
                    type="button"
                    onClick={() => removeFile(file)}
                    aria-label={`Remove ${file.name}`}
                    className={cn(
                      'flex size-8 items-center justify-center rounded-full text-ink-muted transition-colors hover:bg-danger-soft hover:text-danger focus-visible:outline-2 focus-visible:outline-focus',
                      variant === 'image' && 'absolute right-1.5 top-1.5 bg-surface/90 shadow-card',
                    )}
                  >
                    <Trash2 className="size-4" aria-hidden="true" />
                  </button>
                </motion.li>
              )
            })}
          </AnimatePresence>
        </ul>
      )}
    </div>
  )
}
