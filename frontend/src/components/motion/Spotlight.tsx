import { useRef, type HTMLAttributes } from 'react'
import { cn } from '@/lib/cn'

/** Wrapper whose `spotlight` glow follows the pointer, with a slight 3D tilt on fine pointers. */
export function Spotlight({ className, children, tilt = false, ...props }: HTMLAttributes<HTMLDivElement> & { tilt?: boolean }) {
  const ref = useRef<HTMLDivElement>(null)
  return (
    <div
      ref={ref}
      {...props}
      className={cn('spotlight transition-transform duration-200 ease-festive will-change-transform', className)}
      onPointerMove={(event) => {
        const el = ref.current
        if (!el || event.pointerType === 'touch') return
        const rect = el.getBoundingClientRect()
        const px = (event.clientX - rect.left) / rect.width
        const py = (event.clientY - rect.top) / rect.height
        el.style.setProperty('--mx', `${px * 100}%`)
        el.style.setProperty('--my', `${py * 100}%`)
        if (tilt) el.style.transform = `perspective(900px) rotateX(${(0.5 - py) * 5}deg) rotateY(${(px - 0.5) * 6}deg) translateY(-2px)`
      }}
      onPointerLeave={() => {
        if (ref.current) ref.current.style.transform = ''
      }}
    >
      {children}
    </div>
  )
}
