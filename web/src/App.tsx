import { useEffect, useMemo, useState } from 'react'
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
import { OSM_CENTER, useTrackingFeed, worldPixel } from './tracking'
import { useLeafletFleetMap } from './leaflet-map'
import { SectionView } from './section-views'
import './App.css'

type TruckStatus = 'En route' | 'À l’arrêt' | 'À risque'
type Filter = 'Tous' | TruckStatus
type RouteEndpoint = { lat: number; lon: number; label: string }
type RoutePlan = { start: RouteEndpoint; end: RouteEndpoint }

type FleetTruck = {
  id: string
  deviceId: string
  name: string
  driver: string
  initials: string
  photo?: string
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
  start: RouteEndpoint
  end: RouteEndpoint
  position: { top: string; left: string }
  heading?: number
  simulated: boolean
  source: string
}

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

const routePlans: Record<string, RoutePlan> = {
  'SF-214': { start: { lat: 33.6285, lon: -7.6050, label: 'Derb Omar' }, end: { lat: 33.5690, lon: -7.5850, label: 'EMSI Roudani' } },
  'SF-089': { start: { lat: 33.6047, lon: -7.6239, label: 'Port de Casablanca' }, end: { lat: 33.5900, lon: -7.6250, label: 'Maârif' } },
  'SF-301': { start: { lat: 33.5695, lon: -7.6460, label: 'Ain Sebaâ' }, end: { lat: 33.5690, lon: -7.5850, label: 'EMSI Roudani' } },
  'SF-117': { start: { lat: 33.6285, lon: -7.6050, label: 'Derb Omar' }, end: { lat: 33.6047, lon: -7.6239, label: 'Port de Casablanca' } },
  'SF-442': { start: { lat: 33.5900, lon: -7.6250, label: 'Maârif' }, end: { lat: 33.5695, lon: -7.6460, label: 'Ain Sebaâ' } },
  'SIM-000': { start: { lat: 33.6285, lon: -7.6050, label: 'Derb Omar' }, end: { lat: 33.5690, lon: -7.5850, label: 'EMSI Roudani' } },
  'SIM-001': { start: { lat: 33.6047, lon: -7.6239, label: 'Port de Casablanca' }, end: { lat: 33.5900, lon: -7.6250, label: 'Maârif' } },
  'SIM-002': { start: { lat: 33.5695, lon: -7.6460, label: 'Ain Sebaâ' }, end: { lat: 33.5690, lon: -7.5850, label: 'EMSI Roudani' } },
  'SIM-003': { start: { lat: 33.6285, lon: -7.6050, label: 'Derb Omar' }, end: { lat: 33.6047, lon: -7.6239, label: 'Port de Casablanca' } },
  'SIM-004': { start: { lat: 33.5900, lon: -7.6250, label: 'Maârif' }, end: { lat: 33.5695, lon: -7.6460, label: 'Ain Sebaâ' } },
}

function fallbackRoutePlan(lat: number, lon: number): RoutePlan {
  return {
    start: { lat: lat - 0.08, lon: lon - 0.08, label: 'Départ GPS' },
    end: { lat: lat + 0.08, lon: lon + 0.08, label: 'Arrêt prévu' },
  }
}

const baseTrucks: Array<Omit<FleetTruck, 'start' | 'end'>> = [
  { id: 'SF-214', deviceId: 'SIM-000', name: 'Atlas 214', driver: 'Youssef El Amrani', initials: 'YA', route: 'Derb Omar → EMSI Roudani', origin: 'Derb Omar', destination: 'EMSI Roudani', eta: '14:25', status: 'En route', speed: 41, fuel: 64, temperature: 18, lat: 33.6285, lon: -7.6050, position: mapPosition(33.6285, -7.6050), simulated: true, source: 'référence' },
  { id: 'SF-089', deviceId: 'SIM-001', name: 'Atlas 089', driver: 'Nadia Bennani', initials: 'NB', route: 'Port de Casablanca → Maârif', origin: 'Port de Casablanca', destination: 'Maârif', eta: '15:10', status: 'En route', speed: 32, fuel: 72, temperature: 16, lat: 33.6047, lon: -7.6239, position: mapPosition(33.6047, -7.6239), simulated: true, source: 'référence' },
  { id: 'SF-301', deviceId: 'SIM-002', name: 'Atlas 301', driver: 'Omar Chraibi', initials: 'OC', route: 'Ain Sebaâ → EMSI Roudani', origin: 'Ain Sebaâ', destination: 'EMSI Roudani', eta: '16:40', status: 'À risque', speed: 39, fuel: 31, temperature: 24, lat: 33.5695, lon: -7.6460, position: mapPosition(33.5695, -7.6460), simulated: true, source: 'référence' },
  { id: 'SF-117', deviceId: 'SIM-003', name: 'Atlas 117', driver: 'Salma Idrissi', initials: 'SI', route: 'Derb Omar → Port de Casablanca', origin: 'Derb Omar', destination: 'Port de Casablanca', eta: '13:55', status: 'À l’arrêt', speed: 0, fuel: 48, temperature: 19, lat: 33.6285, lon: -7.6050, position: mapPosition(33.6285, -7.6050), simulated: true, source: 'référence' },
  { id: 'SF-442', deviceId: 'SIM-004', name: 'Atlas 442', driver: 'Mehdi Tazi', initials: 'MT', route: 'Maârif → Ain Sebaâ', origin: 'Maârif', destination: 'Ain Sebaâ', eta: '18:05', status: 'En route', speed: 35, fuel: 83, temperature: 20, lat: 33.5900, lon: -7.6250, position: mapPosition(33.5900, -7.6250), simulated: true, source: 'référence' },
]

const trucks: FleetTruck[] = baseTrucks.map((truck) => ({
  ...truck,
  ...(routePlans[truck.id] ?? fallbackRoutePlan(truck.lat, truck.lon)),
}))

const driverPhotos: Record<string, string> = {
  'SF-214': 'https://i.pravatar.cc/96?img=12',
  'SF-089': 'https://i.pravatar.cc/96?img=47',
  'SF-301': 'https://i.pravatar.cc/96?img=14',
  'SF-117': 'https://i.pravatar.cc/96?img=32',
  'SF-442': 'https://i.pravatar.cc/96?img=68',
}

const missionItems = [
  { type: 'Optimisation', title: 'Réaffecter la mission SF-301', meta: 'Arrivée estimée dépassée de 22 min', action: 'Réaffecter', icon: Route, tone: 'orange', truckId: 'SF-301' },
  { type: 'Maintenance', title: 'Contrôle préventif SF-117', meta: 'Inspection recommandée dans 36 km', action: 'Planifier', icon: ShieldCheck, tone: 'blue', truckId: 'SF-117' },
  { type: 'Conducteur', title: 'Valider le repos de Salma Idrissi', meta: 'Fenêtre réglementaire à confirmer', action: 'Vérifier', icon: Users, tone: 'purple', truckId: 'SF-117' },
]

const navSections: { label: string; items: NavItem[] }[] = [
  { label: 'Pilotage', items: [{ label: "Vue d'ensemble", icon: LayoutDashboard }, { label: 'Véhicules', icon: Truck, badge: '5' }, { label: 'Conducteurs', icon: Users }, { label: 'Suivi GPS', icon: Navigation }, { label: 'Alertes', icon: Bell, badge: '3' }] },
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

function ReferenceDashboardElements({ fleet, activeVehicleCount, inactiveVehicleCount, selectedTruckId, regionFilter, onSelectTruck, onRegionChange, onNotify }: ReferenceDashboardProps) {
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
  const [query, setQuery] = useState('')
  const [showNewMission, setShowNewMission] = useState(false)
  const [showNotifications, setShowNotifications] = useState(false)
  const [sidebarOpen, setSidebarOpen] = useState(false)
  const [toast, setToast] = useState('')
  const [regionFilter, setRegionFilter] = useState('Toutes les régions')
  const tracking = useTrackingFeed(1)
  const [clockNow, setClockNow] = useState(() => Date.now())

  useEffect(() => {
    const timer = window.setInterval(() => setClockNow(Date.now()), 1000)
    return () => window.clearInterval(timer)
  }, [])

  useEffect(() => {
    const syncLabel = document.querySelector<HTMLElement>('.map-sync')
    if (!syncLabel) return
    const pulse = syncLabel.querySelector('.status-pulse')
    syncLabel.replaceChildren(pulse ?? document.createElement('span'), document.createTextNode(` ${formatLastUpdate(tracking.lastReceivedAt, clockNow)}`))
  }, [clockNow, tracking.lastReceivedAt])

  const fleet = useMemo(() => {
    const next: FleetTruck[] = trucks.map((truck) => ({ ...truck, photo: driverPhotos[truck.id] }))
    for (const position of Object.values(tracking.positions)) {
      const index = next.findIndex((truck) => truck.deviceId === position.deviceId)
      if (index >= 0) {
        const currentTruck = next[index]
        next[index] = { ...currentTruck, lat: position.lat, lon: position.lon, position: mapPosition(position.lat, position.lon), speed: position.speedKmh, heading: position.heading, simulated: position.simulated, source: position.source, status: position.speedKmh <= 2 ? 'À l’arrêt' : currentTruck.status === 'À risque' ? 'À risque' : 'En route' }
      } else {
        const plan = routePlans[position.deviceId] ?? fallbackRoutePlan(position.lat, position.lon)
        next.push({ ...plan, id: position.deviceId, deviceId: position.deviceId, name: `Camion ${position.deviceId}`, driver: 'Conducteur non affecté', initials: 'GPS', route: 'Position GPS reçue', origin: plan.start.label, destination: plan.end.label, eta: '—', status: position.speedKmh <= 2 ? 'À l’arrêt' : 'En route', speed: position.speedKmh, fuel: 0, temperature: 0, lat: position.lat, lon: position.lon, position: mapPosition(position.lat, position.lon), heading: position.heading, simulated: position.simulated, source: position.source })
      }
    }
    return next
  }, [tracking.positions])

  const selectedTruck = fleet.find((truck) => truck.id === selectedTruckId) ?? fleet[0] ?? trucks[0]
  const activeVehicleCount = fleet.filter((truck) => truck.status === 'En route').length
  const inactiveVehicleCount = Math.max(0, fleet.length - activeVehicleCount)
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

  useLeafletFleetMap(visibleTrucks, selectedTruckId, setSelectedTruckId)

  const notify = (message: string) => {
    setToast(message)
    window.setTimeout(() => setToast(''), 2800)
  }

  const handleNavClick = (label: string) => {
    setActiveNav(label)
    setSidebarOpen(false)
  }

  return (
    <div className="app-shell">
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
            {section.items.map(({ label, icon: Icon, badge }) => <button className={`nav-item ${activeNav === label ? 'nav-item--active' : ''}`} key={label} onClick={() => handleNavClick(label)}>
              <Icon size={18} strokeWidth={activeNav === label ? 2.4 : 1.8} /><span>{label}</span>{badge && <em>{badge}</em>}
            </button>)}
          </div>)}
        </nav>
        <div className="sidebar-bottom">
          <div className="sidebar-status"><span className="status-pulse" /><span><strong>Système opérationnel</strong><small>Dernière sync il y a 12 s</small></span></div>
          <div className="sidebar-user"><div className="avatar avatar--dark">YM</div><span><strong>Yassine M.</strong><small>Administrateur</small></span><MoreHorizontal size={17} /></div>
        </div>
      </aside>

      <main className="main-content">
        <header className="topbar">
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
          <SectionView activeNav={activeNav} fleet={fleet} selectedTruck={selectedTruck} lastUpdate={tracking.lastReceivedAt} onSelectTruck={setSelectedTruckId} onNotify={notify} />
          <ReferenceDashboardElements fleet={fleet} activeVehicleCount={activeVehicleCount} inactiveVehicleCount={inactiveVehicleCount} selectedTruckId={selectedTruckId} regionFilter={regionFilter} onSelectTruck={setSelectedTruckId} onRegionChange={setRegionFilter} onNotify={notify} />
          <section className="page-heading"><div><p className="eyebrow">Mardi 08 décembre 2026 · 10:42</p><h1>Bonjour Yassine, <span>voici votre flotte.</span></h1><p className="page-subtitle">Une vue claire de vos opérations, des missions à risque et des véhicules en mouvement.</p></div><div className="heading-actions"><button className="button button--secondary" onClick={() => notify('Export de la vue préparé')}><ArrowUpRight size={16} /> Exporter</button><button className="button button--primary" onClick={() => setShowNewMission(true)}><Plus size={17} /> Nouvelle mission</button></div></section>
          <section className="attention-bar"><div className="attention-icon"><Zap size={16} /></div><div><strong>3 actions requièrent votre attention</strong><span>Une livraison est à risque et 2 interventions sont recommandées aujourd'hui.</span></div><button onClick={() => setFilter('À risque')}>Voir les alertes <ArrowUpRight size={15} /></button></section>
          <section className="filter-row" aria-label="Filtres de flotte"><div className="filter-label"><ListFilter size={16} /> État de la flotte</div>{(['Tous', 'En route', 'À l’arrêt', 'À risque'] as Filter[]).map((item) => <button className={`filter-chip ${filter === item ? 'filter-chip--active' : ''}`} key={item} onClick={() => setFilter(item)}>{item === 'Tous' && <span className="filter-count">58</span>}{item === 'En route' && <span className="dot dot--green" />}{item === 'À l’arrêt' && <span className="dot dot--gray" />}{item === 'À risque' && <span className="dot dot--orange" />}{item}<span className="filter-count">{item === 'Tous' ? '' : item === 'En route' ? 42 : item === 'À l’arrêt' ? 13 : 3}</span></button>)}<button className="filter-settings" onClick={() => notify('Filtres avancés ouverts')}><SlidersHorizontal size={16} /> Filtres avancés</button></section>

          <section className="dashboard-grid">
            <aside className="mission-panel panel"><div className="panel-heading"><div><p className="panel-kicker">Priorités du jour</p><h2>À traiter <span className="heading-badge">3</span></h2></div><button className="icon-button" onClick={() => notify('Toutes les actions sont affichées')} aria-label="Plus d'options"><MoreHorizontal size={18} /></button></div><div className="mission-list">{missionItems.map((mission) => { const MissionIcon = mission.icon; return <article className="mission-card" key={mission.title}><div className={`mission-icon mission-icon--${mission.tone}`}><MissionIcon size={17} /></div><div className="mission-card-body"><div className="mission-type">{mission.type}<span>· il y a 8 min</span></div><h3>{mission.title}</h3><p>{mission.meta}</p><button onClick={() => { setSelectedTruckId(mission.truckId); notify(`${mission.action} : ${mission.truckId}`) }}>{mission.action} <ArrowUpRight size={14} /></button></div></article> })}</div><button className="panel-link" onClick={() => notify('Historique des actions ouvert')}>Voir l'historique <ArrowUpRight size={14} /></button></aside>

            <div className="map-column"><section className="map-panel panel"><div className="map-header"><div><p className="panel-kicker">Couverture Maroc</p><h2>Suivi en temps réel</h2></div><div className="map-actions"><span className="map-sync"><span className="status-pulse" /> Mise à jour il y a 12 s</span><button className="icon-button" onClick={() => notify('Carte actualisée')} aria-label="Actualiser la carte"><RefreshCw size={17} /></button><button className="icon-button" onClick={() => notify('Options de carte ouvertes')} aria-label="Options de carte"><MoreHorizontal size={18} /></button></div></div><div className="map-canvas"><div className="map-water map-water--one" /><div className="map-water map-water--two" /><div className="map-road map-road--one" /><div className="map-road map-road--two" /><div className="map-road map-road--three" /><div className="map-road map-road--four" /><div className="map-route map-route--main" /><div className="map-route map-route--secondary" /><span className="map-label map-label--casablanca">Casablanca</span><span className="map-label map-label--rabat">Rabat</span><span className="map-label map-label--tanger">Tanger</span><span className="map-label map-label--marrakech">Marrakech</span><span className="map-label map-label--fes">Fès</span>{visibleTrucks.map((truck) => { const markerPosition = truck.position ?? mapPosition(truck.lat, truck.lon); return <button className={`truck-marker ${selectedTruckId === truck.id ? 'truck-marker--selected' : ''} truck-marker--${truck.status === 'À risque' ? 'risk' : truck.status === 'À l’arrêt' ? 'stopped' : 'moving'}`} key={truck.id} style={{ top: markerPosition.top, left: markerPosition.left }} onClick={() => setSelectedTruckId(truck.id)} aria-label={`Voir ${truck.name}`}><Truck size={16} /><span className="marker-tooltip">{truck.id} · {truck.speed ? `${truck.speed} km/h` : 'à l’arrêt'}</span></button> })}<div className="incident-card"><div className="incident-card-icon"><AlertTriangle size={15} /></div><div><strong>Trafic dense · A1</strong><span>+18 min sur le trajet</span></div><button onClick={() => notify('Détour calculé pour SF-214')} aria-label="Calculer un détour"><ArrowUpRight size={15} /></button></div><div className="map-controls"><button onClick={() => notify('Zoom avant')} aria-label="Zoom avant">+</button><button onClick={() => notify('Zoom arrière')} aria-label="Zoom arrière">−</button><button onClick={() => notify('Centrage sur la flotte')} aria-label="Centrer la carte"><Navigation size={15} /></button></div><div className="map-legend"><span><i className="dot dot--green" /> En route</span><span><i className="dot dot--orange" /> À risque</span><span><i className="dot dot--gray" /> À l’arrêt</span></div></div></section>
              <section className="kpi-grid"><article className="kpi-card panel"><div className="kpi-card-top"><span>Camions en mouvement</span><Truck size={16} /></div><strong>42 <small>/ 58</small></strong><div className="progress-bar"><span style={{ width: '72%' }} /></div><p><span className="trend trend--positive">+6.4%</span> depuis hier</p></article><article className="kpi-card panel"><div className="kpi-card-top"><span>Livraisons à l'heure</span><Clock3 size={16} /></div><strong>94.2<small>%</small></strong><div className="spark-bars">{chartValues.slice(3, 10).map((value, index) => <i key={index} style={{ height: `${value}%` }} />)}</div><p><span className="trend trend--positive">+2.4 pts</span> cette semaine</p></article><article className="kpi-card panel"><div className="kpi-card-top"><span>Missions à risque</span><AlertTriangle size={16} /></div><strong className="kpi-alert">3 <small>missions</small></strong><p className="kpi-muted">1 intervention nécessaire</p><button className="mini-action" onClick={() => setFilter('À risque')}>Ouvrir la liste <ArrowUpRight size={13} /></button></article><article className="kpi-card panel"><div className="kpi-card-top"><span>Actions automatisées</span><Zap size={16} /></div><strong>128 <small>ce mois</small></strong><p className="kpi-muted">8 règles actives</p><button className="mini-action" onClick={() => notify('Journal des automatisations ouvert')}>Voir le journal <ArrowUpRight size={13} /></button></article></section></div>

            <aside className="detail-panel panel"><div className="detail-header"><div><p className="panel-kicker">Véhicule sélectionné</p><h2>{selectedTruck.id}</h2></div><button className="icon-button" onClick={() => notify('Options du véhicule ouvertes')} aria-label="Plus d'options"><MoreHorizontal size={18} /></button></div><div className="truck-hero"><div className="truck-hero-glow" /><Truck size={94} strokeWidth={1.05} /></div><div className="truck-title-row"><div><h3>{selectedTruck.name}</h3><p><span className={`status-dot status-dot--${selectedTruck.status === 'À risque' ? 'risk' : selectedTruck.status === 'À l’arrêt' ? 'stopped' : 'moving'}`} /> {selectedTruck.status}</p></div><button className="icon-button" onClick={() => notify(`Appel de ${selectedTruck.driver}`)} aria-label="Appeler le conducteur"><MessageSquareText size={18} /></button></div><div className="driver-row"><div className="avatar avatar--driver">{selectedTruck.initials}</div><div><strong>{selectedTruck.driver}</strong><span>Conducteur · Équipe Nord</span></div><button className="icon-button" onClick={() => notify(`Message envoyé à ${selectedTruck.driver}`)} aria-label="Envoyer un message"><MessageSquareText size={16} /></button></div><div className="route-summary"><div><span>Départ</span><strong>{selectedTruck.origin}</strong><small>08:20</small></div><div className="route-line"><span /><i /><span /></div><div className="route-summary-destination"><span>Arrivée prévue</span><strong>{selectedTruck.destination}</strong><small>{selectedTruck.eta}</small></div></div><div className="detail-progress"><div><strong>Progression de la mission</strong><span>68%</span></div><div className="progress-bar"><span style={{ width: '68%' }} /></div><small>Il reste environ 2 h 14 · 184 km</small></div><div className="metrics-grid"><div><span><Clock3 size={14} /> Temps de conduite</span><strong>6h 12m</strong></div><div><span><Gauge size={14} /> Vitesse</span><strong>{selectedTruck.speed} <small>km/h</small></strong></div><div><span><Zap size={14} /> Carburant</span><strong>{selectedTruck.fuel}<small>%</small></strong></div><div><span><CircleHelp size={14} /> Température</span><strong>{selectedTruck.temperature}<small>°C</small></strong></div></div><div className="detail-alert"><AlertTriangle size={16} /><span>Le trafic sur l'A1 ralentit cette mission de <strong>18 min</strong>.</span></div><div className="activity-list"><div className="activity-list-heading"><strong>Activité récente</strong><button onClick={() => notify('Timeline complète ouverte')}>Tout voir</button></div><div className="activity-item"><span className="activity-marker activity-marker--done"><Check size={12} /></span><div><strong>Départ du Hub Casablanca</strong><small>08:20 · Il y a 2h 22</small></div></div><div className="activity-item"><span className="activity-marker activity-marker--active"><Navigation size={12} /></span><div><strong>Passage par Settat</strong><small>10:05 · En cours</small></div></div></div><button className="button button--dark detail-cta" onClick={() => notify(`Détails de la mission ${selectedTruck.id} ouverts`)}>Ouvrir la mission <ArrowUpRight size={16} /></button></aside>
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
