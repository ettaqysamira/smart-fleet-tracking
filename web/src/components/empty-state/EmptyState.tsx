import { AlertCircle, Route, Truck } from 'lucide-react'
import { type EmptyStateProps } from '../types'

export function EmptyState({ iconName, title, description }: EmptyStateProps) {
  const Icon = iconName === 'truck' ? Truck : iconName === 'alert-circle' ? AlertCircle : Route

  return (
    <div className="empty-state">
      <div className="empty-state-icon"><Icon size={42} strokeWidth={1.5} /></div>
      <h2 className="empty-state-title">{title}</h2>
      <p className="empty-state-desc">{description}</p>
    </div>
  )
}
