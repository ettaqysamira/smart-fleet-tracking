import { useCallback, useEffect, useMemo, useState } from 'react'
import {
  AlertTriangle,
  ArrowUpRight,
  Bell,
  Check,
  ChevronDown,
  CircleHelp,
  Clock3,
  Fuel,
  Gauge,
  LayoutDashboard,
  ListFilter,
  Menu,
  MessageSquareText,
  MoreHorizontal,
  Navigation,
  Package,
  Plus,
  RefreshCw,
  Route,
  Search,
  Settings,
  ShieldCheck,
  SlidersHorizontal,
  Truck,
  Users,
  X,
  Zap,
  type LucideIcon,
} from 'lucide-react'
import { OSM_CENTER, telemetryState, useTrackingFeed, worldPixel, type TelemetryState } from './tracking'
import { useMapLibreFleetMap, type FleetRouteState } from './maplibre-fleet-map'
import { SectionView, type CreateDriverInput, type CreateVehicleInput, type SectionDriver, type VehicleRecordStatus } from './section-views'
import { vehiclePhotos } from './fleet-media'
import './App.css'

type TruckStatus = 'En route' | 'À l’arrêt' | 'À risque'
type Filter = 'Tous' | TruckStatus
type RouteEndpoint = { lat: number; lon: number; label: string }
type RoutePlan = { start: RouteEndpoint; end: RouteEndpoint; stops?: RouteEndpoint[] }

type FleetTruck = {
  id: string
  deviceId: string
  name: string
  brand?: string
  model?: string
  year?: number | null
  databaseStatus?: VehicleRecordStatus
  profileId?: number | null
  databaseDeviceId?: number | null
  driver: string
  initials: string
  photo?: string
  vehiclePhoto?: string
  route: string
  origin: string
  destination: string
  eta: string
  status: TruckStatus
  speed: number
  fuel: number
  temperature: number
  lat: number
  lon: number
  tripId?: number | null
  stops?: RouteEndpoint[]
  start: RouteEndpoint
  end: RouteEndpoint
  position: { top: string; left: string }
  heading?: number
  simulated: boolean
  source: string
  simulationProgressPct?: number
  updatedAt?: string | null
  routeProgressPct?: number
  routeDistanceRemainingKm?: number | null
  hasBackendPosition?: boolean
  telemetryState?: TelemetryState
  recordedAt?: string | null
  receivedAt?: string | null
}

type FleetManifestPoint = RouteEndpoint & { id: string }
type FleetManifestVehicle = {
  id: string
  deviceId: string
  name: string
  driver: string
  initials: string
  status: TruckStatus
  eta: string
  speedKmh: number
  fuelPct: number
  temperatureC: number
  heading?: number
  route: { departure: FleetManifestPoint; stops: FleetManifestPoint[]; arrival: FleetManifestPoint }
  position: { lat: number; lon: number }
  simulationProgressPct?: number
  progress?: number
  updatedAt?: string
  source: string
  simulated: boolean
}
type FleetManifest = { schemaVersion: number; companyId: number; refreshIntervalSeconds: number; vehicles: FleetManifestVehicle[] }

type NavItem = { label: string; icon: LucideIcon; badge?: string }

function mapPosition(lat: number, lon: number) {
  const point = worldPixel(lat, lon)
  const center = worldPixel(OSM_CENTER.lat, OSM_CENTER.lon)
  return { left: `calc(50% + ${Math.round((point.x - center.x) * 0.78)}px)`, top: `calc(50% + ${Math.round((point.y - center.y) * 0.78)}px)` }
}

function formatLastUpdate(iso: string | null, now: number) {
  if (!iso) return 'En attente de données'
  const elapsedSeconds = Math.max(0, Math.floor((now - Date.parse(iso)) / 1000))
  return elapsedSeconds <= 1 ? 'Mise à jour à l’instant' : `Mise à jour il y a ${elapsedSeconds} s`
}

function formatRouteDistance(distanceKm: number) {
  return distanceKm < 10 ? `${distanceKm.toFixed(1)} km` : `${Math.round(distanceKm)} km`
}

function formatRouteDuration(durationMin: number) {
  const minutes = Math.max(1, Math.round(durationMin))
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  return hours ? `${hours} h ${rest.toString().padStart(2, '0')} min` : `${rest} min`
}

type RoutePoint = [number, number]

function pointDistanceKm(a: RoutePoint, b: RoutePoint) {
  const earthRadiusKm = 6371
  const latitudeA = (a[0] * Math.PI) / 180
  const latitudeB = (b[0] * Math.PI) / 180
  const deltaLatitude = ((b[0] - a[0]) * Math.PI) / 180
  const deltaLongitude = ((b[1] - a[1]) * Math.PI) / 180
  const value = Math.sin(deltaLatitude / 2) ** 2 + Math.cos(latitudeA) * Math.cos(latitudeB) * Math.sin(deltaLongitude / 2) ** 2
  return earthRadiusKm * 2 * Math.atan2(Math.sqrt(value), Math.sqrt(1 - value))
}

function routeLengthKm(points: RoutePoint[]) {
  return points.slice(1).reduce((total, point, index) => total + pointDistanceKm(points[index], point), 0)
}

function routeBearing(a: RoutePoint, b: RoutePoint) {
  const latitude = (a[0] * Math.PI) / 180
  const deltaLongitude = ((b[1] - a[1]) * Math.PI) / 180
  const y = Math.sin(deltaLongitude) * Math.cos((b[0] * Math.PI) / 180)
  const x = Math.cos(latitude) * Math.sin((b[0] * Math.PI) / 180) - Math.sin(latitude) * Math.cos((b[0] * Math.PI) / 180) * Math.cos(deltaLongitude)
  return ((Math.atan2(y, x) * 180) / Math.PI + 360) % 360
}

function routePointAtProgress(points: RoutePoint[], progress: number) {
  if (points.length < 2) return { lat: points[0]?.[0] ?? 0, lon: points[0]?.[1] ?? 0, heading: 0 }
  const totalDistance = routeLengthKm(points)
  const targetDistance = totalDistance * Math.min(0.999, Math.max(0, progress))
  let travelled = 0
  for (let index = 1; index < points.length; index += 1) {
    const start = points[index - 1]
    const end = points[index]
    const segmentDistance = pointDistanceKm(start, end)
    if (travelled + segmentDistance >= targetDistance) {
      const ratio = segmentDistance === 0 ? 0 : (targetDistance - travelled) / segmentDistance
      return {
        lat: start[0] + (end[0] - start[0]) * ratio,
        lon: start[1] + (end[1] - start[1]) * ratio,
        heading: routeBearing(start, end),
      }
    }
    travelled += segmentDistance
  }
  const last = points[points.length - 1]
  return { lat: last[0], lon: last[1], heading: routeBearing(points[points.length - 2], last) }
}

function nearestRouteProgress(points: RoutePoint[], target: RoutePoint) {
  if (points.length < 2) return 0
  const totalDistance = routeLengthKm(points)
  if (totalDistance <= 0) return 0
  let travelled = 0
  let nearestProgress = 0
  let nearestDistance = Number.POSITIVE_INFINITY
  for (let index = 1; index < points.length; index += 1) {
    const start = points[index - 1]
    const end = points[index]
    const latitudeScale = Math.cos((target[0] * Math.PI) / 180)
    const dx = (end[1] - start[1]) * latitudeScale
    const dy = end[0] - start[0]
    const px = (target[1] - start[1]) * latitudeScale
    const py = target[0] - start[0]
    const denominator = dx * dx + dy * dy
    const ratio = denominator === 0 ? 0 : Math.min(1, Math.max(0, (px * dx + py * dy) / denominator))
    const candidate: RoutePoint = [start[0] + (end[0] - start[0]) * ratio, start[1] + (end[1] - start[1]) * ratio]
    const distance = pointDistanceKm(candidate, target)
    if (distance < nearestDistance) {
      nearestDistance = distance
      nearestProgress = (travelled + pointDistanceKm(start, end) * ratio) / totalDistance
    }
    travelled += pointDistanceKm(start, end)
  }
  return Math.min(0.98, Math.max(0, nearestProgress))
}

const routePlans: Record<string, RoutePlan> = {
  'SF-214': { start: { lat: 33.5880, lon: -7.6120, label: 'Derb Omar' }, end: { lat: 33.5777, lon: -7.6372, label: 'EMSI Roudani' } },
  'SF-089': { start: { lat: 33.6047, lon: -7.6239, label: 'Port de Casablanca' }, end: { lat: 33.5900, lon: -7.6250, label: 'Maârif' } },
  'SF-301': { start: { lat: 33.6040, lon: -7.5400, label: 'Ain Sebaâ' }, end: { lat: 33.5777, lon: -7.6372, label: 'EMSI Roudani' } },
  'SF-117': { start: { lat: 33.5880, lon: -7.6120, label: 'Derb Omar' }, end: { lat: 33.6047, lon: -7.6239, label: 'Port de Casablanca' } },
  'SF-442': { start: { lat: 33.5900, lon: -7.6250, label: 'Maârif' }, end: { lat: 33.6040, lon: -7.5400, label: 'Ain Sebaâ' } },
  'SIM-000': { start: { lat: 33.5880, lon: -7.6120, label: 'Derb Omar' }, end: { lat: 33.5777, lon: -7.6372, label: 'EMSI Roudani' } },
  'SIM-001': { start: { lat: 33.6047, lon: -7.6239, label: 'Port de Casablanca' }, end: { lat: 33.5900, lon: -7.6250, label: 'Maârif' } },
  'SIM-002': { start: { lat: 33.6040, lon: -7.5400, label: 'Ain Sebaâ' }, end: { lat: 33.5777, lon: -7.6372, label: 'EMSI Roudani' } },
  'SIM-003': { start: { lat: 33.5880, lon: -7.6120, label: 'Derb Omar' }, end: { lat: 33.6047, lon: -7.6239, label: 'Port de Casablanca' } },
  'SIM-004': { start: { lat: 33.5900, lon: -7.6250, label: 'Maârif' }, end: { lat: 33.6040, lon: -7.5400, label: 'Ain Sebaâ' } },
}

function fallbackRoutePlan(lat: number, lon: number): RoutePlan {
  return {
    // Un appareil GPS inconnu n'a pas encore de mission départ/arrivée.
    // Ne jamais inventer deux points éloignés : cela peut tracer une fausse
    // ligne à travers la mer. La mission fournira les vrais endpoints.
    start: { lat, lon, label: 'Position GPS' },
    end: { lat, lon, label: 'Destination à affecter' },
  }
}

const baseTrucks: Array<Omit<FleetTruck, 'start' | 'end'>> = [
  { id: 'SF-214', deviceId: 'SIM-000', name: 'Atlas 214', driver: 'Youssef El Amrani', initials: 'YA', route: 'Derb Omar → EMSI Roudani', origin: 'Derb Omar', destination: 'EMSI Roudani', eta: '14:25', status: 'En route', speed: 41, fuel: 64, temperature: 18, lat: 33.5880, lon: -7.6120, position: mapPosition(33.5880, -7.6120), simulated: true, source: 'référence' },
  { id: 'SF-089', deviceId: 'SIM-001', name: 'Atlas 089', driver: 'Nadia Bennani', initials: 'NB', route: 'Port de Casablanca → Maârif', origin: 'Port de Casablanca', destination: 'Maârif', eta: '15:10', status: 'En route', speed: 32, fuel: 72, temperature: 16, lat: 33.6047, lon: -7.6239, position: mapPosition(33.6047, -7.6239), simulated: true, source: 'référence' },
  { id: 'SF-301', deviceId: 'SIM-002', name: 'Atlas 301', driver: 'Omar Chraibi', initials: 'OC', route: 'Ain Sebaâ → EMSI Roudani', origin: 'Ain Sebaâ', destination: 'EMSI Roudani', eta: '16:40', status: 'À risque', speed: 39, fuel: 31, temperature: 24, lat: 33.6040, lon: -7.5400, position: mapPosition(33.6040, -7.5400), simulated: true, source: 'référence' },
  { id: 'SF-117', deviceId: 'SIM-003', name: 'Atlas 117', driver: 'Salma Idrissi', initials: 'SI', route: 'Derb Omar → Port de Casablanca', origin: 'Derb Omar', destination: 'Port de Casablanca', eta: '13:55', status: 'À l’arrêt', speed: 0, fuel: 48, temperature: 19, lat: 33.5880, lon: -7.6120, position: mapPosition(33.5880, -7.6120), simulated: true, source: 'référence' },
  { id: 'SF-442', deviceId: 'SIM-004', name: 'Atlas 442', driver: 'Mehdi Tazi', initials: 'MT', route: 'Maârif → Ain Sebaâ', origin: 'Maârif', destination: 'Ain Sebaâ', eta: '18:05', status: 'En route', speed: 35, fuel: 83, temperature: 20, lat: 33.5900, lon: -7.6250, position: mapPosition(33.5900, -7.6250), simulated: true, source: 'référence' },
]

const trucks: FleetTruck[] = baseTrucks.map((truck, index) => ({
  ...truck,
  vehiclePhoto: vehiclePhotos[index % vehiclePhotos.length],
  ...(routePlans[truck.id] ?? fallbackRoutePlan(truck.lat, truck.lon)),
}))

const driverPhotos: Record<string, string> = {
  'SF-214': '/images/drivers/driver-ya.jpg',
  'SF-089': '/images/drivers/driver-nb.jpg',
  'SF-301': '/images/drivers/driver-oc.jpg',
  'SF-117': '/images/drivers/driver-si.jpg',
  'SF-442': '/images/drivers/driver-mt.jpg',
}

function trucksFromManifest(manifest: FleetManifest): FleetTruck[] {
  return manifest.vehicles.map((vehicle, index) => {
    const start = vehicle.route.departure
    const end = vehicle.route.arrival
    return {
      id: vehicle.id,
      deviceId: vehicle.deviceId,
      name: vehicle.name,
      driver: vehicle.driver,
      initials: vehicle.initials,
      photo: driverPhotos[vehicle.id],
      vehiclePhoto: vehiclePhotos[index % vehiclePhotos.length],
      route: `${start.label} → ${end.label}`,
      origin: start.label,
      destination: end.label,
      eta: vehicle.eta,
      status: vehicle.status,
      speed: vehicle.speedKmh,
      fuel: vehicle.fuelPct,
      temperature: vehicle.temperatureC,
      lat: vehicle.position.lat,
      lon: vehicle.position.lon,
      position: mapPosition(vehicle.position.lat, vehicle.position.lon),
      heading: vehicle.heading,
      simulationProgressPct: vehicle.simulationProgressPct ?? vehicle.progress,
      updatedAt: vehicle.updatedAt ?? null,
      simulated: vehicle.simulated,
      source: vehicle.source,
      stops: vehicle.route.stops,
      start,
      end,
    }
  })
}

const missionItems = [
  { type: 'Optimisation', title: 'Réaffecter la mission SF-301', meta: 'Arrivée estimée dépassée de 22 min', action: 'Réaffecter', icon: Route, tone: 'orange', truckId: 'SF-301' },
  { type: 'Maintenance', title: 'Contrôle préventif SF-117', meta: 'Inspection recommandée dans 36 km', action: 'Planifier', icon: ShieldCheck, tone: 'blue', truckId: 'SF-117' },
  { type: 'Conducteur', title: 'Valider le repos de Salma Idrissi', meta: 'Fenêtre réglementaire à confirmer', action: 'Vérifier', icon: Users, tone: 'purple', truckId: 'SF-117' },
]

function FleetMissionPanel({ fleet, selectedTruckId, onSelectTruck, onNotify }: { fleet: FleetTruck[]; selectedTruckId: string; onSelectTruck: (truckId: string) => void; onNotify: (message: string) => void }) {
  return <aside className="mission-panel panel fleet-mission-panel">
    <div className="panel-heading"><div><p className="panel-kicker">Opérations en cours</p><h2>Camions & missions <span className="heading-badge">{fleet.length}</span></h2></div><button className="icon-button" onClick={() => onNotify('Filtres de flotte ouverts')} aria-label="Filtrer les camions"><ListFilter size={16} /></button></div>
    <div className="fleet-quick-list" aria-label="Liste des camions">
      {fleet.map((truck) => <button className={`fleet-quick-row ${selectedTruckId === truck.id ? 'fleet-quick-row--selected' : ''}`} key={truck.id} onClick={() => onSelectTruck(truck.id)}>
        <span className={`fleet-quick-icon fleet-quick-icon--${truck.status === 'À risque' ? 'risk' : truck.status === 'À l’arrêt' ? 'stopped' : 'moving'}`}><Truck size={14} /></span>
        <span className="fleet-quick-copy"><strong>{truck.id} <i className={`fleet-status-dot fleet-status-dot--${truck.status === 'À risque' ? 'risk' : truck.status === 'À l’arrêt' ? 'stopped' : 'moving'}`} /></strong><small>{truck.name} · {truck.driver}</small><em>{truck.destination}</em></span>
        <span className="fleet-quick-speed">{truck.status === 'En route' ? `${Math.round(truck.speed)} km/h` : 'À l’arrêt'}</span>
      </button>)}
    </div>
    <div className="mission-section-heading"><span>Missions prioritaires</span><b>{missionItems.length}</b></div>
    <div className="mission-list">
      {missionItems.map((mission) => { const MissionIcon = mission.icon; return <article className="mission-card" key={mission.title}><div className={`mission-icon mission-icon--${mission.tone}`}><MissionIcon size={16} /></div><div className="mission-card-body"><div className="mission-type">{mission.type}<span> · il y a 8 min</span></div><h3>{mission.title}</h3><p>{mission.meta}</p><button onClick={() => { onSelectTruck(mission.truckId); onNotify(`${mission.action} : ${mission.truckId}`) }}>{mission.action} <ArrowUpRight size={13} /></button></div></article> })}
    </div>
    <button className="panel-link" onClick={() => onNotify('Toutes les missions sont affichées')}>Voir toutes les missions <ArrowUpRight size={14} /></button>
  </aside>
}

function MapStatusLegend({ fleet, filter, onSelect }: { fleet: FleetTruck[]; filter: Filter; onSelect: (filter: Filter) => void }) {
  const statuses: Filter[] = ['Tous', 'En route', 'À l’arrêt', 'À risque']
  return <div className="map-legend" aria-label="Filtrer les véhicules affichés sur la carte">
    {statuses.map((status) => {
      const count = status === 'Tous' ? fleet.length : fleet.filter((truck) => truck.status === status).length
      const tone = status === 'En route' ? 'green' : status === 'À risque' ? 'orange' : status === 'À l’arrêt' ? 'gray' : null
      const nextFilter = filter === status && status !== 'Tous' ? 'Tous' : status
      return <button className={`map-legend-filter ${filter === status ? 'map-legend-filter--active' : ''}`} key={status} aria-pressed={filter === status} onClick={() => onSelect(nextFilter)}>
        {tone && <i className={`dot dot--${tone}`} />}{status}<b>{count}</b>
      </button>
    })}
  </div>
}

const navSections: { label: string; items: NavItem[] }[] = [
  { label: 'Pilotage', items: [{ label: "Vue d'ensemble", icon: LayoutDashboard }, { label: 'Véhicules', icon: Truck, badge: '12' }, { label: 'Conducteurs', icon: Users }, { label: 'Suivi GPS', icon: Navigation }, { label: 'Alertes', icon: Bell, badge: '3' }] },
  { label: 'Performance', items: [{ label: 'Consommation', icon: Fuel }, { label: 'Optimisation', icon: Route }, { label: 'Rapports', icon: Package }, { label: 'Paramètres', icon: Settings }] },
]

const chartValues = [54, 61, 58, 72, 69, 82, 78, 91, 87, 96, 90, 98]

const recentAlerts = [
  { truckId: 'SF-214', title: 'Arrêt prolongé', meta: 'Arrêt détecté depuis 45 min', time: 'il y a 2 min', tone: 'orange' },
  { truckId: 'SF-301', title: 'Vitesse élevée', meta: 'Vitesse détectée : 92 km/h', time: 'il y a 5 min', tone: 'red' },
  { truckId: 'SF-442', title: 'Sortie de zone', meta: 'Écart de 420 m sur le trajet', time: 'il y a 10 min', tone: 'blue' },
]

type ReferenceDashboardProps = {
  fleet: FleetTruck[]
  activeVehicleCount: number
  inactiveVehicleCount: number
  selectedTruckId: string
  regionFilter: string
  onSelectTruck: (truckId: string) => void
  onRegionChange: (region: string) => void
  onNotify: (message: string) => void
}

export function ReferenceDashboardElements({ fleet, activeVehicleCount, inactiveVehicleCount, selectedTruckId, regionFilter, onSelectTruck, onRegionChange, onNotify }: ReferenceDashboardProps) {
  return <div className="reference-dashboard-elements">
    <section className="reference-stats-grid" aria-label="Résumé de la flotte">
      <article className="reference-stat-card panel"><div className="reference-stat-icon reference-stat-icon--green"><Truck size={18} /></div><div><strong>{fleet.length}</strong><span>Véhicules</span><em>↗ +2%</em></div></article>
      <article className="reference-stat-card panel"><div className="reference-stat-icon reference-stat-icon--blue"><Users size={18} /></div><div><strong>{fleet.length}</strong><span>Conducteurs</span><em>↗ +1%</em></div></article>
      <article className="reference-stat-card panel"><div className="reference-stat-icon reference-stat-icon--green"><Navigation size={18} /></div><div><strong>342 <small>km</small></strong><span>Distance planifiée</span><em>↗ +12%</em></div></article>
      <article className="reference-stat-card panel"><div className="reference-stat-icon reference-stat-icon--orange"><Fuel size={18} /></div><div><strong>120 <small>L</small></strong><span>Carburant estimé</span><em className="reference-stat-negative">↘ -5%</em></div></article>
    </section>

    <section className="reference-grid" aria-label="Détails de la flotte">
      <article className="recent-alerts-panel panel">
        <div className="reference-panel-heading"><div><p className="panel-kicker">Surveillance</p><h2>Alertes récentes</h2></div><button className="reference-link" onClick={() => onNotify('Toutes les alertes sont affichées')}>Tout voir <ArrowUpRight size={13} /></button></div>
        <div className="reference-alert-list">{recentAlerts.map((alert) => <button className="reference-alert" key={alert.truckId} onClick={() => onSelectTruck(alert.truckId)}><span className={`reference-alert-icon reference-alert-icon--${alert.tone}`}><AlertTriangle size={15} /></span><span><strong>{alert.truckId}</strong><b>{alert.title}</b><small>{alert.meta}</small><em>{alert.time}</em></span><ArrowUpRight size={14} /></button>)}</div>
      </article>

      <article className="vehicle-list-panel panel">
        <div className="reference-panel-heading"><div><p className="panel-kicker">Dernières positions</p><h2>Tous les véhicules <small>· 30 dernières min</small></h2></div><select value={regionFilter} onChange={(event) => onRegionChange(event.target.value)} aria-label="Filtrer par région"><option>Toutes les régions</option><option>Casablanca</option><option>Rabat</option><option>Marrakech</option></select></div>
        <div className="reference-vehicle-list">{fleet.map((truck) => <div className={`reference-vehicle ${selectedTruckId === truck.id ? 'reference-vehicle--selected' : ''}`} key={truck.id}><div className="reference-vehicle-avatar">{truck.initials}</div><div className="reference-vehicle-copy"><strong>{truck.id}</strong><span>{truck.name} · {truck.driver}</span><small>📍 {truck.destination}</small></div><div className="reference-vehicle-state"><b className={`reference-state-dot reference-state-dot--${truck.status === 'À risque' ? 'risk' : truck.status === 'À l’arrêt' ? 'stopped' : 'moving'}`} /> <span>{truck.status === 'En route' ? `${Math.round(truck.speed)} km/h` : truck.status}</span><button onClick={() => onSelectTruck(truck.id)}>Suivi en direct <ArrowUpRight size={12} /></button></div></div>)}</div>
      </article>

      <article className="active-vehicles-panel panel">
        <div className="reference-panel-heading"><div><p className="panel-kicker">État de la flotte</p><h2>Véhicules actifs</h2></div><button className="icon-button" onClick={() => onNotify('Options des véhicules actifs ouvertes')} aria-label="Options des véhicules actifs"><MoreHorizontal size={17} /></button></div>
        <div className="active-donut" style={{ background: `conic-gradient(var(--green) 0deg ${fleet.length ? (activeVehicleCount / fleet.length) * 360 : 0}deg, #e8edf2 ${fleet.length ? (activeVehicleCount / fleet.length) * 360 : 0}deg 360deg)` }}><div><strong>{fleet.length}</strong><span>Total</span></div></div>
        <div className="active-legend"><span><i className="dot dot--green" /> Actifs <b>{activeVehicleCount}</b></span><span><i className="dot dot--gray" /> Inactifs <b>{inactiveVehicleCount}</b></span></div>
      </article>
    </section>
  </div>
}

function App() {
  const [activeNav, setActiveNav] = useState("Vue d'ensemble")
  const [filter, setFilter] = useState<Filter>('Tous')
  const [selectedTruckId, setSelectedTruckId] = useState('SF-214')
  const [focusedTrackingTruckId, setFocusedTrackingTruckId] = useState<string | null>(null)
  const [query, setQuery] = useState('')
  const [showNewMission, setShowNewMission] = useState(false)
  const [showNotifications, setShowNotifications] = useState(false)
  const [sidebarOpen, setSidebarOpen] = useState(false)
  const [toast, setToast] = useState('')
  const [managedFleet, setManagedFleet] = useState<FleetTruck[]>(trucks)
  const [drivers, setDrivers] = useState<SectionDriver[]>(() => trucks.map((truck) => ({
    id: `driver-${truck.id}`,
    name: truck.driver,
    phone: '',
    vehicleId: truck.id,
    initials: truck.initials,
    photo: driverPhotos[truck.id],
  })))
  const [fleetManifest, setFleetManifest] = useState<FleetManifest | null>(null)
  const [routeStates, setRouteStates] = useState<Record<string, FleetRouteState>>({})
  const [simulationProgresses, setSimulationProgresses] = useState<Record<string, number>>({})
  const [lastSimulationUpdate, setLastSimulationUpdate] = useState<string | null>(null)
  const [manualTrackingPaused, setManualTrackingPaused] = useState(false)
  const trackingDeviceIds = useMemo(() => fleetManifest?.vehicles.map((vehicle) => vehicle.deviceId) ?? [], [fleetManifest])
  const tracking = useTrackingFeed(1, trackingDeviceIds)
  const [clockNow, setClockNow] = useState(() => Date.now())

  useEffect(() => {
    let active = true
    fetch('/data/fleet-demo.json')
      .then((response) => response.ok ? response.json() as Promise<FleetManifest> : Promise.reject(new Error('Manifeste de flotte indisponible')))
      .then((manifest) => { if (active) setFleetManifest(manifest) })
      .catch(() => { /* Les 5 camions de secours restent disponibles hors ligne. */ })
    return () => { active = false }
  }, [])

  useEffect(() => {
    if (!fleetManifest || fleetManifest.vehicles.length === 0) return
    const manifestFleet = trucksFromManifest(fleetManifest)
    setManagedFleet(manifestFleet)
    setSimulationProgresses(Object.fromEntries(manifestFleet.map((truck) => [truck.id, truck.simulationProgressPct ?? 0.05])))
    setLastSimulationUpdate(new Date().toISOString())
    setDrivers(manifestFleet.map((truck) => ({
      id: `driver-${truck.id}`,
      name: truck.driver,
      phone: '',
      vehicleId: truck.id,
      initials: truck.initials,
      photo: truck.photo,
    })))
  }, [fleetManifest])

  useEffect(() => {
    if (managedFleet.length === 0) return
    setSimulationProgresses((current) => {
      let changed = false
      const next = { ...current }
      for (const truck of managedFleet) {
        const geometry = routeStates[truck.id]?.geometry
        if (!geometry || geometry.length < 2 || next[truck.id] !== undefined) continue
        next[truck.id] = nearestRouteProgress(geometry, [truck.lat, truck.lon])
        changed = true
      }
      return changed ? next : current
    })
  }, [managedFleet, routeStates])

  useEffect(() => {
    const intervalMs = Math.max(2000, (fleetManifest?.refreshIntervalSeconds ?? 2) * 1000)
    const timer = window.setInterval(() => {
      setLastSimulationUpdate(new Date().toISOString())
      setSimulationProgresses((current) => {
        let changed = false
        const next = { ...current }
        for (const truck of managedFleet) {
          const routeState = routeStates[truck.id]
          if (!truck.simulated || truck.speed <= 2 || routeState?.status !== 'ready' || !routeState.geometry || routeState.geometry.length < 2 || !routeState.distanceKm) continue
          const progress = next[truck.id] ?? nearestRouteProgress(routeState.geometry, [truck.lat, truck.lon])
          const delta = Math.max(0.0005, (truck.speed * intervalMs) / (routeState.distanceKm * 3_600_000))
          next[truck.id] = progress + delta >= 0.995 ? 0.04 : progress + delta
          changed = true
        }
        return changed ? next : current
      })
    }, intervalMs)
    return () => window.clearInterval(timer)
  }, [fleetManifest?.refreshIntervalSeconds, managedFleet, routeStates])

  useEffect(() => {
    const timer = window.setInterval(() => setClockNow(Date.now()), 1000)
    return () => window.clearInterval(timer)
  }, [])

  const fleet = useMemo(() => {
    const next: FleetTruck[] = managedFleet.map((truck) => ({ ...truck, photo: truck.photo ?? driverPhotos[truck.id] }))
    for (const position of Object.values(tracking.positions)) {
      const index = next.findIndex((truck) => truck.deviceId === position.deviceId)
      if (index >= 0) {
        const currentTruck = next[index]
        const routeState = routeStates[currentTruck.id]
        const routeProgress = routeState?.status === 'ready' && routeState.geometry && routeState.geometry.length > 1
          ? nearestRouteProgress(routeState.geometry, [position.lat, position.lon])
          : currentTruck.routeProgressPct === undefined ? undefined : currentTruck.routeProgressPct / 100
        next[index] = {
          ...currentTruck,
          lat: position.lat,
          lon: position.lon,
          position: mapPosition(position.lat, position.lon),
          speed: position.speedKmh,
          heading: position.heading,
          tripId: position.tripId,
          simulated: position.simulated,
          source: position.source,
          updatedAt: position.recordedAt,
          routeProgressPct: routeProgress === undefined ? currentTruck.routeProgressPct : Math.round(routeProgress * 100),
          routeDistanceRemainingKm: routeProgress === undefined || routeState?.distanceKm === null || routeState?.distanceKm === undefined ? currentTruck.routeDistanceRemainingKm ?? null : Math.max(0, routeState.distanceKm * (1 - routeProgress)),
          status: position.speedKmh <= 2 ? 'À l’arrêt' : currentTruck.status === 'À risque' ? 'À risque' : 'En route',
        }
      } else {
        const plan = routePlans[position.deviceId] ?? fallbackRoutePlan(position.lat, position.lon)
        next.push({ ...plan, id: position.deviceId, deviceId: position.deviceId, name: `Camion ${position.deviceId}`, driver: 'Conducteur non affecté', initials: 'GPS', vehiclePhoto: vehiclePhotos[next.length % vehiclePhotos.length], route: 'Position GPS reçue', origin: plan.start.label, destination: plan.end.label, eta: '—', status: position.speedKmh <= 2 ? 'À l’arrêt' : 'En route', speed: position.speedKmh, fuel: 0, temperature: 0, lat: position.lat, lon: position.lon, position: mapPosition(position.lat, position.lon), heading: position.heading, tripId: position.tripId, simulated: position.simulated, source: position.source, updatedAt: position.recordedAt })
      }
    }
    for (const truck of next) {
      const position = tracking.positions[truck.deviceId]
      const index = next.findIndex((item) => item.id === truck.id)
      if (!position) {
        const routeState = routeStates[truck.id]
        if (truck.simulated && routeState?.status === 'ready' && routeState.geometry && routeState.geometry.length > 1) {
          const progress = simulationProgresses[truck.id] ?? nearestRouteProgress(routeState.geometry, [truck.lat, truck.lon])
          const simulatedPoint = routePointAtProgress(routeState.geometry, progress)
          next[index] = {
            ...next[index],
            lat: simulatedPoint.lat,
            lon: simulatedPoint.lon,
            position: mapPosition(simulatedPoint.lat, simulatedPoint.lon),
            hasBackendPosition: false,
            telemetryState: 'simulated',
            recordedAt: lastSimulationUpdate,
            receivedAt: lastSimulationUpdate,
            heading: simulatedPoint.heading,
            simulated: true,
            source: truck.source || 'json-simulation',
            updatedAt: lastSimulationUpdate,
            routeProgressPct: Math.round(progress * 100),
            routeDistanceRemainingKm: routeState.distanceKm === null || routeState.distanceKm === undefined ? null : Math.max(0, routeState.distanceKm * (1 - progress)),
          }
          continue
        }
        if (truck.simulated) {
          next[index] = {
            ...next[index],
            hasBackendPosition: false,
            telemetryState: 'simulated',
            recordedAt: lastSimulationUpdate,
            receivedAt: lastSimulationUpdate,
            simulated: true,
            source: truck.source || 'json-simulation',
            updatedAt: lastSimulationUpdate,
            routeProgressPct: truck.simulationProgressPct,
          }
          continue
        }
        next[index] = {
          ...next[index],
          hasBackendPosition: false,
          telemetryState: 'offline',
          recordedAt: null,
          receivedAt: null,
        updatedAt: null,
          speed: 0,
          heading: undefined,
          simulated: false,
          source: '',
        }
        continue
      }
      next[index] = {
        ...next[index],
        hasBackendPosition: true,
        telemetryState: telemetryState(position.recordedAt, position.simulated, clockNow),
        recordedAt: position.recordedAt,
        receivedAt: position.receivedAt,
        updatedAt: position.recordedAt,
      }
    }
    for (const driver of drivers) {
      if (!driver.vehicleId) continue
      const index = next.findIndex((truck) => truck.id === driver.vehicleId)
      if (index >= 0) {
        next[index] = { ...next[index], driver: driver.name, initials: driver.initials, photo: driver.photo }
      }
    }
    return next
  }, [clockNow, drivers, lastSimulationUpdate, managedFleet, routeStates, simulationProgresses, tracking.positions])

  const selectedTruck = fleet.find((truck) => truck.id === selectedTruckId) ?? fleet[0] ?? trucks[0]
  useEffect(() => {
    const avatar = document.querySelector<HTMLElement>('.avatar--driver')
    if (!avatar) return
    const photo = selectedTruck?.photo
    avatar.style.backgroundImage = photo ? `url("${photo}")` : ''
    avatar.style.backgroundSize = photo ? 'cover' : ''
    avatar.style.backgroundPosition = photo ? 'center' : ''
    avatar.style.color = photo ? 'transparent' : ''
    avatar.setAttribute('aria-label', photo ? `Photo de ${selectedTruck.driver}` : selectedTruck.driver)
  }, [selectedTruck])
  const visibleTrucks = useMemo(() => {
    const normalizedQuery = query.trim().toLowerCase()
    return fleet.filter((truck) => {
      const matchesFilter = filter === 'Tous' || truck.status === filter
      const matchesQuery = !normalizedQuery || `${truck.id} ${truck.name} ${truck.driver} ${truck.route}`.toLowerCase().includes(normalizedQuery)
      return matchesFilter && matchesQuery
    })
  }, [filter, fleet, query])

  const mapTrucks = useMemo(() => visibleTrucks
    .map((truck) => ({
      ...truck,
      telemetryState: truck.telemetryState ?? (truck.simulated ? 'simulated' : 'offline'),
      mission: truck.route,
      recordedAt: truck.recordedAt ?? null,
      receivedAt: truck.receivedAt ?? null,
      updatedAt: truck.updatedAt ?? null,
      routeProgressPct: truck.routeProgressPct ?? truck.simulationProgressPct,
      routeDistanceRemainingKm: truck.routeDistanceRemainingKm ?? null,
    })), [visibleTrucks])

  const handleRouteState = useCallback((truckId: string, state: FleetRouteState) => {
    setRouteStates((current) => ({ ...current, [truckId]: state }))
  }, [])
  const selectedRouteState = selectedTruck ? routeStates[selectedTruck.id] : undefined
  const selectedProgress = selectedTruck?.routeProgressPct ?? selectedTruck?.simulationProgressPct ?? 0
  const lastUpdateIso = tracking.lastReceivedAt ?? lastSimulationUpdate

  const handleMapFilter = (nextFilter: Filter) => {
    const matchingTrucks = nextFilter === 'Tous' ? fleet : fleet.filter((truck) => truck.status === nextFilter)
    setFilter(nextFilter)
    if (matchingTrucks.length > 0 && !matchingTrucks.some((truck) => truck.id === selectedTruckId)) {
      setSelectedTruckId(matchingTrucks[0].id)
    }
  }

  const handleOverviewTruckSelect = (truckId: string) => {
    setSelectedTruckId(truckId)
    setFocusedTrackingTruckId(truckId)
    setManualTrackingPaused(false)
  }

  useMapLibreFleetMap(mapTrucks, selectedTruckId, handleOverviewTruckSelect, activeNav === "Vue d'ensemble" ? '.map-canvas' : '.inactive-overview-map', Boolean(focusedTrackingTruckId), handleRouteState, () => { setFocusedTrackingTruckId(null); setManualTrackingPaused(false) }, (paused) => setManualTrackingPaused(paused))

  const notify = (message: string) => {
    setToast(message)
    window.setTimeout(() => setToast(''), 2800)
  }

  const createDriver = ({ firstName, lastName, email, phone, hireDate, vehicleId, photo }: CreateDriverInput) => {
    const name = `${firstName} ${lastName}`.trim()
    if (drivers.some((driver) => driver.name.trim().toLowerCase() === name.toLowerCase())) {
      return 'Un conducteur avec ce nom existe déjà.'
    }
    if (vehicleId && (!fleet.some((truck) => truck.id === vehicleId) || drivers.some((driver) => driver.vehicleId === vehicleId))) {
      return 'Ce véhicule n’est plus disponible. Veuillez en choisir un autre.'
    }
    const initials = name.trim().split(/\s+/).slice(0, 2).map((part) => part[0]).join('').toUpperCase()
    setDrivers((current) => [...current, {
      id: `driver-${Date.now()}-${current.length}`,
      name,
      email,
      phone: phone ?? '',
      hireDate,
      vehicleId,
      initials,
      photo,
    }])
    notify(`Conducteur ${name} ajouté`)
    return null
  }

  const createVehicle = ({ registration, brand, model, year, status, profileId, databaseDeviceId, driverId, vehiclePhoto }: CreateVehicleInput) => {
    if (fleet.some((truck) => truck.id.trim().toLowerCase() === registration.toLowerCase())) {
      return 'Cet identifiant de véhicule existe déjà.'
    }
    const assignedDriver = driverId ? drivers.find((driver) => driver.id === driverId) : undefined
    if (driverId && (!assignedDriver || assignedDriver.vehicleId !== null)) {
      return 'Ce conducteur n’est plus disponible. Veuillez en choisir un autre.'
    }
    const lat = 33.5731
    const lon = -7.5898
    const route = { start: { lat, lon, label: 'Non défini' }, end: { lat, lon, label: 'Non défini' } }
    const name = [brand, model].filter(Boolean).join(' ') || registration
    const vehicle: FleetTruck = {
      ...route,
      id: registration,
      deviceId: `MANUAL-${registration.toUpperCase()}`,
      name,
      brand,
      model,
      year,
      databaseStatus: status,
      profileId,
      databaseDeviceId,
      driver: assignedDriver?.name ?? 'Conducteur non affecté',
      initials: assignedDriver?.initials ?? '—',
      photo: assignedDriver?.photo,
      vehiclePhoto: vehiclePhoto ?? vehiclePhotos[managedFleet.length % vehiclePhotos.length],
      route: 'Aucune mission attribuée',
      origin: 'Non défini',
      destination: 'Non défini',
      eta: '—',
      status: 'À l’arrêt',
      speed: 0,
      fuel: 0,
      temperature: 0,
      lat,
      lon,
      position: mapPosition(lat, lon),
      simulated: false,
      source: 'Saisie manuelle',
    }
    setManagedFleet((current) => [...current, vehicle])
    if (assignedDriver) {
      setDrivers((current) => current.map((driver) => driver.id === assignedDriver.id ? { ...driver, vehicleId: registration } : driver))
    }
    setSelectedTruckId(registration)
    notify(`Véhicule ${registration} ajouté`)
    return null
  }

  const handleNavClick = (label: string) => {
    setActiveNav(label)
    setFocusedTrackingTruckId(null)
    setSidebarOpen(false)
  }

  const viewTruck = (truckId: string) => {
    setSelectedTruckId(truckId)
    setFocusedTrackingTruckId(truckId)
    setActiveNav('Suivi GPS')
    setSidebarOpen(false)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  return (
    <div className={`app-shell ${activeNav === "Vue d'ensemble" ? 'app-shell--overview' : ''}`}>
      <aside className={`sidebar ${sidebarOpen ? 'sidebar--open' : ''}`}>
        <div className="sidebar-brand">
          <div className="brand-mark">SF</div>
          <div><strong>Smart Fleet</strong><span>Control center</span></div>
          <button className="icon-button sidebar-close" onClick={() => setSidebarOpen(false)} aria-label="Fermer le menu"><X size={18} /></button>
        </div>
        <button className="workspace-switcher" onClick={() => notify('Sélecteur de centre ouvert')}>
          <span className="workspace-avatar">CA</span><span className="workspace-copy"><strong>Casablanca Hub</strong><small>Opérations Maroc</small></span><ChevronDown size={15} />
        </button>
        <nav className="sidebar-nav" aria-label="Navigation principale">
          {navSections.map((section) => <div className="nav-section" key={section.label}>
            <span className="nav-section-label">{section.label}</span>
            {section.items.map(({ label, icon: Icon, badge }) => {
              const itemBadge = label === 'Véhicules' ? String(fleet.length) : badge
              return <button className={`nav-item ${activeNav === label ? 'nav-item--active' : ''}`} key={label} onClick={() => handleNavClick(label)}>
                <Icon size={18} strokeWidth={activeNav === label ? 2.4 : 1.8} /><span>{label}</span>{itemBadge && <em>{itemBadge}</em>}
              </button>
            })}
          </div>)}
        </nav>
        <div className="sidebar-bottom">
          <div className="sidebar-status"><span className="status-pulse" /><span><strong>Système opérationnel</strong><small>Dernière sync il y a 12 s</small></span></div>
          <div className="sidebar-user"><div className="avatar avatar--dark">YM</div><span><strong>Yassine M.</strong><small>Administrateur</small></span><MoreHorizontal size={17} /></div>
        </div>
      </aside>

      <main className="main-content">
        <header className={`topbar ${activeNav === "Vue d'ensemble" ? 'topbar--fleet' : ''}`}>
          {activeNav === "Vue d'ensemble" && <>
            <button className="icon-button mobile-menu fleet-mobile-menu" onClick={() => setSidebarOpen(true)} aria-label="Ouvrir le menu"><Menu size={21} /></button>
            <div className="fleet-topbar-brand"><span>F</span><strong>Fleet</strong></div>
            <nav className="fleet-topnav" aria-label="Navigation Fleet">
              <button className="fleet-topnav-item fleet-topnav-item--active" onClick={() => handleNavClick("Vue d'ensemble")}>Dispatch</button>
              <button className="fleet-topnav-item" onClick={() => handleNavClick('Suivi GPS')}>Trips</button>
              <button className="fleet-topnav-item" onClick={() => handleNavClick('Conducteurs')}>Drivers</button>
              <button className="fleet-topnav-item" onClick={() => handleNavClick('Rapports')}>Performance</button>
            </nav>
          </>}
          <div className="topbar-left"><button className="icon-button mobile-menu" onClick={() => setSidebarOpen(true)} aria-label="Ouvrir le menu"><Menu size={21} /></button><div className="breadcrumb"><span>Smart Fleet</span><span className="breadcrumb-separator">/</span><strong>{activeNav}</strong></div></div>
          <div className="topbar-actions">
            <label className="global-search"><Search size={17} /><input value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Rechercher un camion, une mission…" /><kbd>⌘ K</kbd></label>
            <button className={`live-chip live-chip--${tracking.connection}`} onClick={() => notify(tracking.connection === 'live' ? 'Flux GPS actif' : 'Le flux GPS sera reconnecté automatiquement')}><span className="status-pulse" /> {tracking.connection === 'live' ? 'GPS live' : tracking.connection === 'connecting' ? 'Connexion GPS' : 'GPS hors ligne'}</button>
            <div className="notification-wrap"><button className="icon-button" onClick={() => setShowNotifications((value) => !value)} aria-label="Ouvrir les notifications"><Bell size={19} /><span className="notification-dot" /></button>
              {showNotifications && <div className="notification-popover"><div className="popover-title"><strong>Notifications</strong><span>3 nouvelles</span></div><p><AlertTriangle size={15} /> SF-301 a perdu 8% de carburant estimé.</p><p><Clock3 size={15} /> Fenêtre de livraison Tanger dans 42 min.</p><button onClick={() => setShowNotifications(false)}>Tout marquer comme lu</button></div>}
            </div>
            <button className="avatar avatar--light" onClick={() => notify('Profil administrateur')} aria-label="Ouvrir le profil">YM</button>
          </div>
        </header>

        <div className={`page-content ${activeNav === "Vue d'ensemble" ? 'page-content--overview' : 'page-content--section'}`}>
          <SectionView activeNav={activeNav} fleet={fleet} drivers={drivers} selectedTruck={selectedTruck} focusedTrackingTruckId={focusedTrackingTruckId} lastUpdate={tracking.lastReceivedAt} alerts={tracking.alerts} onSelectTruck={setSelectedTruckId} onViewTruck={viewTruck} onBackToVehicles={() => { setFocusedTrackingTruckId(null); setActiveNav('Suivi GPS'); setSidebarOpen(false) }} onNotify={notify} onCreateDriver={createDriver} onCreateVehicle={createVehicle} />
          <section className="page-heading"><div><p className="eyebrow">Mardi 08 décembre 2026 · 10:42</p><h1>Bonjour Yassine, <span>voici votre flotte.</span></h1><p className="page-subtitle">Une vue claire de vos opérations, des missions à risque et des véhicules en mouvement.</p></div><div className="heading-actions"><button className="button button--secondary" onClick={() => notify('Export de la vue préparé')}><ArrowUpRight size={16} /> Exporter</button><button className="button button--primary" onClick={() => setShowNewMission(true)}><Plus size={17} /> Nouvelle mission</button></div></section>
          <section className="attention-bar"><div className="attention-icon"><Zap size={16} /></div><div><strong>3 actions requièrent votre attention</strong><span>Une livraison est à risque et 2 interventions sont recommandées aujourd'hui.</span></div><button onClick={() => setFilter('À risque')}>Voir les alertes <ArrowUpRight size={15} /></button></section>
          <section className="filter-row" aria-label="Filtres de flotte"><div className="filter-label"><ListFilter size={16} /> État de la flotte</div>{(['Tous', 'En route', 'À l’arrêt', 'À risque'] as Filter[]).map((item) => <button className={`filter-chip ${filter === item ? 'filter-chip--active' : ''}`} key={item} onClick={() => setFilter(item)}>{item === 'Tous' && <span className="filter-count">58</span>}{item === 'En route' && <span className="dot dot--green" />}{item === 'À l’arrêt' && <span className="dot dot--gray" />}{item === 'À risque' && <span className="dot dot--orange" />}{item}<span className="filter-count">{item === 'Tous' ? '' : item === 'En route' ? 42 : item === 'À l’arrêt' ? 13 : 3}</span></button>)}<button className="filter-settings" onClick={() => notify('Filtres avancés ouverts')}><SlidersHorizontal size={16} /> Filtres avancés</button></section>

          <section className="dashboard-grid">
            <FleetMissionPanel fleet={fleet} selectedTruckId={selectedTruckId} onSelectTruck={handleOverviewTruckSelect} onNotify={notify} />
            <aside className="mission-panel panel"><div className="panel-heading"><div><p className="panel-kicker">Priorités du jour</p><h2>À traiter <span className="heading-badge">3</span></h2></div><button className="icon-button" onClick={() => notify('Toutes les actions sont affichées')} aria-label="Plus d'options"><MoreHorizontal size={18} /></button></div><div className="mission-list">{missionItems.map((mission) => { const MissionIcon = mission.icon; return <article className="mission-card" key={mission.title}><div className={`mission-icon mission-icon--${mission.tone}`}><MissionIcon size={17} /></div><div className="mission-card-body"><div className="mission-type">{mission.type}<span>· il y a 8 min</span></div><h3>{mission.title}</h3><p>{mission.meta}</p><button onClick={() => { setSelectedTruckId(mission.truckId); notify(`${mission.action} : ${mission.truckId}`) }}>{mission.action} <ArrowUpRight size={14} /></button></div></article> })}</div><button className="panel-link" onClick={() => notify('Historique des actions ouvert')}>Voir l'historique <ArrowUpRight size={14} /></button></aside>

            <div className="map-column">
              <section className="map-panel panel">
                <div className="map-header">
                  <div><p className="panel-kicker">Couverture Maroc</p><h2>Suivi en temps réel</h2></div>
                  <div className="map-actions">
                    <span className="map-sync"><span className="status-pulse" /> {formatLastUpdate(lastUpdateIso, clockNow)}</span>
                    <button className="map-follow-button" onClick={() => { setFocusedTrackingTruckId(selectedTruck.id); setManualTrackingPaused(false) }} aria-pressed={Boolean(focusedTrackingTruckId) && !manualTrackingPaused}>{focusedTrackingTruckId && !manualTrackingPaused ? 'Suivi actif' : manualTrackingPaused ? 'Reprendre le suivi' : `Suivre ${selectedTruck.id}`} </button>
                    <button className="icon-button" onClick={() => notify('Carte actualisée')} aria-label="Actualiser la carte"><RefreshCw size={17} /></button>
                    <button className="icon-button" onClick={() => notify('Options de carte ouvertes')} aria-label="Options de carte"><MoreHorizontal size={18} /></button>
                  </div>
                </div>
                <div className="map-canvas">
                  <div className="map-water map-water--one" />
                  <div className="map-water map-water--two" />
                  <div className="map-road map-road--one" />
                  <div className="map-road map-road--two" />
                  <div className="map-road map-road--three" />
                  <div className="map-road map-road--four" />
                  <div className="map-route map-route--main" />
                  <div className="map-route map-route--secondary" />
                  <span className="map-label map-label--casablanca">Casablanca</span>
                  <span className="map-label map-label--rabat">Rabat</span>
                  <span className="map-label map-label--tanger">Tanger</span>
                  <span className="map-label map-label--marrakech">Marrakech</span>
                  <span className="map-label map-label--fes">Fès</span>
                  <div className="map-controls">
                    <button onClick={() => notify('Zoom avant')} aria-label="Zoom avant">+</button>
                    <button onClick={() => notify('Zoom arrière')} aria-label="Zoom arrière">−</button>
                    <button onClick={() => notify('Centrage sur la flotte')} aria-label="Centrer la carte"><Navigation size={15} /></button>
                  </div>
                  <MapStatusLegend fleet={fleet} filter={filter} onSelect={handleMapFilter} />
                </div>
              </section>
              <section className="kpi-grid"><article className="kpi-card panel"><div className="kpi-card-top"><span>Camions en mouvement</span><Truck size={16} /></div><strong>42 <small>/ 58</small></strong><div className="progress-bar"><span style={{ width: '72%' }} /></div><p><span className="trend trend--positive">+6.4%</span> depuis hier</p></article><article className="kpi-card panel"><div className="kpi-card-top"><span>Livraisons à l'heure</span><Clock3 size={16} /></div><strong>94.2<small>%</small></strong><div className="spark-bars">{chartValues.slice(3, 10).map((value, index) => <i key={index} style={{ height: `${value}%` }} />)}</div><p><span className="trend trend--positive">+2.4 pts</span> cette semaine</p></article><article className="kpi-card panel"><div className="kpi-card-top"><span>Missions à risque</span><AlertTriangle size={16} /></div><strong className="kpi-alert">3 <small>missions</small></strong><p className="kpi-muted">1 intervention nécessaire</p><button className="mini-action" onClick={() => setFilter('À risque')}>Ouvrir la liste <ArrowUpRight size={13} /></button></article><article className="kpi-card panel"><div className="kpi-card-top"><span>Actions automatisées</span><Zap size={16} /></div><strong>128 <small>ce mois</small></strong><p className="kpi-muted">8 règles actives</p><button className="mini-action" onClick={() => notify('Journal des automatisations ouvert')}>Voir le journal <ArrowUpRight size={13} /></button></article></section></div>

            <aside className="detail-panel panel"><div className="detail-header"><div><p className="panel-kicker">Véhicule sélectionné</p><h2>{selectedTruck.id}</h2></div><button className="icon-button" onClick={() => notify('Options du véhicule ouvertes')} aria-label="Plus d'options"><MoreHorizontal size={18} /></button></div><div className="truck-hero"><img className="truck-hero-photo" src={selectedTruck.vehiclePhoto ?? vehiclePhotos[0]} alt={`Camion ${selectedTruck.name}, matricule ${selectedTruck.id}`} /></div><div className="truck-title-row"><div><h3>{selectedTruck.name}</h3><p><span className={`status-dot status-dot--${selectedTruck.status === 'À risque' ? 'risk' : selectedTruck.status === 'À l’arrêt' ? 'stopped' : 'moving'}`} /> {selectedTruck.status}</p></div><button className="icon-button" onClick={() => notify(`Appel de ${selectedTruck.driver}`)} aria-label="Appeler le conducteur"><MessageSquareText size={18} /></button></div><div className="driver-row"><div className="avatar avatar--driver">{selectedTruck.initials}</div><div><strong>{selectedTruck.driver}</strong><span>Conducteur · Équipe Nord</span></div><button className="icon-button" onClick={() => notify(`Message envoyé à ${selectedTruck.driver}`)} aria-label="Envoyer un message"><MessageSquareText size={16} /></button></div><div className="route-summary"><div><span>Départ</span><strong>{selectedTruck.origin}</strong><small>08:20</small></div><div className="route-line"><span /><i /><span /></div><div className="route-summary-destination"><span>Arrivée prévue</span><strong>{selectedTruck.destination}</strong><small>{selectedTruck.eta}</small></div></div><div className="detail-progress"><div><strong>Progression de la mission</strong><span>{Math.round(selectedProgress)}%</span></div><div className="progress-bar"><span style={{ width: `${Math.min(100, Math.max(0, selectedProgress))}%` }} /></div><small>{selectedRouteState?.status === 'ready' ? `Trajet routier : ${formatRouteDistance(selectedRouteState.distanceKm ?? 0)} · ${formatRouteDuration(selectedRouteState.durationMin ?? 0)} · ${selectedTruck.routeDistanceRemainingKm === null || selectedTruck.routeDistanceRemainingKm === undefined ? 'distance restante en calcul' : `${formatRouteDistance(selectedTruck.routeDistanceRemainingKm)} restantes`}` : selectedRouteState?.status === 'error' ? selectedRouteState.error : 'Calcul du trajet routier en cours…'}</small></div><div className="metrics-grid"><div><span><Clock3 size={14} /> Temps de conduite</span><strong>6h 12m</strong></div><div><span><Gauge size={14} /> Vitesse</span><strong>{selectedTruck.speed} <small>km/h</small></strong></div><div><span><Zap size={14} /> Carburant</span><strong>{selectedTruck.fuel}<small>%</small></strong></div><div><span><CircleHelp size={14} /> Dernière mise à jour</span><strong>{formatLastUpdate(selectedTruck.updatedAt ?? lastUpdateIso, clockNow)}</strong></div></div><div className="detail-alert"><AlertTriangle size={16} /><span>{selectedTruck.telemetryState === 'stale' ? 'Les données GPS sont anciennes depuis plus de 15 secondes.' : selectedTruck.status === 'À risque' ? 'Cette mission nécessite une vérification.' : selectedTruck.status === 'À l’arrêt' ? 'Le camion est actuellement à l’arrêt.' : 'Le trajet est suivi normalement.'}</span></div><div className="activity-list"><div className="activity-list-heading"><strong>Activité récente</strong><button onClick={() => notify('Timeline complète ouverte')}>Tout voir</button></div><div className="activity-item"><span className="activity-marker activity-marker--done"><Check size={12} /></span><div><strong>Départ du Hub Casablanca</strong><small>08:20 · Il y a 2h 22</small></div></div><div className="activity-item"><span className="activity-marker activity-marker--active"><Navigation size={12} /></span><div><strong>Passage par Settat</strong><small>10:05 · En cours</small></div></div></div><button className="button button--dark detail-cta" onClick={() => notify(`Détails de la mission ${selectedTruck.id} ouverts`)}>Ouvrir la mission <ArrowUpRight size={16} /></button></aside>
          </section>

          <section className="bottom-strip panel"><div className="bottom-strip-title"><div className="mini-logo"><Route size={15} /></div><div><strong>Performance de la flotte</strong><span>12 dernières semaines</span></div></div><div className="chart-wrap"><div className="chart-y-labels"><span>100%</span><span>50%</span><span>0%</span></div><div className="line-chart"><div className="chart-gridline chart-gridline--one" /><div className="chart-gridline chart-gridline--two" /><div className="chart-gridline chart-gridline--three" />{chartValues.map((value, index) => <div className="chart-bar" key={index}><span style={{ height: `${value}%` }} /></div>)}</div></div><div className="chart-summary"><strong>+12.8%</strong><span>tendance positive<br />vs. période précédente</span></div><button className="icon-button" onClick={() => notify('Rapport analytique ouvert')} aria-label="Ouvrir le rapport"><ArrowUpRight size={17} /></button></section>
        </div>
      </main>

      {showNewMission && <div className="modal-backdrop" onClick={() => setShowNewMission(false)}><section className="mission-modal" onClick={(event) => event.stopPropagation()} role="dialog" aria-modal="true" aria-labelledby="mission-modal-title"><div className="modal-header"><div><p className="panel-kicker">Nouvelle opération</p><h2 id="mission-modal-title">Créer une mission</h2></div><button className="icon-button" onClick={() => setShowNewMission(false)} aria-label="Fermer"><X size={18} /></button></div><label>Point de départ<input defaultValue="Hub Casablanca" /></label><label>Destination<input placeholder="Ex. Dépôt Tanger" /></label><label>Camion<select defaultValue="SF-214"><option>SF-214 · Atlas 214</option><option>SF-089 · Atlas 089</option><option>SF-442 · Atlas 442</option></select></label><div className="modal-actions"><button className="button button--secondary" onClick={() => setShowNewMission(false)}>Annuler</button><button className="button button--primary" onClick={() => { setShowNewMission(false); notify('Mission créée et ajoutée à la file d’actions') }}>Créer la mission <Plus size={16} /></button></div></section></div>}
      {toast && <div className="toast-message"><Check size={16} /> {toast}</div>}
    </div>
  )
}

export default App
