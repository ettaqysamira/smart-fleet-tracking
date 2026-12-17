import {
  AlertTriangle,
  ArrowUpRight,
  BarChart3,
  Bell,
  Check,
  ChevronDown,
  Clock3,
  Download,
  Fuel,
  Gauge,
  Hash,
  MapPinned,
  MoreHorizontal,
  Navigation,
  Package,
  Route,
  Settings,
  ShieldCheck,
  SlidersHorizontal,
  Truck,
  UserRound,
  Users,
  Zap,
} from 'lucide-react'
import { useEffect, useState, type ChangeEvent, type FormEvent } from 'react'
import { TrackingWorkspace } from './tracking-workspace'
import type { LiveAlert, TelemetryState } from './tracking'
import { vehiclePhotos } from './fleet-media'

export type SectionTruck = {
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
  status: 'En route' | 'À l’arrêt' | 'À risque'
  speed: number
  fuel: number
  temperature: number
  lat: number
  lon: number
  tripId?: number | null
  heading?: number
  simulated: boolean
  source: string
  hasBackendPosition?: boolean
  telemetryState?: TelemetryState
  recordedAt?: string | null
  receivedAt?: string | null
  start: { lat: number; lon: number; label: string }
  end: { lat: number; lon: number; label: string }
  stops?: Array<{ lat: number; lon: number; label: string }>
}

export type SectionDriver = {
  id: string
  name: string
  phone: string
  email?: string | null
  hireDate?: string | null
  vehicleId: string | null
  initials: string
  photo?: string
}

export type VehicleRecordStatus = 'ACTIVE' | 'MAINTENANCE' | 'ARCHIVED'
export type CreateDriverInput = {
  firstName: string
  lastName: string
  email: string | null
  phone: string | null
  hireDate: string | null
  vehicleId: string | null
  photo?: string
}
export type CreateVehicleInput = {
  registration: string
  brand: string
  model: string
  year: number | null
  status: VehicleRecordStatus
  profileId: number | null
  databaseDeviceId: number | null
  driverId: string | null
  vehiclePhoto?: string
}

type SectionViewProps = {
  activeNav: string
  fleet: SectionTruck[]
  drivers: SectionDriver[]
  focusedTrackingTruckId: string | null
  selectedTruck: SectionTruck
  lastUpdate: string | null
  onSelectTruck: (truckId: string) => void
  onViewTruck: (truckId: string) => void
  onBackToVehicles: () => void
  onNotify: (message: string) => void
  alerts: LiveAlert[]
  onCreateDriver: (driver: CreateDriverInput) => string | null
  onCreateVehicle: (vehicle: CreateVehicleInput) => string | null
}

type CreateKind = 'vehicle' | 'driver' | 'device' | 'alert' | 'reading' | 'optimization' | 'report'
const maxVehicleYear = new Date().getFullYear() + 1

const createCopy: Record<CreateKind, { title: string; submit: string; fields: Array<{ label: string; name: string; placeholder: string }> }> = {
  vehicle: { title: 'Ajouter un véhicule', submit: 'Ajouter le véhicule', fields: [] },
  driver: { title: 'Ajouter un conducteur', submit: 'Ajouter le conducteur', fields: [] },
  device: { title: 'Connecter un boîtier GPS', submit: 'Connecter le boîtier', fields: [{ label: 'Identifiant du boîtier', name: 'device', placeholder: 'Ex. GPS-520' }, { label: 'Véhicule', name: 'vehicle', placeholder: 'Ex. SF-520' }, { label: 'Fournisseur', name: 'provider', placeholder: 'Ex. Traccar' }] },
  alert: { title: 'Créer une règle d’alerte', submit: 'Créer la règle', fields: [{ label: 'Nom de la règle', name: 'name', placeholder: 'Ex. Température élevée' }, { label: 'Seuil', name: 'threshold', placeholder: 'Ex. 90 km/h' }, { label: 'Véhicule concerné', name: 'vehicle', placeholder: 'Ex. Tous les véhicules' }] },
  reading: { title: 'Ajouter un relevé carburant', submit: 'Ajouter le relevé', fields: [{ label: 'Véhicule', name: 'vehicle', placeholder: 'Ex. SF-214' }, { label: 'Quantité (litres)', name: 'liters', placeholder: 'Ex. 45' }, { label: 'Kilométrage', name: 'odometer', placeholder: 'Ex. 78234 km' }] },
  optimization: { title: 'Créer une optimisation', submit: 'Lancer le calcul', fields: [{ label: 'Mission', name: 'mission', placeholder: 'Ex. Livraison Casablanca → Rabat' }, { label: 'Objectif', name: 'objective', placeholder: 'Ex. Réduire la durée' }, { label: 'Camions disponibles', name: 'vehicle', placeholder: 'Ex. SF-214, SF-089' }] },
  report: { title: 'Nouveau rapport', submit: 'Générer le rapport', fields: [{ label: 'Nom du rapport', name: 'name', placeholder: 'Ex. Bilan mensuel flotte' }, { label: 'Période', name: 'period', placeholder: 'Ex. Décembre 2026' }, { label: 'Format', name: 'format', placeholder: 'PDF ou Excel' }] },
}

function CreateDialog({ kind, fleet, drivers, onClose, onSubmit, onCreateDriver, onCreateVehicle }: {
  kind: CreateKind
  fleet: SectionTruck[]
  drivers: SectionDriver[]
  onClose: () => void
  onSubmit: (kind: CreateKind, label: string) => void
  onCreateDriver: (driver: CreateDriverInput) => string | null
  onCreateVehicle: (vehicle: CreateVehicleInput) => string | null
}) {
  const copy = createCopy[kind]
  const [error, setError] = useState('')
  const [photoDataUrl, setPhotoDataUrl] = useState<string | null>(null)
  const [photoLoading, setPhotoLoading] = useState(false)
  const availableVehicles = fleet.filter((truck) => !drivers.some((driver) => driver.vehicleId === truck.id))
  const availableDrivers = drivers.filter((driver) => driver.vehicleId === null)
  const handlePhotoChange = (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0]
    if (!file) return
    if (!file.type.startsWith('image/')) {
      setPhotoDataUrl(null)
      setError('Veuillez sélectionner un fichier image.')
      event.target.value = ''
      return
    }
    if (file.size > 5 * 1024 * 1024) {
      setPhotoDataUrl(null)
      setError('L’image ne doit pas dépasser 5 Mo.')
      event.target.value = ''
      return
    }

    setError('')
    setPhotoLoading(true)
    const reader = new FileReader()
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        setPhotoDataUrl(reader.result)
      } else {
        setError('Impossible de lire cette image.')
      }
      setPhotoLoading(false)
    }
    reader.onerror = () => {
      setError('Impossible de lire cette image.')
      setPhotoLoading(false)
    }
    reader.readAsDataURL(file)
  }
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if ((kind === 'driver' || kind === 'vehicle') && photoLoading) {
      setError('Veuillez patienter pendant le chargement de l’image.')
      return
    }
    const data = new FormData(event.currentTarget)
    if (kind === 'driver') {
      const errorMessage = onCreateDriver({
        firstName: String(data.get('firstName') ?? '').trim(),
        lastName: String(data.get('lastName') ?? '').trim(),
        email: String(data.get('email') ?? '').trim() || null,
        phone: String(data.get('phone') ?? '').trim() || null,
        hireDate: String(data.get('hireDate') ?? '') || null,
        vehicleId: String(data.get('vehicleId') ?? '') || null,
        photo: photoDataUrl ?? undefined,
      })
      if (errorMessage) {
        setError(errorMessage)
        return
      }
      onClose()
      return
    }
    if (kind === 'vehicle') {
      const statusValue = String(data.get('status') ?? 'ACTIVE')
      const status = statusValue === 'MAINTENANCE' || statusValue === 'ARCHIVED' ? statusValue : 'ACTIVE'
      const errorMessage = onCreateVehicle({
        registration: String(data.get('registration') ?? '').trim(),
        brand: String(data.get('brand') ?? '').trim(),
        model: String(data.get('model') ?? '').trim(),
        year: String(data.get('year') ?? '').trim() ? Number(data.get('year')) : null,
        status,
        profileId: String(data.get('profileId') ?? '').trim() ? Number(data.get('profileId')) : null,
        databaseDeviceId: String(data.get('databaseDeviceId') ?? '').trim() ? Number(data.get('databaseDeviceId')) : null,
        driverId: String(data.get('driverId') ?? '') || null,
        vehiclePhoto: photoDataUrl ?? undefined,
      })
      if (errorMessage) {
        setError(errorMessage)
        return
      }
      onClose()
      return
    }
    const label = String(data.get(copy.fields[0].name) || copy.title)
    onSubmit(kind, label)
  }
  const PhotoIcon = kind === 'driver' ? UserRound : Truck
  return <div className="entity-modal-backdrop" onClick={onClose}><form className="entity-modal" onClick={(event) => event.stopPropagation()} onSubmit={submit}><div className="entity-modal-header"><div><p className="panel-kicker">Smart Fleet</p><h2>{copy.title}</h2></div><button type="button" className="icon-button" onClick={onClose} aria-label="Fermer">×</button></div>
    {kind === 'driver' ? <>
      <label className="entity-field">Prénom<input name="firstName" placeholder="Ex. Amine" autoComplete="given-name" maxLength={100} required /></label>
      <label className="entity-field">Nom<input name="lastName" placeholder="Ex. Haddad" autoComplete="family-name" maxLength={100} required /></label>
      <div className="entity-image-field"><span className="entity-image-title">Photo du conducteur <small>Optionnelle · image jusqu’à 5 Mo</small></span><label className="entity-image-picker"><input type="file" accept="image/*" onChange={handlePhotoChange} aria-label="Choisir une photo du conducteur" />{photoDataUrl ? <img src={photoDataUrl} alt="Aperçu du conducteur" /> : <span className="entity-image-placeholder"><PhotoIcon size={22} /><b>Choisir une photo</b></span>}</label><small className="entity-image-help">{photoLoading ? 'Chargement de l’image…' : photoDataUrl ? 'Photo prête à être ajoutée' : 'Formats image courants acceptés'}</small></div>
      <label className="entity-field">E-mail<input name="email" type="email" placeholder="Ex. amine@example.com" autoComplete="email" maxLength={255} /></label>
      <label className="entity-field">Téléphone<input name="phone" type="tel" placeholder="Ex. 06 00 00 00 00" autoComplete="tel" maxLength={30} /></label>
      <label className="entity-field">Date d’embauche<input name="hireDate" type="date" /></label>
      <label className="entity-field">Véhicule affecté<select name="vehicleId" defaultValue=""><option value="">{availableVehicles.length ? 'Aucun véhicule (affecter plus tard)' : 'Aucun véhicule disponible'}</option>{availableVehicles.map((truck) => <option value={truck.id} key={truck.id}>{truck.id} · {truck.name}</option>)}</select></label>
    </> : kind === 'vehicle' ? <>
      <label className="entity-field">Matricule<input name="registration" placeholder="Ex. SF-520" maxLength={20} required /></label>
      <div className="entity-image-field"><span className="entity-image-title">Photo du véhicule <small>Optionnelle · image jusqu’à 5 Mo</small></span><label className="entity-image-picker entity-image-picker--vehicle"><input type="file" accept="image/*" onChange={handlePhotoChange} aria-label="Choisir une photo du véhicule" />{photoDataUrl ? <img src={photoDataUrl} alt="Aperçu du véhicule" /> : <span className="entity-image-placeholder"><PhotoIcon size={22} /><b>Choisir une photo</b></span>}</label><small className="entity-image-help">{photoLoading ? 'Chargement de l’image…' : photoDataUrl ? 'Photo prête à être ajoutée' : 'Formats image courants acceptés'}</small></div>
      <label className="entity-field">Marque<input name="brand" placeholder="Ex. Volvo" maxLength={80} /></label>
      <label className="entity-field">Modèle<input name="model" placeholder="Ex. FH 500" maxLength={80} /></label>
      <label className="entity-field">Année<input name="year" type="number" min={1900} max={maxVehicleYear} step={1} placeholder="Ex. 2024" /></label>
      <label className="entity-field">Statut en base<select name="status" defaultValue="ACTIVE"><option value="ACTIVE">Actif</option><option value="MAINTENANCE">En maintenance</option><option value="ARCHIVED">Archivé</option></select></label>
      <label className="entity-field">ID du profil véhicule (optionnel)<input name="profileId" type="number" min={1} step={1} placeholder="ID d’un profil existant" /></label>
      <label className="entity-field">ID du boîtier GPS (optionnel)<input name="databaseDeviceId" type="number" min={1} step={1} placeholder="ID d’un boîtier existant" /></label>
      <label className="entity-field">Conducteur affecté<select name="driverId" defaultValue=""><option value="">{availableDrivers.length ? 'Aucun conducteur (affecter plus tard)' : 'Aucun conducteur disponible'}</option>{availableDrivers.map((driver) => <option value={driver.id} key={driver.id}>{driver.name}</option>)}</select></label>
    </> : copy.fields.map((field) => <label className="entity-field" key={field.name}>{field.label}<input name={field.name} placeholder={field.placeholder} required /></label>)}
    {error && <p className="entity-form-error" role="alert">{error}</p>}
    <div className="entity-modal-actions"><button type="button" className="button button--secondary" onClick={onClose}>Annuler</button><button type="submit" className="button button--primary">{copy.submit} <ArrowUpRight size={14} /></button></div></form></div>
}

const statusClass = (status: SectionTruck['status']) => status === 'À risque' ? 'risk' : status === 'À l’arrêt' ? 'stopped' : 'moving'

function inferCreateKind(title: string): CreateKind | undefined {
  if (title === 'Véhicules') return 'vehicle'
  if (title === 'Conducteurs') return 'driver'
  if (title === 'Suivi GPS') return 'device'
  if (title === 'Alertes') return 'alert'
  if (title === 'Consommation') return 'reading'
  if (title === 'Optimisation') return 'optimization'
  if (title === 'Rapports') return 'report'
  return undefined
}

function createLabel(kind: CreateKind) {
  return ({ vehicle: 'Ajouter un véhicule', driver: 'Ajouter un conducteur', device: 'Connecter un boîtier', alert: 'Créer une alerte', reading: 'Ajouter un relevé', optimization: 'Nouvelle optimisation', report: 'Nouveau rapport' })[kind]
}

function SectionHeader({ eyebrow, title, description, action, onAction, createKind, onCreated, fleet, drivers, onCreateDriver, onCreateVehicle }: {
  eyebrow: string
  title: string
  description: string
  action?: string
  onAction?: () => void
  createKind?: CreateKind
  onCreated?: (kind: CreateKind, label: string) => void
  fleet: SectionTruck[]
  drivers: SectionDriver[]
  onCreateDriver: (driver: CreateDriverInput) => string | null
  onCreateVehicle: (vehicle: CreateVehicleInput) => string | null
}) {
  const [modalOpen, setModalOpen] = useState(false)
  const inferredKind = createKind ?? inferCreateKind(title)
  const CreateIcon = inferredKind === 'vehicle' ? Truck : inferredKind === 'driver' ? UserRound : Package
  const primaryIsCreate = Boolean(inferredKind && (action?.toLowerCase().includes('lancer') || action?.toLowerCase().includes('nouveau')))
  const openCreate = (_kind: CreateKind) => setModalOpen(true)
  const clickAction = () => primaryIsCreate && inferredKind ? openCreate(inferredKind) : onAction?.()
  useEffect(() => {
    const handler = (event: Event) => {
      const detail = (event as CustomEvent<{ kind: CreateKind; label: string }>).detail
      onCreated?.(detail.kind, detail.label)
    }
    window.addEventListener('smart-fleet:entity-created', handler)
    return () => window.removeEventListener('smart-fleet:entity-created', handler)
  }, [onCreated])
  return <><div className="section-page-header"><div><p className="eyebrow">{eyebrow}</p><h1>{title}</h1><p>{description}</p></div><div className="section-header-actions">{inferredKind && !primaryIsCreate && <button className="button button--secondary" onClick={() => openCreate(inferredKind)}><CreateIcon size={15} /> {createLabel(inferredKind)}</button>}{action && <button className="button button--primary" onClick={clickAction}>{primaryIsCreate && inferredKind ? <CreateIcon size={15} /> : <Download size={15} />} {action}</button>}</div></div>{modalOpen && inferredKind && <CreateDialog kind={inferredKind} fleet={fleet} drivers={drivers} onCreateDriver={onCreateDriver} onCreateVehicle={onCreateVehicle} onClose={() => setModalOpen(false)} onSubmit={(kind, label) => { setModalOpen(false); onCreated?.(kind, label); window.dispatchEvent(new CustomEvent('smart-fleet:entity-created', { detail: { kind, label } })) }} />}</>
}

function SummaryCard({ icon: Icon, tone, value, label, note }: { icon: typeof Truck; tone: string; value: string; label: string; note: string }) {
  return <article className="section-summary-card panel"><span className={`section-summary-icon section-summary-icon--${tone}`}><Icon size={17} /></span><div><strong>{value}</strong><span>{label}</span><em>{note}</em></div></article>
}

export function SectionView({ activeNav, fleet, drivers, focusedTrackingTruckId, selectedTruck, lastUpdate, onSelectTruck, onViewTruck, onBackToVehicles, onNotify, alerts, onCreateDriver, onCreateVehicle }: SectionViewProps) {
  const moving = fleet.filter((truck) => truck.status === 'En route').length
  const risks = fleet.filter((truck) => truck.status === 'À risque').length
  const stopped = fleet.filter((truck) => truck.status === 'À l’arrêt').length
  const averageFuel = fleet.length ? Math.round(fleet.reduce((total, truck) => total + truck.fuel, 0) / fleet.length) : 0
  const createProps = { fleet, drivers, onCreateDriver, onCreateVehicle }

  useEffect(() => {
    const handler = (event: Event) => {
      const detail = (event as CustomEvent<{ kind: CreateKind; label: string }>).detail
      const messages: Record<CreateKind, string> = { vehicle: `Véhicule ${detail.label} ajouté`, driver: `Conducteur ${detail.label} ajouté`, device: `Boîtier ${detail.label} connecté`, alert: `Règle ${detail.label} créée`, reading: `Relevé ${detail.label} ajouté`, optimization: `Optimisation ${detail.label} lancée`, report: `Rapport ${detail.label} généré` }
      onNotify(messages[detail.kind])
    }
    window.addEventListener('smart-fleet:entity-created', handler)
    return () => window.removeEventListener('smart-fleet:entity-created', handler)
  }, [onNotify])

  if (activeNav === "Vue d'ensemble") return null

  if (activeNav === 'Suivi GPS') return <TrackingWorkspace trucks={fleet} selectedTruck={selectedTruck} focusedTruckId={focusedTrackingTruckId} lastUpdate={lastUpdate} alerts={alerts} onSelectTruck={onSelectTruck} onViewTruck={onViewTruck} onBackToVehicles={onBackToVehicles} onNotify={onNotify} />

  if (activeNav === 'Véhicules') return <section className="reference-section-view section-page section-page--vehicles">
    <SectionHeader {...createProps} eyebrow="Gestion de la flotte" title="Véhicules" description="Consultez l’état, la mission et les dernières données de chaque camion." action="Exporter" onAction={() => onNotify('Export de la flotte préparé')} />
    <div className="section-summary-grid"><SummaryCard icon={Truck} tone="green" value={`${fleet.length}`} label="Véhicules suivis" note={`${moving} en mouvement`} /><SummaryCard icon={AlertTriangle} tone="orange" value={`${risks}`} label="À risque" note="Intervention recommandée" /><SummaryCard icon={Gauge} tone="blue" value={`${fleet.reduce((total, truck) => total + truck.speed, 0) / Math.max(1, fleet.length) | 0} km/h`} label="Vitesse moyenne" note="Sur le flux actuel" /><SummaryCard icon={Fuel} tone="purple" value={`${averageFuel}%`} label="Carburant moyen" note="Niveau estimé" /></div>
    <article className="section-vehicles-panel panel">
      <div className="section-panel-heading">
        <div><p className="panel-kicker">Parc roulant</p><h2>Vos véhicules <small>{fleet.length} au total</small></h2></div>
        <button className="icon-button" onClick={() => onNotify('Filtres véhicules ouverts')} aria-label="Filtrer les véhicules"><SlidersHorizontal size={17} /></button>
      </div>
      <div className="section-vehicle-grid">
        {fleet.map((truck, index) => <article className={`section-vehicle-card panel ${selectedTruck.id === truck.id ? 'section-vehicle-card--selected' : ''}`} key={truck.id}>
          <div className="section-vehicle-card-heading">
            <div><h3>{truck.name}</h3><span>{truck.status === 'En route' ? 'Mission en cours' : truck.status === 'À risque' ? 'Attention requise' : 'Véhicule à l’arrêt'}</span></div>
            <span className={`section-vehicle-status section-vehicle-status--${statusClass(truck.status)}`}><i />{truck.status}</span>
          </div>
          <div className="section-vehicle-art">
            <img className="section-truck-photo" src={truck.vehiclePhoto ?? vehiclePhotos[index % vehiclePhotos.length]} alt={`Camion ${truck.name}, matricule ${truck.id}`} loading="lazy" decoding="async" />
            <div className="section-vehicle-plate"><span>FLOTTE</span><strong>{truck.id}</strong></div>
          </div>
          <div className="section-vehicle-driver">
            <div className="section-vehicle-avatar" style={truck.photo ? { backgroundImage: `url("${truck.photo}")` } : undefined}>{truck.initials}</div>
            <div className="section-vehicle-driver-copy"><span>Conducteur</span><strong>{truck.driver}</strong></div>
            <span className="section-vehicle-driver-label"><Hash size={12} /> Matricule</span>
          </div>
          <div className="section-vehicle-route"><MapPinned size={14} /><span>{truck.origin}</span><i /><span>{truck.destination}</span></div>
          <div className="section-vehicle-metrics">
            <div><span><Gauge size={13} /> Vitesse</span><strong>{Math.round(truck.speed)} <small>km/h</small></strong></div>
            <div><span><Fuel size={13} /> Carburant</span><strong>{truck.fuel}<small>%</small></strong></div>
          </div>
          <button className="section-vehicle-action" onClick={() => onViewTruck(truck.id)}>Voir le suivi du véhicule <ArrowUpRight size={14} /></button>
        </article>)}
        {!fleet.length && <div className="section-vehicles-empty"><Truck size={24} /><strong>Aucun véhicule à afficher</strong><span>Ajoutez un véhicule pour commencer le suivi de votre flotte.</span></div>}
      </div>
    </article>
  </section>

  if (activeNav === 'Conducteurs') return <section className="reference-section-view section-page">
    <SectionHeader {...createProps} eyebrow="Ressources humaines" title="Conducteurs" description="Suivez l’affectation, la disponibilité et la conformité des chauffeurs." action="Rapport conducteurs" onAction={() => onNotify('Rapport conducteurs préparé')} />
    <div className="section-summary-grid"><SummaryCard icon={Users} tone="blue" value={`${drivers.length}`} label="Conducteurs enregistrés" note={`${drivers.filter((driver) => driver.vehicleId !== null).length} affectés`} /><SummaryCard icon={Clock3} tone="green" value="6h 12m" label="Conduite moyenne" note="Aujourd’hui" /><SummaryCard icon={ShieldCheck} tone="purple" value="98%" label="Conformité" note="+2.1 pts ce mois" /><SummaryCard icon={Bell} tone="orange" value="1" label="Repos à confirmer" note="À vérifier" /></div>
    <div className="section-driver-grid">{drivers.map((driver) => {
      const truck = fleet.find((vehicle) => vehicle.id === driver.vehicleId)
      return <article className="section-driver-card panel" key={driver.id}>
        <div className="section-driver-top"><div className="section-driver-avatar" style={driver.photo ? { backgroundImage: `url("${driver.photo}")` } : undefined}>{driver.initials}</div><div><strong>{driver.name}</strong><span>{driver.phone || 'Téléphone non renseigné'}</span><span>{truck ? `Véhicule · ${truck.id}` : 'Disponible · aucun véhicule affecté'}</span></div><button className="icon-button" onClick={() => onNotify(`Profil de ${driver.name} ouvert`)} aria-label={`Options de ${driver.name}`}><MoreHorizontal size={16} /></button></div>
        <div className="section-driver-route"><MapPinned size={14} /><span>{truck?.route ?? 'Aucune mission attribuée'}</span></div>
        <div className="section-driver-metrics"><div><span>Temps de conduite</span><strong>{truck ? '6h 12m' : '—'}</strong></div><div><span>Évaluation</span><strong>{truck ? '4.8/5' : '—'}</strong></div><div><span>Statut</span><strong className={`section-status-text ${truck ? `section-status-text--${statusClass(truck.status)}` : 'section-status-text--available'}`}>{truck?.status ?? 'Disponible'}</strong></div></div>
        <button className="section-card-link" disabled={!truck} onClick={() => truck && onSelectTruck(truck.id)}>{truck ? <>Voir le véhicule <ArrowUpRight size={13} /></> : 'Aucun véhicule affecté'}</button>
      </article>
    })}</div>
  </section>

  if (activeNav === 'Suivi GPS') return <section className="reference-section-view section-page">
    <SectionHeader {...createProps} eyebrow="Télémétrie" title="Suivi GPS" description="Visualisez les dernières positions reçues et la qualité du flux de localisation." action="Actualiser" onAction={() => onNotify('Flux GPS actualisé')} />
    <div className="section-summary-grid"><SummaryCard icon={Navigation} tone="green" value={`${moving}`} label="En déplacement" note="Positions reçues" /><SummaryCard icon={Clock3} tone="blue" value={lastUpdate ? 'À l’instant' : 'En attente'} label="Dernière synchronisation" note={lastUpdate ?? 'Aucune donnée'} /><SummaryCard icon={AlertTriangle} tone="orange" value={`${stopped}`} label="À l’arrêt" note="Surveillance active" /><SummaryCard icon={Zap} tone="purple" value="10 s" label="Fréquence GPS" note="Simulateur backend" /></div>
    <article className="gps-feed-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Flux temps réel</p><h2>Dernières positions des camions</h2></div><span className="live-feed-badge"><i /> Flux actif</span></div><div className="gps-feed-list">{fleet.map((truck) => <button className={`gps-feed-row ${selectedTruck.id === truck.id ? 'gps-feed-row--selected' : ''}`} key={truck.id} onClick={() => onSelectTruck(truck.id)}><span className={`gps-truck-icon gps-truck-icon--${statusClass(truck.status)}`}><Truck size={16} /></span><span className="gps-feed-copy"><strong>{truck.id} · {truck.name}</strong><small>{truck.lat.toFixed(5)}, {truck.lon.toFixed(5)} · {truck.source}</small></span><span className="gps-feed-value"><b>{Math.round(truck.speed)} km/h</b><small>{truck.status}</small></span><ArrowUpRight size={15} /></button>)}</div></article>
  </section>

  if (activeNav === 'Alertes') return <section className="reference-section-view section-page">
    <SectionHeader {...createProps} eyebrow="Centre de contrôle" title="Alertes" description="Traitez les événements qui demandent une vérification ou une action opérationnelle." action="Exporter les alertes" onAction={() => onNotify('Export des alertes préparé')} />
    <div className="section-summary-grid"><SummaryCard icon={AlertTriangle} tone="orange" value={`${risks + 2}`} label="Alertes ouvertes" note="À traiter aujourd’hui" /><SummaryCard icon={Gauge} tone="red" value="1" label="Excès de vitesse" note="Priorité haute" /><SummaryCard icon={Clock3} tone="purple" value={`${stopped}`} label="Arrêts prolongés" note="Depuis 45 min" /><SummaryCard icon={Check} tone="green" value="12" label="Résolues" note="Cette semaine" /></div>
    <div className="section-alert-layout"><article className="section-alert-list panel"><div className="section-panel-heading"><div><p className="panel-kicker">À traiter maintenant</p><h2>Alertes actives</h2></div><button className="button button--secondary" onClick={() => onNotify('Filtres d’alertes ouverts')}><SlidersHorizontal size={14} /> Filtrer</button></div>{fleet.map((truck, index) => <button className="section-alert-row" key={truck.id} onClick={() => onSelectTruck(truck.id)}><span className={`section-alert-severity section-alert-severity--${index % 3 === 1 ? 'high' : index % 3 === 2 ? 'medium' : 'low'}`}><AlertTriangle size={15} /></span><span><strong>{truck.id} · {index % 3 === 1 ? 'Vitesse élevée détectée' : index % 3 === 2 ? 'Sortie de zone possible' : 'Suivi à vérifier'}</strong><small>{truck.driver} · {truck.destination} · il y a {index + 2} min</small></span><span className="section-alert-state">Ouverte <ArrowUpRight size={13} /></span></button>)}</article><article className="alert-rules-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Automatisation</p><h2>Règles actives</h2></div><button className="icon-button" onClick={() => onNotify('Paramètres des règles ouverts')} aria-label="Paramètres des règles"><Settings size={16} /></button></div><div className="alert-rule"><span><Gauge size={15} /></span><div><strong>Vitesse maximale</strong><small>Déclencher au-dessus de 90 km/h</small></div><i className="toggle toggle--on" /></div><div className="alert-rule"><span><Clock3 size={15} /></span><div><strong>Arrêt prolongé</strong><small>Déclencher après 45 minutes</small></div><i className="toggle toggle--on" /></div><div className="alert-rule"><span><Route size={15} /></span><div><strong>Déviation d’itinéraire</strong><small>Écart supérieur à 500 m</small></div><i className="toggle toggle--on" /></div></article></div>
  </section>

  if (activeNav === 'Consommation') return <section className="reference-section-view section-page">
    <SectionHeader {...createProps} eyebrow="Performance énergétique" title="Consommation" description="Analysez le carburant estimé et identifiez les véhicules qui consomment le plus." action="Télécharger le rapport" onAction={() => onNotify('Rapport de consommation téléchargé')} />
    <div className="section-summary-grid"><SummaryCard icon={Fuel} tone="orange" value="120 L" label="Consommation totale" note="Depuis le début du mois" /><SummaryCard icon={BarChart3} tone="green" value="8.4 L" label="Moyenne / 100 km" note="-5% vs mois dernier" /><SummaryCard icon={Truck} tone="blue" value={`${averageFuel}%`} label="Niveau moyen" note="Flotte actuelle" /><SummaryCard icon={AlertTriangle} tone="purple" value="2" label="À contrôler" note="Écart de consommation" /></div>
    <div className="consumption-grid"><article className="consumption-chart-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Évolution</p><h2>Consommation des 7 derniers jours</h2></div><button className="select-like" onClick={() => onNotify('Période changée')}>Cette semaine <ChevronDown size={13} /></button></div><div className="consumption-bars">{[52, 65, 48, 74, 61, 82, 68].map((height, index) => <div className="consumption-bar" key={index}><span style={{ height: `${height}%` }} /><small>{['Lun', 'Mar', 'Mer', 'Jeu', 'Ven', 'Sam', 'Dim'][index]}</small></div>)}</div></article><article className="fuel-ranking-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Classement</p><h2>Par véhicule</h2></div><Fuel size={16} color="var(--orange)" /></div>{fleet.map((truck, index) => <div className="fuel-ranking-row" key={truck.id}><span>{index + 1}</span><strong>{truck.id}</strong><div><i style={{ width: `${Math.max(22, truck.fuel)}%` }} /></div><b>{Math.max(5, 14 - index)} L</b></div>)}</article></div>
  </section>

  if (activeNav === 'Optimisation') return <section className="reference-section-view section-page">
    <SectionHeader {...createProps} eyebrow="Aide à la décision" title="Optimisation" description="Améliorez les itinéraires, les affectations et les fenêtres de livraison." action="Lancer une optimisation" onAction={() => onNotify('Optimisation des missions lancée')} />
    <div className="section-summary-grid"><SummaryCard icon={Route} tone="blue" value="18 km" label="Distance économisable" note="Sur les missions ouvertes" /><SummaryCard icon={Clock3} tone="green" value="42 min" label="Temps récupérable" note="Avec les meilleurs trajets" /><SummaryCard icon={Fuel} tone="orange" value="13.5 MAD" label="Prix carburant" note="Dernière valeur configurée" /><SummaryCard icon={Package} tone="purple" value="4" label="Missions optimisables" note="Recommandations disponibles" /></div>
    <div className="recommendation-list">{fleet.slice(0, 4).map((truck, index) => <article className="recommendation-card panel" key={truck.id}><span className={`recommendation-icon recommendation-icon--${index % 2 ? 'blue' : 'orange'}`}><Route size={17} /></span><div><p className="panel-kicker">Recommandation {index + 1}</p><h2>Réaffecter la mission de {truck.id}</h2><p>Le trajet {truck.origin} → {truck.destination} peut être amélioré de <strong>{4 + index * 3} km</strong> avec un départ anticipé.</p><div className="recommendation-meta"><span><Clock3 size={13} /> -{8 + index * 4} min</span><span><Fuel size={13} /> -{2 + index}% carburant</span></div></div><button className="button button--secondary" onClick={() => { onSelectTruck(truck.id); onNotify(`Recommandation ${truck.id} ouverte`) }}>Examiner</button></article>)}</div>
  </section>

  if (activeNav === 'Rapports') return <section className="reference-section-view section-page">
    <SectionHeader {...createProps} eyebrow="Analyse opérationnelle" title="Rapports" description="Retrouvez les rapports de flotte, de missions et de performance générés par Smart Fleet." action="Nouveau rapport" onAction={() => onNotify('Création d’un rapport ouverte')} />
    <div className="report-grid">{[{ icon: BarChart3, title: 'Performance de la flotte', meta: 'Derniers 30 jours', detail: 'Ponctualité, distance et utilisation' }, { icon: Truck, title: 'Activité véhicules', meta: 'Semaine en cours', detail: 'Trajets, arrêts et positions GPS' }, { icon: Fuel, title: 'Consommation carburant', meta: 'Mois en cours', detail: 'Litres estimés et écarts' }, { icon: ShieldCheck, title: 'Conformité conducteurs', meta: 'Trimestre actuel', detail: 'Temps de conduite et repos' }].map((report) => <article className="report-card panel" key={report.title}><span className="report-icon"><report.icon size={18} /></span><div><strong>{report.title}</strong><small>{report.meta}</small><p>{report.detail}</p></div><button className="icon-button" onClick={() => onNotify(`${report.title} ouvert`)} aria-label={`Ouvrir ${report.title}`}><ArrowUpRight size={16} /></button></article>)}</div><article className="recent-reports-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Historique</p><h2>Rapports récents</h2></div><button className="reference-link" onClick={() => onNotify('Historique complet ouvert')}>Tout voir <ArrowUpRight size={13} /></button></div>{['Rapport quotidien de flotte', 'Bilan consommation novembre', 'Suivi des alertes opérationnelles'].map((report, index) => <div className="recent-report-row" key={report}><span>{index + 1}</span><div><strong>{report}</strong><small>Généré le {8 - index} décembre 2026 · PDF</small></div><button className="table-action" onClick={() => onNotify(`${report} téléchargé`)}><Download size={13} /> Télécharger</button></div>)}</article>
  </section>

  return <section className="reference-section-view section-page">
    <SectionHeader {...createProps} eyebrow="Administration" title="Paramètres" description="Configurez les seuils d’alerte, les utilisateurs et les préférences de suivi." action="Enregistrer" onAction={() => onNotify('Paramètres enregistrés')} />
    <div className="settings-grid"><article className="settings-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Compte</p><h2>Profil administrateur</h2></div><UserRound size={17} color="var(--orange)" /></div><label className="setting-field">Nom de l’espace<input defaultValue="Casablanca Hub" /></label><label className="setting-field">Administrateur<input defaultValue="Yassine M." /></label><label className="setting-field">E-mail<input defaultValue="admin@acme.ma" /></label></article><article className="settings-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Suivi & alertes</p><h2>Préférences opérationnelles</h2></div><SlidersHorizontal size={17} color="var(--blue)" /></div>{['Recevoir les alertes de vitesse', 'Notifier les arrêts prolongés', 'Afficher les positions simulées', 'Synchroniser le flux GPS'].map((label, index) => <div className="setting-toggle-row" key={label}><span><strong>{label}</strong><small>{index === 2 ? 'Utile pour la démonstration' : 'Activé pour Casablanca Hub'}</small></span><button className="toggle toggle--on" onClick={() => onNotify(`${label} modifié`)} aria-label={`Modifier ${label}`}><i /></button></div>)}</article></div><article className="integration-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Intégrations</p><h2>Services connectés</h2></div><Settings size={17} /></div><div className="integration-row"><span className="integration-status integration-status--green" /><strong>Tracking Service</strong><small>WebSocket · opérationnel</small><b>Connecté</b></div><div className="integration-row"><span className="integration-status integration-status--green" /><strong>OpenStreetMap / OSRM</strong><small>Routage des itinéraires</small><b>Actif</b></div><div className="integration-row"><span className="integration-status integration-status--orange" /><strong>GPS physique</strong><small>Traccar ou boîtier GPS</small><b>À connecter</b></div></article>
  </section>
}
