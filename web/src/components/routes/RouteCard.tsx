import { ArrowUpRight } from 'lucide-react'
import { type RouteCardProps } from '../types'

export function RouteCard({ route, onSelect }: RouteCardProps) {
  return (
    <button type="button" className="kpi-card group hover:border-primary transition-colors cursor-pointer" onClick={() => onSelect?.(route)}>
      <div className="flex items-start justify-between">
        <div>
          <h3 className="kpi-value font-medium">{route.name}</h3>
          {(route.origin || route.destination) && <p className="kpi-label text-sm">{route.origin ?? '—'} → {route.destination ?? '—'}</p>}
        </div>
        {route.distance !== undefined && <span className="badge badge--primary">{route.distance} km</span>}
      </div>
      <div className="mt-2 text-left"><p className="kpi-label text-xs text-muted">Temps : {route.duration ?? '—'} min</p><p className="kpi-label text-xs text-muted">Coût : {route.cost ?? '—'} MAD</p><p className="kpi-label text-xs text-muted">Score J(r) : {route.score?.toFixed(2) ?? '—'}</p></div>
      <ArrowUpRight size={14} />
    </button>
  )
}
