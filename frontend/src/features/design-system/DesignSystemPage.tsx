import {
  Bell,
  CalendarPlus,
  Copy,
  Gift,
  Heart,
  Info,
  Pencil,
  Plus,
  Search,
  Settings,
  Share2,
  Trash2,
  Users,
} from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { z } from 'zod'
import { GiftReveal } from '@/components/festive/GiftReveal'
import { FestiveBackdrop, RibbonDivider } from '@/components/festive/Ornaments'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { LoadingState } from '@/components/feedback/LoadingState'
import { ProgressBar, Spinner, Stepper } from '@/components/feedback/Progress'
import { SkeletonCard, SkeletonGroup, SkeletonList, SkeletonText } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { Checkbox } from '@/components/forms/Checkbox'
import { DateTimeField } from '@/components/forms/DateTimeField'
import { FileUpload } from '@/components/forms/FileUpload'
import { SelectField } from '@/components/forms/SelectField'
import { TextareaField } from '@/components/forms/TextareaField'
import { TextField } from '@/components/forms/TextField'
import { PageHeader } from '@/components/layout/PageHeader'
import { Pagination } from '@/components/navigation/Pagination'
import { Tab, TabList, TabPanel, Tabs } from '@/components/navigation/Tabs'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { Dialog } from '@/components/overlay/Dialog'
import { Drawer } from '@/components/overlay/Drawer'
import { DropdownMenu } from '@/components/overlay/DropdownMenu'
import { Tooltip } from '@/components/overlay/Tooltip'
import { Avatar, AvatarGroup } from '@/components/ui/Avatar'
import { Badge, type BadgeTone } from '@/components/ui/Badge'
import { Button, ButtonLink, type ButtonVariant } from '@/components/ui/Button'
import { Card, CardFooter, CardHeader, type CardVariant } from '@/components/ui/Card'
import { StatCard } from '@/components/ui/StatCard'
import { Table, TableBody, TableCell, TableHead, TableHeaderCell, TableRow } from '@/components/ui/Table'
import { applyServerFieldErrors, useZodForm } from '@/lib/form'
import { ApiClientError } from '@/services/apiClient'
import { brandColors, breakpoints, supportColors, typeScale, type ColorToken } from './tokens'

const sections = [
  { id: 'colors', label: 'Colours' },
  { id: 'typography', label: 'Typography' },
  { id: 'buttons', label: 'Buttons' },
  { id: 'forms', label: 'Form controls' },
  { id: 'overlays', label: 'Dialogs & menus' },
  { id: 'data', label: 'Cards & data' },
  { id: 'navigation', label: 'Tabs & pagination' },
  { id: 'feedback', label: 'Feedback & states' },
  { id: 'festive', label: 'Festive details' },
  { id: 'layout', label: 'Layout & breakpoints' },
]

function DemoSection({ id, title, description, children }: { id: string; title: string; description: string; children: ReactNode }) {
  return (
    <section id={id} aria-labelledby={`${id}-title`} className="scroll-mt-24 border-t border-border py-12 first:border-t-0 first:pt-0">
      <h2 id={`${id}-title`} className="text-heading text-ink">
        {title}
      </h2>
      <p className="mt-1 mb-6 max-w-2xl text-body-sm text-ink-muted">{description}</p>
      <div className="flex flex-col gap-6">{children}</div>
    </section>
  )
}

function Demo({ title, children, className }: { title: string; children: ReactNode; className?: string }) {
  return (
    <div>
      <h3 className="eyebrow mb-3 text-ink-muted">{title}</h3>
      <div className={className ?? 'flex flex-wrap items-center gap-3'}>{children}</div>
    </div>
  )
}

function Swatches({ tokens }: { tokens: ColorToken[] }) {
  return (
    <ul className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
      {tokens.map((token) => (
        <li key={token.name} className="overflow-hidden rounded-card border border-border bg-surface">
          <div className={`h-16 border-b border-border ${token.className}`} aria-hidden="true" />
          <div className="p-3">
            <p className="text-label text-ink">{token.name}</p>
            <p className="font-mono text-caption text-ink-muted">{token.hex}</p>
            <p className="mt-1 text-helper text-ink-muted">{token.usage}</p>
          </div>
        </li>
      ))}
    </ul>
  )
}

const buttonVariants: ButtonVariant[] = ['primary', 'secondary', 'outline', 'ghost', 'danger', 'festive']
const badgeTones: BadgeTone[] = ['neutral', 'primary', 'success', 'warning', 'danger', 'info', 'gold']
const cardVariants: CardVariant[] = ['default', 'muted', 'outline', 'festive', 'inverse']

const exampleRows = [
  { name: 'Alex Morgan', status: 'Joined', tone: 'success', wishlist: 'Complete' },
  { name: 'Priya Shah', status: 'Invited', tone: 'warning', wishlist: '—' },
  { name: 'Sam Lee', status: 'Joined', tone: 'success', wishlist: 'In progress' },
] as const

const eventFormSchema = z.object({
  name: z.string().trim().min(3, 'Use at least 3 characters').max(80),
  budget: z.coerce.number<string>().positive('Enter an amount above zero'),
})

function FormExample() {
  const toast = useToast()
  const form = useZodForm(eventFormSchema, { defaultValues: { name: '', budget: '' } })
  return (
    <form
      noValidate
      className="flex max-w-md flex-col gap-4"
      onSubmit={form.handleSubmit((values) => {
        if (values.name.toLowerCase() === 'taken') {
          applyServerFieldErrors(
            form,
            new ApiClientError({
              status: 400,
              code: 'VALIDATION_FAILED',
              message: 'Request validation failed',
              fieldErrors: [{ field: 'name', message: 'An event with this name already exists' }],
            }),
          )
          return
        }
        toast.success('Form is valid', `${values.name} · budget ${values.budget}`)
      })}
    >
      <TextField label="Event name" required hint="Try “taken” to see a server-side error." {...form.register('name')} error={form.formState.errors.name?.message} />
      <TextField label="Budget per gift" required inputMode="decimal" leading="€" {...form.register('budget')} error={form.formState.errors.budget?.message} />
      <Button type="submit" className="self-start">
        Validate
      </Button>
    </form>
  )
}

export function DesignSystemPage() {
  const toast = useToast()
  const [dialogOpen, setDialogOpen] = useState(false)
  const [confirmOpen, setConfirmOpen] = useState(false)
  const [confirmPending, setConfirmPending] = useState(false)
  const [drawerOpen, setDrawerOpen] = useState(false)
  const [images, setImages] = useState<File[]>([])
  const [files, setFiles] = useState<File[]>([])
  const [page, setPage] = useState(4)
  const [progress, setProgress] = useState(60)
  const [revealKey, setRevealKey] = useState(0)

  return (
    <div className="container-page py-10 lg:grid lg:grid-cols-[13rem_1fr] lg:gap-12">
      <aside className="hidden lg:block">
        <nav aria-label="Design system sections" className="sticky top-24">
          <p className="eyebrow mb-3 text-ink-subtle">On this page</p>
          <ul className="flex flex-col gap-1 border-l border-border">
            {sections.map((section) => (
              <li key={section.id}>
                <a href={`#${section.id}`} className="-ml-px block border-l-2 border-transparent py-1 pl-4 text-body-sm text-ink-muted hover:border-primary hover:text-ink">
                  {section.label}
                </a>
              </li>
            ))}
          </ul>
        </nav>
      </aside>

      <div className="min-w-0">
        <PageHeader
          eyebrow="Wishmas UI"
          title="Design system"
          description="Tokens, components and patterns used across Wishmas. Every example on this page is a live component."
        />

        <DemoSection id="colors" title="Colours" description="Semantic tokens (bg-primary, text-ink-muted…) are the only colours available — Tailwind’s default palette is disabled.">
          <Demo title="Brand" className="block">
            <Swatches tokens={brandColors} />
          </Demo>
          <Demo title="Support & status" className="block">
            <Swatches tokens={supportColors} />
          </Demo>
        </DemoSection>

        <DemoSection id="typography" title="Typography" description="Inter Variable, self-hosted. Sizes are tokens (text-title, text-body…); the default text-sm/lg scale is disabled.">
          <div className="overflow-hidden rounded-card border border-border bg-surface">
            {typeScale.map((type) => (
              <div key={type.token} className="grid gap-2 border-b border-border p-4 last:border-b-0 md:grid-cols-[12rem_1fr]">
                <div>
                  <p className="font-mono text-caption text-primary">{type.token}</p>
                  <p className="text-helper text-ink-muted">
                    {type.role} · {type.spec}
                  </p>
                </div>
                <p className={`${type.token} min-w-0 truncate text-ink`}>{type.sample}</p>
              </div>
            ))}
          </div>
        </DemoSection>

        <DemoSection id="buttons" title="Buttons" description="Use primary once per view. Festive for celebratory CTAs, danger for destructive actions. Use ButtonLink for navigation.">
          <Demo title="Variants">
            {buttonVariants.map((variant) => (
              <Button key={variant} variant={variant}>
                {variant[0]!.toUpperCase() + variant.slice(1)}
              </Button>
            ))}
          </Demo>
          <Demo title="Sizes & icons">
            <Button size="sm">Small</Button>
            <Button size="md" leftIcon={<Plus className="size-4" aria-hidden="true" />}>
              Medium
            </Button>
            <Button size="lg" variant="festive" leftIcon={<Gift className="size-4" aria-hidden="true" />}>
              Large festive
            </Button>
            <Tooltip content="Share event">
              <Button size="icon" variant="outline" aria-label="Share event">
                <Share2 className="size-4" aria-hidden="true" />
              </Button>
            </Tooltip>
          </Demo>
          <Demo title="States">
            <Button isLoading>Saving</Button>
            <Button disabled>Disabled</Button>
            <ButtonLink to="/" variant="outline">
              Link button
            </ButtonLink>
          </Demo>
        </DemoSection>

        <DemoSection id="forms" title="Form controls" description="Every control renders a real <label>, wires hints and errors with aria-describedby and announces errors. Use useZodForm for validation.">
          <div className="grid gap-6 md:grid-cols-2">
            <TextField label="Full name" placeholder="Jamie Doe" autoComplete="name" />
            <TextField label="Search events" hideLabel placeholder="Search events…" leading={<Search aria-hidden="true" />} type="search" />
            <TextField label="Email" type="email" required error="Enter a valid email address" defaultValue="jamie@" />
            <TextField label="Nickname" optional hint="Shown on the Christmas Wall." disabled defaultValue="Read only" />
            <SelectField
              label="Currency"
              placeholder="Choose a currency"
              options={[
                { value: 'EUR', label: 'Euro (EUR)' },
                { value: 'GBP', label: 'Pound sterling (GBP)' },
                { value: 'USD', label: 'US dollar (USD)' },
                { value: 'INR', label: 'Indian rupee (INR)' },
              ]}
            />
            <TextareaField label="Message to participants" maxLength={280} showCount hint="Keep it short and friendly." />
            <DateTimeField label="Wishlist deadline" mode="date" required />
            <DateTimeField label="Draw time" mode="time" />
            <DateTimeField label="Exchange starts" mode="datetime" hint="Uses the event’s time zone." />
            <div className="flex flex-col">
              <Checkbox label="Allow participants to suggest exclusions" description="Organizers still approve them." defaultChecked />
              <Checkbox label="Send reminder emails" />
            </div>
          </div>
          <div className="grid gap-6 md:grid-cols-2">
            <FileUpload label="Event cover images" value={images} onChange={setImages} accept="image/png,image/jpeg,image/webp" multiple maxFiles={4} maxSizeBytes={5 * 1024 * 1024} hint="PNG, JPG or WebP, up to 5 MB each." />
            <FileUpload label="Attachment" variant="file" value={files} onChange={setFiles} accept=".pdf" maxSizeBytes={2 * 1024 * 1024} hint="PDF up to 2 MB." />
          </div>
          <Demo title="React Hook Form + Zod" className="block">
            <FormExample />
          </Demo>
        </DemoSection>

        <DemoSection id="overlays" title="Dialogs, menus & tooltips" description="Native <dialog> for modals and drawers (focus trap, Escape, focus return). Menus follow the WAI-ARIA menu-button pattern.">
          <Demo title="Overlays">
            <Button variant="outline" onClick={() => setDialogOpen(true)}>
              Open dialog
            </Button>
            <Button variant="danger" onClick={() => setConfirmOpen(true)} leftIcon={<Trash2 className="size-4" aria-hidden="true" />}>
              Delete event
            </Button>
            <Button variant="outline" onClick={() => setDrawerOpen(true)}>
              Open drawer
            </Button>
            <DropdownMenu
              align="start"
              items={[
                { label: 'Edit event', icon: <Pencil aria-hidden="true" />, onSelect: () => toast.info('Edit selected') },
                { label: 'Duplicate', icon: <Copy aria-hidden="true" />, onSelect: () => toast.info('Duplicate selected') },
                { label: 'Settings', icon: <Settings aria-hidden="true" />, disabled: true },
                { type: 'separator' },
                { label: 'Delete', icon: <Trash2 aria-hidden="true" />, tone: 'danger', onSelect: () => setConfirmOpen(true) },
              ]}
              trigger={(props) => (
                <Button variant="secondary" {...props}>
                  Actions menu
                </Button>
              )}
            />
            <Tooltip content="Only you can see your assignment" side="bottom">
              <Button variant="ghost" size="icon" aria-label="About assignments">
                <Info className="size-5" aria-hidden="true" />
              </Button>
            </Tooltip>
          </Demo>
          <Dialog
            open={dialogOpen}
            onClose={() => setDialogOpen(false)}
            title="Invite participants"
            description="Send invitations by email. People can also join with your event link."
            footer={
              <>
                <Button variant="outline" onClick={() => setDialogOpen(false)}>
                  Cancel
                </Button>
                <Button
                  onClick={() => {
                    setDialogOpen(false)
                    toast.success('Invitations queued', 'This is a demo — nothing was sent.')
                  }}
                >
                  Send invitations
                </Button>
              </>
            }
          >
            <TextareaField label="Email addresses" hint="Separate addresses with commas." rows={3} />
          </Dialog>
          <ConfirmDialog
            open={confirmOpen}
            onClose={() => setConfirmOpen(false)}
            tone="danger"
            title="Delete this event?"
            description="Participants, wishlists and assignments for this event will be permanently removed. This cannot be undone."
            confirmLabel="Delete event"
            isPending={confirmPending}
            onConfirm={() => {
              setConfirmPending(true)
              window.setTimeout(() => {
                setConfirmPending(false)
                setConfirmOpen(false)
                toast.success('Demo complete', 'Nothing was deleted.')
              }, 900)
            }}
          />
          <Drawer open={drawerOpen} onClose={() => setDrawerOpen(false)} title="Filters" side="right">
            <div className="flex flex-col gap-4 p-4">
              <SelectField label="Status" options={[{ value: 'all', label: 'All events' }, { value: 'active', label: 'Active' }]} />
              <Checkbox label="Only events I organize" />
              <Button onClick={() => setDrawerOpen(false)}>Apply</Button>
            </div>
          </Drawer>
        </DemoSection>

        <DemoSection id="data" title="Cards & data display" description="Cards group content; interactive cards lift on hover. Badges always carry text, never colour alone.">
          <Demo title="Card variants" className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {cardVariants.map((variant) => (
              <Card key={variant} variant={variant}>
                <p className="text-subheading">{variant}</p>
                <p className={variant === 'inverse' ? 'text-body-sm text-green-100' : 'text-body-sm text-ink-muted'}>Card variant “{variant}”.</p>
              </Card>
            ))}
            <Card interactive>
              <CardHeader icon={<Heart aria-hidden="true" />} title="Interactive" description="Hover me" />
            </Card>
          </Demo>
          <Demo title="Composed card" className="max-w-md">
            <Card>
              <CardHeader icon={<CalendarPlus aria-hidden="true" />} title="Office gift exchange" description="Example card layout" action={<Badge tone="success" dot>Active</Badge>} />
              <ProgressBar label="Wishlists complete" value={7} max={12} showValue size="sm" />
              <CardFooter>
                <Button variant="ghost" size="sm">
                  Details
                </Button>
                <Button size="sm">Manage</Button>
              </CardFooter>
            </Card>
          </Demo>
          <Demo title="Badges">
            {badgeTones.map((tone) => (
              <Badge key={tone} tone={tone} dot>
                {tone}
              </Badge>
            ))}
            <Badge tone="gold" size="sm">
              small
            </Badge>
          </Demo>
          <Demo title="Avatars">
            <Avatar name="Alex Morgan" size="xs" />
            <Avatar name="Priya Shah" size="sm" status="online" />
            <Avatar name="Sam Lee" size="md" />
            <Avatar name="Jordan Kim" size="lg" status="offline" />
            <Avatar size="lg" />
            <Avatar anonymous size="xl" />
            <AvatarGroup people={[{ name: 'Alex Morgan' }, { name: 'Priya Shah' }, { name: 'Sam Lee' }, { name: 'Jordan Kim' }, { name: 'Taylor Fox' }, { name: 'Robin Ng' }]} />
          </Demo>
          <Demo title="Stat cards" className="grid gap-4 sm:grid-cols-3">
            <StatCard label="Participants" value={12} icon={<Users aria-hidden="true" />} description="Example value" />
            <StatCard label="No data yet" value={null} icon={<Gift aria-hidden="true" />} description="null renders an em dash" />
            <StatCard label="Loading" value={null} isLoading icon={<Bell aria-hidden="true" />} />
          </Demo>
          <Demo title="Table + pagination (example rows)" className="flex flex-col gap-4">
            <Table caption="Participants" hideCaption>
              <TableHead>
                <tr>
                  <TableHeaderCell>Name</TableHeaderCell>
                  <TableHeaderCell>Status</TableHeaderCell>
                  <TableHeaderCell>Wishlist</TableHeaderCell>
                  <TableHeaderCell className="text-right">
                    <span className="sr-only">Actions</span>
                  </TableHeaderCell>
                </tr>
              </TableHead>
              <TableBody>
                {exampleRows.map((row) => (
                  <TableRow key={row.name}>
                    <TableCell>
                      <span className="flex items-center gap-3">
                        <Avatar name={row.name} size="sm" />
                        <span className="font-medium">{row.name}</span>
                      </span>
                    </TableCell>
                    <TableCell>
                      <Badge tone={row.tone} dot>
                        {row.status}
                      </Badge>
                    </TableCell>
                    <TableCell className="text-ink-muted">{row.wishlist}</TableCell>
                    <TableCell className="text-right">
                      <Button variant="ghost" size="icon-sm" aria-label={`Edit ${row.name}`}>
                        <Pencil className="size-4" aria-hidden="true" />
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
            <Pagination page={page} totalPages={12} onPageChange={setPage} totalItems={234} pageSize={20} />
          </Demo>
        </DemoSection>

        <DemoSection id="navigation" title="Tabs & pagination" description="Tabs switch views inside a page (arrow keys move between tabs). For route navigation use nav links.">
          <Demo title="Underline" className="block">
            <Tabs defaultValue="overview">
              <TabList label="Event sections">
                <Tab value="overview">Overview</Tab>
                <Tab value="participants" icon={<Users aria-hidden="true" />}>
                  Participants
                </Tab>
                <Tab value="wishlists">Wishlists</Tab>
                <Tab value="settings" disabled>
                  Settings
                </Tab>
              </TabList>
              <TabPanel value="overview">
                <p className="text-body-sm text-ink-muted">Overview panel.</p>
              </TabPanel>
              <TabPanel value="participants">
                <p className="text-body-sm text-ink-muted">Participants panel.</p>
              </TabPanel>
              <TabPanel value="wishlists">
                <p className="text-body-sm text-ink-muted">Wishlists panel.</p>
              </TabPanel>
            </Tabs>
          </Demo>
          <Demo title="Pills" className="block">
            <Tabs defaultValue="week" variant="pills">
              <TabList label="Period">
                <Tab value="week">Week</Tab>
                <Tab value="month">Month</Tab>
                <Tab value="season">Season</Tab>
              </TabList>
            </Tabs>
          </Demo>
        </DemoSection>

        <DemoSection id="feedback" title="Feedback & states" description="Every data view handles loading, empty, error and success. Toasts confirm actions; they never carry the only copy of important information.">
          <Demo title="Toasts">
            <Button variant="outline" onClick={() => toast.success('Wishlist saved', 'Your Secret Santa can now see it.')}>
              Success
            </Button>
            <Button variant="outline" onClick={() => toast.error('Could not save', 'Check your connection and try again.')}>
              Error
            </Button>
            <Button variant="outline" onClick={() => toast.show({ title: 'Draw scheduled', description: 'Names will be drawn on 1 December.', tone: 'warning' })}>
              Warning
            </Button>
            <Button variant="outline" onClick={() => toast.info('New announcement')}>
              Info
            </Button>
          </Demo>
          <Demo title="Loading" className="grid gap-4 md:grid-cols-3">
            <SkeletonGroup>
              <SkeletonCard />
            </SkeletonGroup>
            <SkeletonGroup>
              <SkeletonList rows={3} />
            </SkeletonGroup>
            <div className="flex flex-col gap-4 rounded-card border border-border bg-surface p-5">
              <SkeletonGroup>
                <SkeletonText lines={2} />
              </SkeletonGroup>
              <LoadingState label="Loading events…" />
              <span className="flex gap-3">
                <Spinner size="sm" />
                <Spinner />
                <Spinner size="lg" />
              </span>
            </div>
          </Demo>
          <Demo title="Empty & error" className="grid gap-4 md:grid-cols-2">
            <EmptyState
              icon={<Heart aria-hidden="true" />}
              title="Your wishlist is empty"
              description="Add a few ideas so your Secret Santa knows what you’d love."
              action={<Button leftIcon={<Plus className="size-4" aria-hidden="true" />}>Add an item</Button>}
            />
            <div className="flex flex-col gap-4">
              <ErrorState error={new ApiClientError({ status: 503, code: 'NETWORK_ERROR', message: 'Unable to reach the server', requestId: 'demo-1234' })} onRetry={() => toast.info('Retrying…')} />
              <ErrorState title="Payment failed" description="Inline error without retry." />
            </div>
          </Demo>
          <Demo title="Progress" className="flex max-w-xl flex-col gap-5">
            <ProgressBar label="Event setup" value={progress} showValue />
            <ProgressBar label="Uploading" tone="gold" />
            <div className="flex gap-2">
              <Button size="sm" variant="outline" onClick={() => setProgress((value) => Math.max(0, value - 20))}>
                −20%
              </Button>
              <Button size="sm" variant="outline" onClick={() => setProgress((value) => Math.min(100, value + 20))}>
                +20%
              </Button>
            </div>
          </Demo>
          <Demo title="Stepper" className="block">
            <Stepper
              currentIndex={2}
              steps={[
                { id: 'setup', label: 'Setup', description: 'Dates & budget' },
                { id: 'invite', label: 'Invitations' },
                { id: 'wishlists', label: 'Wishlists' },
                { id: 'draw', label: 'Draw' },
                { id: 'reveal', label: 'Reveal' },
              ]}
            />
          </Demo>
        </DemoSection>

        <DemoSection id="festive" title="Festive details" description="Festivity is an accent, not a theme: one gift-reveal moment, a gold glow, static ornaments. No continuous animation.">
          <div className="grid gap-6 md:grid-cols-2">
            <Card variant="festive" className="overflow-hidden">
              <GiftReveal key={revealKey} label="Reveal your giftee">
                <div className="flex flex-col items-center gap-3 text-center">
                  <Avatar name="Sam Lee" size="xl" />
                  <p className="eyebrow text-gold-ink">You are Secret Santa for</p>
                  <p className="text-heading">Sam Lee</p>
                  <Button size="sm" variant="ghost" onClick={() => setRevealKey((key) => key + 1)}>
                    Replay
                  </Button>
                </div>
              </GiftReveal>
            </Card>
            <Card variant="inverse" padding="lg" className="relative min-h-64 overflow-hidden">
              <FestiveBackdrop tone="dark" />
              <div className="relative">
                <p className="text-heading">Static ornaments</p>
                <p className="mt-1 text-body-sm text-green-100">FestiveBackdrop: decorative SVG, aria-hidden, zero runtime cost.</p>
              </div>
            </Card>
          </div>
          <RibbonDivider />
        </DemoSection>

        <DemoSection id="layout" title="Layout & breakpoints" description="Mobile-first. Content is constrained by container-page (max 80rem, responsive gutters).">
          <Table caption="Breakpoints" hideCaption>
            <TableHead>
              <tr>
                <TableHeaderCell>Name</TableHeaderCell>
                <TableHeaderCell>Min width</TableHeaderCell>
                <TableHeaderCell>Behaviour</TableHeaderCell>
              </tr>
            </TableHead>
            <TableBody>
              {breakpoints.map((bp) => (
                <TableRow key={bp.name}>
                  <TableCell className="font-mono">{bp.name}</TableCell>
                  <TableCell>{bp.min}</TableCell>
                  <TableCell className="text-ink-muted">{bp.usage}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
          <Demo title="Layout previews">
            <ButtonLink to="/app" variant="outline">
              Participant layout
            </ButtonLink>
            <ButtonLink to="/organizer" variant="outline">
              Organizer layout
            </ButtonLink>
            <ButtonLink to="/organizer/events/preview" variant="outline">
              Event management
            </ButtonLink>
            <ButtonLink to="/admin/analytics" variant="outline">
              Admin analytics
            </ButtonLink>
          </Demo>
        </DemoSection>
      </div>
    </div>
  )
}
