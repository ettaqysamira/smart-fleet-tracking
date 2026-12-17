import { useCallback, useEffect, useState } from 'react'
import {
  AlertTriangle,
  ArrowLeft,
  ArrowUpRight,
  Check,
  Camera,
  Clock3,
  Gauge,
  MapPin,
  MessageSquareText,
  MoreHorizontal,
  Navigation,
  Phone,
  RefreshCw,
  Search,
  Truck,
  Zap,
} from 'lucide-react'
import { useMapLibreFleetMap, type FleetRouteState } from './maplibre-fleet-map'
import type { SectionTruck } from './section-views'
import { telemetryLabel, type LiveAlert } from './tracking'

type TrackingFilter = 'Tous' | SectionTruck['status']

type TrackingWorkspaceProps = {
  trucks: SectionTruck[]
  selectedTruck: SectionTruck
  focusedTruckId: string | null
  lastUpdate: string | null
  alerts: LiveAlert[]
  onSelectTruck: (truckId: string) => void
  onViewTruck: (truckId: string) => void
  onBackToVehicles: () => void
  onNotify: (message: string) => void
}

const filters: Array<{ label: TrackingFilter; tone?: string }> = [
  { label: 'Tous' },
  { label: 'En route', tone: 'green' },
  { label: 'À l’arrêt', tone: 'gray' },
  { label: 'À risque', tone: 'orange' },
]

function statusTone(status: SectionTruck['status']) {
  return status === 'À risque' ? 'risk' : status === 'À l’arrêt' ? 'stopped' : 'moving'
}

function statusLabel(status: SectionTruck['status']) {
  return status === 'En route' ? 'En mouvement' : status
}

function syncLabel(lastUpdate: string | null) {
  if (!lastUpdate) return 'En attente du flux GPS'
  const elapsed = Math.max(0, Math.floor((Date.now() - Date.parse(lastUpdate)) / 1000))
  return elapsed <= 1 ? 'Mise à jour à l’instant' : `Mise à jour il y a ${elapsed} s`
}

function formatRouteDistance(distanceKm: number) {
  return distanceKm < 10 ? `${distanceKm.toFixed(1)} km` : `${Math.round(distanceKm)} km`
}

function formatRouteDuration(durationMin: number) {
  const roundedMinutes = Math.max(1, Math.round(durationMin))
  const hours = Math.floor(roundedMinutes / 60)
  const minutes = roundedMinutes % 60
  return hours ? `${hours} h ${minutes.toString().padStart(2, '0')} min` : `${minutes} min`
}

export function TrackingWorkspace({ trucks, selectedTruck, focusedTruckId, lastUpdate, alerts, onSelectTruck, onViewTruck, onBackToVehicles, onNotify }: TrackingWorkspaceProps) {
  const [filter, setFilter] = useState<TrackingFilter>('Tous')
  const [trafficMode, setTrafficMode] = useState('Trafic live')
  const [vehicleQuery, setVehicleQuery] = useState('')
  const [routeStates, setRouteStates] = useState<Record<string, FleetRouteState>>({})
  const isFocused = focusedTruckId === selectedTruck.id
  const selectedDotTone = selectedTruck.status === 'À risque' ? 'orange' : selectedTruck.status === 'À l’arrêt' ? 'gray' : 'green'

  const selectTruck = useCallback((truckId: string) => {
    onSelectTruck(truckId)
    onViewTruck(truckId)
  }, [onSelectTruck, onViewTruck])
  const filteredTrucks = trucks.filter((truck) => {
    const matchesStatus = filter === 'Tous' || truck.status === filter
    const normalizedQuery = vehicleQuery.trim().toLocaleLowerCase('fr')
    const matchesQuery = !normalizedQuery || `${truck.id} ${truck.name} ${truck.driver} ${truck.destination}`.toLocaleLowerCase('fr').includes(normalizedQuery)
    return matchesStatus && matchesQuery
  })
  const mapTrucks = (isFocused ? [selectedTruck] : filteredTrucks)
    .map((truck) => ({
      ...truck,
      mission: truck.route,
      telemetryState: truck.telemetryState ?? 'offline',
      recordedAt: truck.recordedAt ?? null,
      receivedAt: truck.receivedAt ?? null,
    }))

  const moving = trucks.filter((truck) => truck.status === 'En route').length
  const stopped = trucks.filter((truck) => truck.status === 'À l’arrêt').length
  const risks = trucks.filter((truck) => truck.status === 'À risque').length
  const visibleMoving = filteredTrucks.filter((truck) => truck.status === 'En route').length
  const visibleStopped = filteredTrucks.filter((truck) => truck.status === 'À l’arrêt').length
  const visibleRisks = filteredTrucks.filter((truck) => truck.status === 'À risque').length
  const liveCount = filteredTrucks.filter((truck) => truck.telemetryState === 'live').length
  const simulatedCount = filteredTrucks.filter((truck) => truck.telemetryState === 'simulated').length
  const offlineCount = filteredTrucks.length - liveCount - simulatedCount
  const averageSpeed = trucks.length ? Math.round(trucks.reduce((sum, truck) => sum + truck.speed, 0) / trucks.length) : 0
  const activeAlerts = alerts.filter((alert) => !alert.acknowledged)
  const showCctv = selectedTruck.status === 'En route'
    || (selectedTruck.status === 'À risque' && selectedTruck.speed > 2)
  const selectedRouteState = routeStates[selectedTruck.id]
  const handleRouteState = useCallback((truckId: string, state: FleetRouteState) => {
    setRouteStates((current) => ({ ...current, [truckId]: state }))
  }, [])

  useEffect(() => {
    if (!isFocused && filteredTrucks.length > 0 && !filteredTrucks.some((truck) => truck.id === selectedTruck.id)) {
      onSelectTruck(filteredTrucks[0].id)
    }
  }, [filteredTrucks, isFocused, onSelectTruck, selectedTruck.id])

  useMapLibreFleetMap(mapTrucks, selectedTruck.id, selectTruck, '.tracking-map-canvas', isFocused, handleRouteState)

  return <section className={`reference-section-view tracking-workspace ${isFocused ? 'tracking-workspace--focused' : ''}`}>
    <div className="tracking-commandbar">
      <div className="tracking-command-title">
        <div className="tracking-command-icon"><MapPin size={18} /></div>
        <div><p className="panel-kicker">{isFocused ? 'Vue détaillée · suivi automatique' : 'Vue globale · toute la flotte'}</p><h1>{isFocused ? `Suivi de ${selectedTruck.id}` : 'Suivi en temps réel'}</h1><span>{isFocused ? `${selectedTruck.name} · ${selectedTruck.driver}` : 'Couverture Maroc · opérations de la flotte'}</span></div>
      </div>
      <div className="tracking-command-actions">
        {isFocused ? <button className="tracking-back-button" onClick={onBackToVehicles}><ArrowLeft size={14} /> Retour à toute la flotte</button> : <>
        <div className="tracking-filter-group" aria-label="Filtrer la flotte">
          {filters.map((item) => <button className={`tracking-filter ${filter === item.label ? 'tracking-filter--active' : ''}`} key={item.label} onClick={() => setFilter(item.label)}>{item.tone && <i className={`tracking-filter-dot tracking-filter-dot--${item.tone}`} />}{item.label}<span>{item.label === 'Tous' ? trucks.length : trucks.filter((truck) => truck.status === item.label).length}</span></button>)}
        </div>
        <label className="tracking-traffic-select"><span>Mode</span><select value={trafficMode} onChange={(event) => setTrafficMode(event.target.value)}><option>Trafic live</option><option>Trafic standard</option><option>Sans trafic</option></select></label>
        <span className="tracking-live-state"><i /> {syncLabel(lastUpdate)}</span>
        </>}
      </div>
    </div>

    <div className={`tracking-layout ${isFocused ? 'tracking-layout--focused' : ''}`}>
      {!isFocused && <>
      <aside className="tracking-panel tracking-actions-panel">
        <div className="tracking-panel-heading"><div><p className="panel-kicker">Suivi de la flotte</p><h2>Véhicules <span>{filteredTrucks.length}</span></h2></div><button className="tracking-icon-button" onClick={() => onNotify('Liste des véhicules actualisée')} aria-label="Actualiser la liste"><RefreshCw size={15} /></button></div>
        <label className="tracking-vehicle-search"><Search size={14} /><input value={vehicleQuery} onChange={(event) => setVehicleQuery(event.target.value)} placeholder="Rechercher un véhicule…" /></label>
        <div className="tracking-vehicle-list" aria-label="Véhicules suivis">
          {filteredTrucks.length === 0 && <p className="tracking-vehicle-empty">Aucun véhicule ne correspond à ces filtres.</p>}
          {filteredTrucks.map((truck) => <button className={`tracking-vehicle-row ${selectedTruck.id === truck.id ? 'tracking-vehicle-row--selected' : ''}`} key={truck.id} onClick={() => selectTruck(truck.id)}>
            <span className={`tracking-vehicle-icon tracking-vehicle-icon--${statusTone(truck.status)}`}><Truck size={15} /></span>
            <span className="tracking-vehicle-copy"><strong>{truck.id}<i className={`tracking-filter-dot tracking-filter-dot--${statusTone(truck.status) === 'moving' ? 'green' : statusTone(truck.status) === 'risk' ? 'orange' : 'gray'}`} /></strong><small>{truck.name} · {truck.driver}</small><em>{truck.destination}</em></span>
            <span className="tracking-vehicle-value"><b>{truck.status === 'En route' ? `${Math.round(truck.speed)} km/h` : truck.status === 'À risque' && truck.speed > 2 ? `${Math.round(truck.speed)} km/h` : 'À l’arrêt'}</b><small>{telemetryLabel(truck.telemetryState ?? 'offline')}</small></span>
          </button>)}
        </div>
        {activeAlerts.length > 0 && <div className="tracking-live-alert-feed"><div className="tracking-live-alert-heading"><span><i /> Alertes reçues en direct</span><b>{activeAlerts.length}</b></div>{activeAlerts.slice(0, 3).map((alert) => { const truck = trucks.find((item) => item.deviceId === alert.deviceId || item.id === alert.deviceId); return <button className="tracking-live-alert-row" key={`${alert.id ?? alert.deviceId}-${alert.triggeredAt}`} onClick={() => truck && selectTruck(truck.id)}><span className={`tracking-live-alert-icon tracking-live-alert-icon--${alert.severity === 'CRITICAL' ? 'critical' : 'warning'}`}><AlertTriangle size={13} /></span><span><strong>{truck?.id ?? alert.deviceId} · {alert.type.replaceAll('_', ' ')}</strong><small>{alert.message}</small></span><ArrowUpRight size={13} /></button> })}</div>}
      </aside>
      </>}

      <section className="tracking-panel tracking-map-panel">
        <div className="tracking-map-heading"><div><p className="panel-kicker">Carte live · {isFocused ? selectedTruck.id : trafficMode.toLowerCase()}</p><h2>{isFocused ? `Position de ${selectedTruck.name}` : 'Positions des véhicules actifs'}</h2></div><div className="tracking-map-heading-actions"><span><i className={`tracking-filter-dot tracking-filter-dot--${isFocused ? selectedDotTone : liveCount ? 'green' : simulatedCount ? 'orange' : 'gray'}`} /> {isFocused ? telemetryLabel(selectedTruck.telemetryState ?? 'offline') : `${liveCount} GPS live · ${simulatedCount} simulés · ${offlineCount} hors ligne`}</span><button className="tracking-icon-button" onClick={() => onNotify('Carte actualisée')} aria-label="Carte actualisée"><RefreshCw size={16} /></button></div></div>
        <div className="tracking-map-canvas" aria-label={isFocused ? `Position GPS du véhicule ${selectedTruck.id}` : 'Carte de suivi des camions'}>
          <div className="tracking-map-badge"><span className={`tracking-map-badge-pulse tracking-map-badge-pulse--${liveCount ? 'live' : simulatedCount ? 'simulated' : 'offline'}`} /> {isFocused ? `Suivi · ${selectedTruck.id}` : `${filteredTrucks.length} véhicules affichés`}<small>{lastUpdate ? syncLabel(lastUpdate) : simulatedCount > 0 ? 'Données simulées en mouvement' : 'En attente de positions GPS'}</small></div>
          {!isFocused && activeAlerts[0] && <button className="tracking-map-incident" onClick={() => { const truck = trucks.find((item) => item.deviceId === activeAlerts[0].deviceId || item.id === activeAlerts[0].deviceId); if (truck) selectTruck(truck.id) }}><AlertTriangle size={14} /><span><strong>{activeAlerts[0].type.replaceAll('_', ' ')}</strong><small>{activeAlerts[0].message}</small></span><ArrowUpRight size={14} /></button>}
          {!isFocused && <div className="tracking-map-footer"><span><i className="tracking-filter-dot tracking-filter-dot--green" /> En route <b>{visibleMoving}</b></span><span><i className="tracking-filter-dot tracking-filter-dot--orange" /> À risque <b>{visibleRisks}</b></span><span><i className="tracking-filter-dot tracking-filter-dot--gray" /> À l’arrêt <b>{visibleStopped}</b></span></div>}
        </div>
      </section>

      <aside className="tracking-panel tracking-detail-panel">
        <div className="tracking-panel-heading"><div><p className="panel-kicker">{isFocused ? 'Véhicule suivi' : 'Camion sélectionné'}</p><h2>{selectedTruck.id}</h2></div><button className="tracking-icon-button" onClick={() => onNotify('Options du camion ouvertes')} aria-label="Options du camion"><MoreHorizontal size={17} /></button></div>
        <div className="tracking-truck-visual">{selectedTruck.vehiclePhoto ? <img src={selectedTruck.vehiclePhoto} alt={`Camion ${selectedTruck.name}, matricule ${selectedTruck.id}`} /> : <Truck size={74} strokeWidth={1.15} />}<span>{statusLabel(selectedTruck.status)}</span></div>
        <div className="tracking-driver-summary"><div className="tracking-driver-photo">{selectedTruck.photo ? <img src={selectedTruck.photo} alt={`Photo de ${selectedTruck.driver}`} /> : selectedTruck.initials}</div><div><strong>{selectedTruck.driver}</strong><span>Conducteur · {selectedTruck.name}</span><small><i className={`tracking-filter-dot tracking-filter-dot--${statusTone(selectedTruck.status) === 'risk' ? 'orange' : statusTone(selectedTruck.status) === 'stopped' ? 'gray' : 'green'}`} /> {selectedTruck.status}</small></div><button className="tracking-icon-button" onClick={() => onNotify(`Appel de ${selectedTruck.driver}`)} aria-label="Appeler le conducteur"><Phone size={15} /></button></div>
        <div className="tracking-route-summary"><div><small>Départ</small><strong>{selectedTruck.origin}</strong><span>Origine</span></div><div className="tracking-route-line"><i /><b /><i /></div><div><small>Arrivée prévue</small><strong>{selectedTruck.destination}</strong><span>{selectedTruck.eta}</span></div></div>
        {selectedTruck.stops && selectedTruck.stops.length > 0 && <div className="tracking-route-stops"><small>Arrêts prévus</small><div>{selectedTruck.stops.map((stop, index) => <span key={`${stop.label}-${index}`}><i />{stop.label}</span>)}</div></div>}
        <div className={`tracking-route-metrics tracking-route-metrics--${selectedRouteState?.status ?? 'loading'}`} aria-live="polite">
          {selectedRouteState?.status === 'ready' && <><div><small>Distance routière</small><strong>{formatRouteDistance(selectedRouteState.distanceKm ?? 0)}</strong></div><div><small>Durée estimée</small><strong>{formatRouteDuration(selectedRouteState.durationMin ?? 0)}</strong></div><span>Itinéraire réel · {selectedRouteState.source === 'valhalla' ? 'Valhalla truck' : 'OSRM'}</span></>}
          {selectedRouteState?.status === 'error' && <span role="alert">{selectedRouteState.error}</span>}
          {(!selectedRouteState || selectedRouteState.status === 'loading') && <span>Calcul du trajet routier en cours…</span>}
        </div>
        <div className="tracking-detail-progress"><div><strong>Position GPS</strong><span>{telemetryLabel(selectedTruck.telemetryState ?? 'offline')}</span></div><small>{selectedTruck.lat.toFixed(5)}, {selectedTruck.lon.toFixed(5)} · {selectedTruck.source || 'aucune source'}</small></div>
        <div className="tracking-metric-grid"><div><span><Gauge size={13} /> Vitesse</span><strong>{Math.round(selectedTruck.speed)} <small>km/h</small></strong></div><div><span><Zap size={13} /> Carburant</span><strong>{selectedTruck.fuel}<small>%</small></strong></div><div><span><Clock3 size={13} /> ETA</span><strong>{selectedTruck.eta}</strong></div><div><span><Navigation size={13} /> GPS</span><strong>{telemetryLabel(selectedTruck.telemetryState ?? 'offline')}</strong></div></div>
        {showCctv && <section className="tracking-cctv-section" aria-label={`Caméras CCTV du véhicule ${selectedTruck.id}`}>
          <div className="tracking-cctv-heading"><div><p className="panel-kicker">CCTV · {selectedTruck.id}</p><h3>Caméras embarquées</h3></div><span className="tracking-cctv-status"><i /> Flux à configurer</span></div>
          <div className="tracking-cctv-list">{[{ id: 'CAM 01', label: 'Cabine' }, { id: 'CAM 02', label: 'Route' }].map((camera) => <div className="tracking-cctv-feed" key={camera.id}>
            <div className="tracking-cctv-feed-label">{camera.id} · {camera.label}</div>
            <span className="tracking-cctv-placeholder"><Camera size={19} /><small>Source vidéo non connectée</small></span>
            <span className="tracking-cctv-offline">HORS LIGNE</span>
          </div>)}</div>
        </section>}
        <div className={`tracking-detail-alert tracking-detail-alert--${statusTone(selectedTruck.status)}`}><AlertTriangle size={15} /><span>{selectedTruck.status === 'À risque' ? 'Cette mission nécessite une vérification.' : selectedTruck.status === 'À l’arrêt' ? 'Le camion est actuellement à l’arrêt.' : 'Le trajet est suivi normalement.'}</span></div>
        <div className="tracking-detail-actions"><button className="tracking-secondary-button" onClick={() => onNotify(`Message envoyé à ${selectedTruck.driver}`)}><MessageSquareText size={14} /> Message</button><button className="tracking-primary-button" onClick={() => onNotify(`Mission ${selectedTruck.id} ouverte`)}>Ouvrir la mission <ArrowUpRight size={14} /></button></div>
      </aside>
    </div>

    {!isFocused && <div className="tracking-kpi-grid">
      <article className="tracking-kpi-card"><div><span>Camions en mouvement</span><Truck size={16} /></div><strong>{moving}<small> / {trucks.length}</small></strong><p><i className="tracking-kpi-line tracking-kpi-line--green" /> Flux GPS reçu</p></article>
      <article className="tracking-kpi-card"><div><span>Suivi à l’heure</span><Clock3 size={16} /></div><strong>94.2<small>%</small></strong><p><Check size={14} /> +2.4 pts cette semaine</p></article>
      <article className="tracking-kpi-card tracking-kpi-card--risk"><div><span>Missions à risque</span><AlertTriangle size={16} /></div><strong>{activeAlerts.length || risks}<small> mission{(activeAlerts.length || risks) > 1 ? 's' : ''}</small></strong><p>{activeAlerts.length ? 'Alertes non acquittées' : `${stopped} arrêt${stopped > 1 ? 's' : ''} à surveiller`}</p></article>
      <article className="tracking-kpi-card"><div><span>Vitesse moyenne</span><Gauge size={16} /></div><strong>{averageSpeed}<small> km/h</small></strong><p><MapPin size={14} /> Événements GPS reçus</p></article>
    </div>}
  </section>
}
