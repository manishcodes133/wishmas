import { PageHeader } from '@/components/layout/PageHeader'
import { SystemStatusCard } from '@/features/system/components/SystemStatusCard'

export function AdminSystemPage() {
  return (
    <>
      <PageHeader title="System" description="Backend connectivity and dependency health." />
      <div className="max-w-xl">
        <SystemStatusCard />
      </div>
    </>
  )
}
