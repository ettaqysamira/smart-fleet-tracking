import { useStore } from '../store'

const statuses = [
  { key: 'actif', label: 'Actif', color: '#28a779' },
  { key: 'maintenance', label: 'Maintenance', color: '#f59e0b' },
  { key: 'hors-ligne', label: 'Hors ligne', color: '#8995a4' },
  { key: 'quarantaine', label: 'Quarantaine', color: '#e05b43' },
]

export function DesignSystemPage() {
  const { companyId, vehicleStatuses, routeColors } = useStore()

  return (
    <section className="design-system-page">
      <h1>Design System — Smart Fleet</h1>
      <h2>États véhicule</h2>
      <div className="grid grid-cols-2 gap-3">{statuses.map((status) => <div key={status.key} className="vehicule-badge" style={{ borderColor: status.color, color: status.color }}>{status.label}</div>)}</div>
      <h2>Palette des routes</h2>
      <div className="grid grid-cols-2 gap-3">{Object.entries(routeColors).map(([routeId, color]) => <div key={routeId} className="p-3 rounded border" style={{ borderColor: color, color }}>{routeId}</div>)}</div>
      <h2>États stockés</h2>
      <p>Entreprise : {companyId ?? 'non définie'}</p>
      <ul>{Object.entries(vehicleStatuses).map(([id, status]) => <li key={id}>{id} : {status}</li>)}</ul>
    </section>
  )
}
