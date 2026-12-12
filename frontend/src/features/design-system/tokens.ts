/** Token reference rendered by the design-system gallery. Source of truth: src/index.css @theme. */

export interface ColorToken {
  name: string
  className: string
  hex: string
  usage: string
}

export const brandColors: ColorToken[] = [
  { name: 'primary', className: 'bg-primary', hex: '#14532D', usage: 'Primary actions, active navigation, key headings' },
  { name: 'secondary', className: 'bg-secondary', hex: '#166534', usage: 'Secondary emphasis, icons, success' },
  { name: 'accent', className: 'bg-accent', hex: '#B91C1C', usage: 'Festive CTAs, destructive actions, danger' },
  { name: 'gold', className: 'bg-gold', hex: '#D4AF37', usage: 'Decoration, highlights, glow — not for text' },
  { name: 'background', className: 'bg-background', hex: '#F8FAF5', usage: 'Page background' },
  { name: 'surface', className: 'bg-surface', hex: '#FFFFFF', usage: 'Cards, dialogs, inputs' },
  { name: 'ink', className: 'bg-ink', hex: '#17251D', usage: 'Primary text' },
  { name: 'ink-muted', className: 'bg-ink-muted', hex: '#647067', usage: 'Secondary text, helper text' },
]

export const supportColors: ColorToken[] = [
  { name: 'surface-muted', className: 'bg-surface-muted', hex: '#EEF2EC', usage: 'Subtle fills, hovers' },
  { name: 'border', className: 'bg-border', hex: '#DFE5DC', usage: 'Dividers, card borders' },
  { name: 'border-strong', className: 'bg-border-strong', hex: '#C6CFC4', usage: 'Input borders' },
  { name: 'primary-soft', className: 'bg-primary-soft', hex: '#F0F7F2', usage: 'Selected/hover tint' },
  { name: 'gold-ink', className: 'bg-gold-ink', hex: '#725A1B', usage: 'Gold-toned text (AA on light)' },
  { name: 'success', className: 'bg-success', hex: '#166534', usage: 'Success states' },
  { name: 'warning', className: 'bg-warning', hex: '#725A1B', usage: 'Warnings' },
  { name: 'danger', className: 'bg-danger', hex: '#B91C1C', usage: 'Errors' },
  { name: 'info', className: 'bg-info', hex: '#1D4ED8', usage: 'Informational' },
  { name: 'surface-inverse', className: 'bg-surface-inverse', hex: '#0F3D22', usage: 'Footer, dark bands' },
]

export const typeScale = [
  { token: 'text-display', role: 'Display', sample: 'Thoughtful gifting', spec: '40–64px · 700 · 1.05', element: 'Hero headline' },
  { token: 'text-title', role: 'Page heading', sample: 'Organizer dashboard', spec: '28–36px · 700 · 1.15', element: 'h1 on app pages' },
  { token: 'text-heading', role: 'Section heading', sample: 'Upcoming events', spec: '24px · 600 · 1.25', element: 'h2' },
  { token: 'text-subheading', role: 'Subheading', sample: 'Wishlist deadline', spec: '18px · 600 · 1.4', element: 'h3, card titles' },
  { token: 'text-body-lg', role: 'Body large', sample: 'Lead paragraphs and intros.', spec: '18px · 400 · 1.65', element: 'Intro copy' },
  { token: 'text-body', role: 'Body', sample: 'Default reading text for content.', spec: '16px · 400 · 1.6', element: 'p' },
  { token: 'text-body-sm', role: 'Body small', sample: 'Dense UI text, tables, descriptions.', spec: '14px · 400 · 1.5', element: 'UI text' },
  { token: 'text-label', role: 'Label', sample: 'Event name', spec: '14px · 500 · 1.25', element: 'Form labels, buttons' },
  { token: 'text-helper', role: 'Helper', sample: 'Shown to participants after the draw.', spec: '13px · 400 · 1.4', element: 'Hints, errors' },
  { token: 'text-caption', role: 'Caption', sample: 'Updated 2 minutes ago', spec: '12px · 500 · 1.35', element: 'Metadata' },
  { token: 'eyebrow', role: 'Eyebrow', sample: 'How it works', spec: '12px · 600 · uppercase', element: 'Above headings' },
] as const

export const breakpoints = [
  { name: 'base', min: '0', usage: 'Phones: single column, drawer + bottom nav' },
  { name: 'sm', min: '640px', usage: 'Large phones / small tablets: 2-column grids' },
  { name: 'md', min: '768px', usage: 'Tablets: public header nav appears' },
  { name: 'lg', min: '1024px', usage: 'Laptops: app sidebar appears, bottom nav hides' },
  { name: 'xl', min: '1280px', usage: 'Desktops: 4-column dashboards; content max 80rem' },
]
