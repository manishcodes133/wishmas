import type { LucideIcon } from 'lucide-react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { PageHeader, type Breadcrumb } from '@/components/layout/PageHeader'

export interface ModulePlaceholderPageProps {
  title: string
  description?: string
  icon: LucideIcon
  breadcrumbs?: Breadcrumb[]
  /** Rendered inside a layout that already has the page h1. */
  nested?: boolean
}

/**
 * Stands in for a navigation destination whose module is not built yet, so every link in the
 * layouts resolves to a real, consistently styled page. Replaced module by module.
 */
export function ModulePlaceholderPage({ title, description, icon: Icon, breadcrumbs, nested }: ModulePlaceholderPageProps) {
  return (
    <>
      <PageHeader title={title} description={description} breadcrumbs={breadcrumbs} level={nested ? 'h2' : 'h1'} />
      <EmptyState
        icon={<Icon aria-hidden="true" />}
        title={`${title} is on its way`}
        description="This part of Wishmas is being built and will appear here in an upcoming release."
      />
    </>
  )
}
