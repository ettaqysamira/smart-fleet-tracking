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
import { useEffect, useState, type FormEvent } from 'react'

export type SectionTruck = {
  id: string
  name: string
  driver: string
  initials: string
  photo?: string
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
  heading?: number
  simulated: boolean
  source: string
}

type SectionViewProps = {
  activeNav: string
  fleet: SectionTruck[]
  selectedTruck: SectionTruck
  lastUpdate: string | null
  onSelectTruck: (truckId: string) => void
  onNotify: (message: string) => void
}

type CreateKind = 'vehicle' | 'driver' | 'device' | 'alert' | 'reading' | 'optimization' | 'report'

const createCopy: Record<CreateKind, { title: string; submit: string; fields: Array<{ label: string; name: string; placeholder: string }> }> = {
  vehicle: { title: 'Ajouter un véhicule', submit: 'Ajouter le véhicule', fields: [{ label: 'Identifiant', name: 'id', placeholder: 'Ex. SF-520' }, { label: 'Nom du véhicule', name: 'name', placeholder: 'Ex. Atlas 520' }, { label: 'Conducteur affecté', name: 'driver', placeholder: 'Ex. Amine Haddad' }] },
  driver: { title: 'Ajouter un conducteur', submit: 'Ajouter le conducteur', fields: [{ label: 'Nom complet', name: 'name', placeholder: 'Ex. Amine Haddad' }, { label: 'Téléphone', name: 'phone', placeholder: 'Ex. 06 00 00 00 00' }, { label: 'Véhicule affecté', name: 'vehicle', placeholder: 'Ex. SF-520' }] },
  device: { title: 'Connecter un boîtier GPS', submit: 'Connecter le boîtier', fields: [{ label: 'Identifiant du boîtier', name: 'device', placeholder: 'Ex. GPS-520' }, { label: 'Véhicule', name: 'vehicle', placeholder: 'Ex. SF-520' }, { label: 'Fournisseur', name: 'provider', placeholder: 'Ex. Traccar' }] },
  alert: { title: 'Créer une règle d’alerte', submit: 'Créer la règle', fields: [{ label: 'Nom de la règle', name: 'name', placeholder: 'Ex. Température élevée' }, { label: 'Seuil', name: 'threshold', placeholder: 'Ex. 90 km/h' }, { label: 'Véhicule concerné', name: 'vehicle', placeholder: 'Ex. Tous les véhicules' }] },
  reading: { title: 'Ajouter un relevé carburant', submit: 'Ajouter le relevé', fields: [{ label: 'Véhicule', name: 'vehicle', placeholder: 'Ex. SF-214' }, { label: 'Quantité (litres)', name: 'liters', placeholder: 'Ex. 45' }, { label: 'Kilométrage', name: 'odometer', placeholder: 'Ex. 78234 km' }] },
  optimization: { title: 'Créer une optimisation', submit: 'Lancer le calcul', fields: [{ label: 'Mission', name: 'mission', placeholder: 'Ex. Livraison Casablanca → Rabat' }, { label: 'Objectif', name: 'objective', placeholder: 'Ex. Réduire la durée' }, { label: 'Camions disponibles', name: 'vehicle', placeholder: 'Ex. SF-214, SF-089' }] },
  report: { title: 'Nouveau rapport', submit: 'Générer le rapport', fields: [{ label: 'Nom du rapport', name: 'name', placeholder: 'Ex. Bilan mensuel flotte' }, { label: 'Période', name: 'period', placeholder: 'Ex. Décembre 2026' }, { label: 'Format', name: 'format', placeholder: 'PDF ou Excel' }] },
}

function CreateDialog({ kind, onClose, onSubmit }: { kind: CreateKind; onClose: () => void; onSubmit: (kind: CreateKind, label: string) => void }) {
  const copy = createCopy[kind]
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    const label = String(data.get(copy.fields[0].name) || copy.title)
    onSubmit(kind, label)
  }
  return <div className="entity-modal-backdrop" onClick={onClose}><form className="entity-modal" onClick={(event) => event.stopPropagation()} onSubmit={submit}><div className="entity-modal-header"><div><p className="panel-kicker">Smart Fleet</p><h2>{copy.title}</h2></div><button type="button" className="icon-button" onClick={onClose} aria-label="Fermer">×</button></div>{copy.fields.map((field) => <label className="entity-field" key={field.name}>{field.label}<input name={field.name} placeholder={field.placeholder} required /></label>)}<div className="entity-modal-actions"><button type="button" className="button button--secondary" onClick={onClose}>Annuler</button><button type="submit" className="button button--primary">{copy.submit} <ArrowUpRight size={14} /></button></div></form></div>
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

function SectionHeader({ eyebrow, title, description, action, onAction, createKind, onCreated }: { eyebrow: string; title: string; description: string; action?: string; onAction?: () => void; createKind?: CreateKind; onCreated?: (kind: CreateKind, label: string) => void }) {
  const [modalOpen, setModalOpen] = useState(false)
  const inferredKind = createKind ?? inferCreateKind(title)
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
  return <><div className="section-page-header"><div><p className="eyebrow">{eyebrow}</p><h1>{title}</h1><p>{description}</p></div><div className="section-header-actions">{inferredKind && !primaryIsCreate && <button className="button button--secondary" onClick={() => openCreate(inferredKind)}><Package size={15} /> {createLabel(inferredKind)}</button>}{action && <button className="button button--primary" onClick={clickAction}>{primaryIsCreate ? <Package size={15} /> : <Download size={15} />} {action}</button>}</div></div>{modalOpen && inferredKind && <CreateDialog kind={inferredKind} onClose={() => setModalOpen(false)} onSubmit={(kind, label) => { setModalOpen(false); onCreated?.(kind, label); window.dispatchEvent(new CustomEvent('smart-fleet:entity-created', { detail: { kind, label } })) }} />}</>
}

function SummaryCard({ icon: Icon, tone, value, label, note }: { icon: typeof Truck; tone: string; value: string; label: string; note: string }) {
  return <article className="section-summary-card panel"><span className={`section-summary-icon section-summary-icon--${tone}`}><Icon size={17} /></span><div><strong>{value}</strong><span>{label}</span><em>{note}</em></div></article>
}

export function SectionView({ activeNav, fleet, selectedTruck, lastUpdate, onSelectTruck, onNotify }: SectionViewProps) {
  const moving = fleet.filter((truck) => truck.status === 'En route').length
  const risks = fleet.filter((truck) => truck.status === 'À risque').length
  const stopped = fleet.filter((truck) => truck.status === 'À l’arrêt').length
  const averageFuel = fleet.length ? Math.round(fleet.reduce((total, truck) => total + truck.fuel, 0) / fleet.length) : 0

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

  if (activeNav === 'Véhicules') return <section className="reference-section-view section-page section-page--vehicles">
    <SectionHeader eyebrow="Gestion de la flotte" title="Véhicules" description="Consultez l’état, la mission et les dernières données de chaque camion." action="Exporter" onAction={() => onNotify('Export de la flotte préparé')} />
    <div className="section-summary-grid"><SummaryCard icon={Truck} tone="green" value={`${fleet.length}`} label="Véhicules suivis" note={`${moving} en mouvement`} /><SummaryCard icon={AlertTriangle} tone="orange" value={`${risks}`} label="À risque" note="Intervention recommandée" /><SummaryCard icon={Gauge} tone="blue" value={`${fleet.reduce((total, truck) => total + truck.speed, 0) / Math.max(1, fleet.length) | 0} km/h`} label="Vitesse moyenne" note="Sur le flux actuel" /><SummaryCard icon={Fuel} tone="purple" value={`${averageFuel}%`} label="Carburant moyen" note="Niveau estimé" /></div>
    <article className="section-table-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Parc roulant</p><h2>Liste des véhicules</h2></div><button className="icon-button" onClick={() => onNotify('Filtres véhicules ouverts')} aria-label="Filtrer les véhicules"><SlidersHorizontal size={17} /></button></div><div className="section-table-wrap"><table className="section-table"><thead><tr><th>Véhicule</th><th>Conducteur</th><th>Mission</th><th>État</th><th>Vitesse</th><th>Carburant</th><th /></tr></thead><tbody>{fleet.map((truck) => <tr key={truck.id}><td><strong>{truck.id}</strong><span>{truck.name}</span></td><td>{truck.driver}</td><td><span>{truck.origin}</span><small>→ {truck.destination}</small></td><td><span className={`section-status section-status--${statusClass(truck.status)}`}><i />{truck.status}</span></td><td>{Math.round(truck.speed)} km/h</td><td>{truck.fuel}%</td><td><button className="table-action" onClick={() => onSelectTruck(truck.id)}>Voir <ArrowUpRight size={13} /></button></td></tr>)}</tbody></table></div></article>
  </section>

  if (activeNav === 'Conducteurs') return <section className="reference-section-view section-page">
    <SectionHeader eyebrow="Ressources humaines" title="Conducteurs" description="Suivez l’affectation, la disponibilité et la conformité des chauffeurs." action="Rapport conducteurs" onAction={() => onNotify('Rapport conducteurs préparé')} />
    <div className="section-summary-grid"><SummaryCard icon={Users} tone="blue" value={`${fleet.length}`} label="Conducteurs actifs" note="Tous affectés" /><SummaryCard icon={Clock3} tone="green" value="6h 12m" label="Conduite moyenne" note="Aujourd’hui" /><SummaryCard icon={ShieldCheck} tone="purple" value="98%" label="Conformité" note="+2.1 pts ce mois" /><SummaryCard icon={Bell} tone="orange" value="1" label="Repos à confirmer" note="À vérifier" /></div>
    <div className="section-driver-grid">{fleet.map((truck) => <article className="section-driver-card panel" key={truck.id}><div className="section-driver-top"><div className="section-driver-avatar" style={truck.photo ? { backgroundImage: `url("${truck.photo}")` } : undefined}>{truck.initials}</div><div><strong>{truck.driver}</strong><span>Conducteur · {truck.id}</span></div><button className="icon-button" onClick={() => onNotify(`Profil de ${truck.driver} ouvert`)} aria-label={`Options de ${truck.driver}`}><MoreHorizontal size={16} /></button></div><div className="section-driver-route"><MapPinned size={14} /><span>{truck.route}</span></div><div className="section-driver-metrics"><div><span>Temps de conduite</span><strong>6h 12m</strong></div><div><span>Évaluation</span><strong>4.8/5</strong></div><div><span>Statut</span><strong className={`section-status-text section-status-text--${statusClass(truck.status)}`}>{truck.status}</strong></div></div><button className="section-card-link" onClick={() => onSelectTruck(truck.id)}>Voir le véhicule <ArrowUpRight size={13} /></button></article>)}</div>
  </section>

  if (activeNav === 'Suivi GPS') return <section className="reference-section-view section-page">
    <SectionHeader eyebrow="Télémétrie" title="Suivi GPS" description="Visualisez les dernières positions reçues et la qualité du flux de localisation." action="Actualiser" onAction={() => onNotify('Flux GPS actualisé')} />
    <div className="section-summary-grid"><SummaryCard icon={Navigation} tone="green" value={`${moving}`} label="En déplacement" note="Positions reçues" /><SummaryCard icon={Clock3} tone="blue" value={lastUpdate ? 'À l’instant' : 'En attente'} label="Dernière synchronisation" note={lastUpdate ?? 'Aucune donnée'} /><SummaryCard icon={AlertTriangle} tone="orange" value={`${stopped}`} label="À l’arrêt" note="Surveillance active" /><SummaryCard icon={Zap} tone="purple" value="10 s" label="Fréquence GPS" note="Simulateur backend" /></div>
    <article className="gps-feed-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Flux temps réel</p><h2>Dernières positions des camions</h2></div><span className="live-feed-badge"><i /> Flux actif</span></div><div className="gps-feed-list">{fleet.map((truck) => <button className={`gps-feed-row ${selectedTruck.id === truck.id ? 'gps-feed-row--selected' : ''}`} key={truck.id} onClick={() => onSelectTruck(truck.id)}><span className={`gps-truck-icon gps-truck-icon--${statusClass(truck.status)}`}><Truck size={16} /></span><span className="gps-feed-copy"><strong>{truck.id} · {truck.name}</strong><small>{truck.lat.toFixed(5)}, {truck.lon.toFixed(5)} · {truck.source}</small></span><span className="gps-feed-value"><b>{Math.round(truck.speed)} km/h</b><small>{truck.status}</small></span><ArrowUpRight size={15} /></button>)}</div></article>
  </section>

  if (activeNav === 'Alertes') return <section className="reference-section-view section-page">
    <SectionHeader eyebrow="Centre de contrôle" title="Alertes" description="Traitez les événements qui demandent une vérification ou une action opérationnelle." action="Exporter les alertes" onAction={() => onNotify('Export des alertes préparé')} />
    <div className="section-summary-grid"><SummaryCard icon={AlertTriangle} tone="orange" value={`${risks + 2}`} label="Alertes ouvertes" note="À traiter aujourd’hui" /><SummaryCard icon={Gauge} tone="red" value="1" label="Excès de vitesse" note="Priorité haute" /><SummaryCard icon={Clock3} tone="purple" value={`${stopped}`} label="Arrêts prolongés" note="Depuis 45 min" /><SummaryCard icon={Check} tone="green" value="12" label="Résolues" note="Cette semaine" /></div>
    <div className="section-alert-layout"><article className="section-alert-list panel"><div className="section-panel-heading"><div><p className="panel-kicker">À traiter maintenant</p><h2>Alertes actives</h2></div><button className="button button--secondary" onClick={() => onNotify('Filtres d’alertes ouverts')}><SlidersHorizontal size={14} /> Filtrer</button></div>{fleet.map((truck, index) => <button className="section-alert-row" key={truck.id} onClick={() => onSelectTruck(truck.id)}><span className={`section-alert-severity section-alert-severity--${index % 3 === 1 ? 'high' : index % 3 === 2 ? 'medium' : 'low'}`}><AlertTriangle size={15} /></span><span><strong>{truck.id} · {index % 3 === 1 ? 'Vitesse élevée détectée' : index % 3 === 2 ? 'Sortie de zone possible' : 'Suivi à vérifier'}</strong><small>{truck.driver} · {truck.destination} · il y a {index + 2} min</small></span><span className="section-alert-state">Ouverte <ArrowUpRight size={13} /></span></button>)}</article><article className="alert-rules-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Automatisation</p><h2>Règles actives</h2></div><button className="icon-button" onClick={() => onNotify('Paramètres des règles ouverts')} aria-label="Paramètres des règles"><Settings size={16} /></button></div><div className="alert-rule"><span><Gauge size={15} /></span><div><strong>Vitesse maximale</strong><small>Déclencher au-dessus de 90 km/h</small></div><i className="toggle toggle--on" /></div><div className="alert-rule"><span><Clock3 size={15} /></span><div><strong>Arrêt prolongé</strong><small>Déclencher après 45 minutes</small></div><i className="toggle toggle--on" /></div><div className="alert-rule"><span><Route size={15} /></span><div><strong>Déviation d’itinéraire</strong><small>Écart supérieur à 500 m</small></div><i className="toggle toggle--on" /></div></article></div>
  </section>

  if (activeNav === 'Consommation') return <section className="reference-section-view section-page">
    <SectionHeader eyebrow="Performance énergétique" title="Consommation" description="Analysez le carburant estimé et identifiez les véhicules qui consomment le plus." action="Télécharger le rapport" onAction={() => onNotify('Rapport de consommation téléchargé')} />
    <div className="section-summary-grid"><SummaryCard icon={Fuel} tone="orange" value="120 L" label="Consommation totale" note="Depuis le début du mois" /><SummaryCard icon={BarChart3} tone="green" value="8.4 L" label="Moyenne / 100 km" note="-5% vs mois dernier" /><SummaryCard icon={Truck} tone="blue" value={`${averageFuel}%`} label="Niveau moyen" note="Flotte actuelle" /><SummaryCard icon={AlertTriangle} tone="purple" value="2" label="À contrôler" note="Écart de consommation" /></div>
    <div className="consumption-grid"><article className="consumption-chart-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Évolution</p><h2>Consommation des 7 derniers jours</h2></div><button className="select-like" onClick={() => onNotify('Période changée')}>Cette semaine <ChevronDown size={13} /></button></div><div className="consumption-bars">{[52, 65, 48, 74, 61, 82, 68].map((height, index) => <div className="consumption-bar" key={index}><span style={{ height: `${height}%` }} /><small>{['Lun', 'Mar', 'Mer', 'Jeu', 'Ven', 'Sam', 'Dim'][index]}</small></div>)}</div></article><article className="fuel-ranking-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Classement</p><h2>Par véhicule</h2></div><Fuel size={16} color="var(--orange)" /></div>{fleet.map((truck, index) => <div className="fuel-ranking-row" key={truck.id}><span>{index + 1}</span><strong>{truck.id}</strong><div><i style={{ width: `${Math.max(22, truck.fuel)}%` }} /></div><b>{Math.max(5, 14 - index)} L</b></div>)}</article></div>
  </section>

  if (activeNav === 'Optimisation') return <section className="reference-section-view section-page">
    <SectionHeader eyebrow="Aide à la décision" title="Optimisation" description="Améliorez les itinéraires, les affectations et les fenêtres de livraison." action="Lancer une optimisation" onAction={() => onNotify('Optimisation des missions lancée')} />
    <div className="section-summary-grid"><SummaryCard icon={Route} tone="blue" value="18 km" label="Distance économisable" note="Sur les missions ouvertes" /><SummaryCard icon={Clock3} tone="green" value="42 min" label="Temps récupérable" note="Avec les meilleurs trajets" /><SummaryCard icon={Fuel} tone="orange" value="13.5 MAD" label="Prix carburant" note="Dernière valeur configurée" /><SummaryCard icon={Package} tone="purple" value="4" label="Missions optimisables" note="Recommandations disponibles" /></div>
    <div className="recommendation-list">{fleet.slice(0, 4).map((truck, index) => <article className="recommendation-card panel" key={truck.id}><span className={`recommendation-icon recommendation-icon--${index % 2 ? 'blue' : 'orange'}`}><Route size={17} /></span><div><p className="panel-kicker">Recommandation {index + 1}</p><h2>Réaffecter la mission de {truck.id}</h2><p>Le trajet {truck.origin} → {truck.destination} peut être amélioré de <strong>{4 + index * 3} km</strong> avec un départ anticipé.</p><div className="recommendation-meta"><span><Clock3 size={13} /> -{8 + index * 4} min</span><span><Fuel size={13} /> -{2 + index}% carburant</span></div></div><button className="button button--secondary" onClick={() => { onSelectTruck(truck.id); onNotify(`Recommandation ${truck.id} ouverte`) }}>Examiner</button></article>)}</div>
  </section>

  if (activeNav === 'Rapports') return <section className="reference-section-view section-page">
    <SectionHeader eyebrow="Analyse opérationnelle" title="Rapports" description="Retrouvez les rapports de flotte, de missions et de performance générés par Smart Fleet." action="Nouveau rapport" onAction={() => onNotify('Création d’un rapport ouverte')} />
    <div className="report-grid">{[{ icon: BarChart3, title: 'Performance de la flotte', meta: 'Derniers 30 jours', detail: 'Ponctualité, distance et utilisation' }, { icon: Truck, title: 'Activité véhicules', meta: 'Semaine en cours', detail: 'Trajets, arrêts et positions GPS' }, { icon: Fuel, title: 'Consommation carburant', meta: 'Mois en cours', detail: 'Litres estimés et écarts' }, { icon: ShieldCheck, title: 'Conformité conducteurs', meta: 'Trimestre actuel', detail: 'Temps de conduite et repos' }].map((report) => <article className="report-card panel" key={report.title}><span className="report-icon"><report.icon size={18} /></span><div><strong>{report.title}</strong><small>{report.meta}</small><p>{report.detail}</p></div><button className="icon-button" onClick={() => onNotify(`${report.title} ouvert`)} aria-label={`Ouvrir ${report.title}`}><ArrowUpRight size={16} /></button></article>)}</div><article className="recent-reports-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Historique</p><h2>Rapports récents</h2></div><button className="reference-link" onClick={() => onNotify('Historique complet ouvert')}>Tout voir <ArrowUpRight size={13} /></button></div>{['Rapport quotidien de flotte', 'Bilan consommation novembre', 'Suivi des alertes opérationnelles'].map((report, index) => <div className="recent-report-row" key={report}><span>{index + 1}</span><div><strong>{report}</strong><small>Généré le {8 - index} décembre 2026 · PDF</small></div><button className="table-action" onClick={() => onNotify(`${report} téléchargé`)}><Download size={13} /> Télécharger</button></div>)}</article>
  </section>

  return <section className="reference-section-view section-page">
    <SectionHeader eyebrow="Administration" title="Paramètres" description="Configurez les seuils d’alerte, les utilisateurs et les préférences de suivi." action="Enregistrer" onAction={() => onNotify('Paramètres enregistrés')} />
    <div className="settings-grid"><article className="settings-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Compte</p><h2>Profil administrateur</h2></div><UserRound size={17} color="var(--orange)" /></div><label className="setting-field">Nom de l’espace<input defaultValue="Casablanca Hub" /></label><label className="setting-field">Administrateur<input defaultValue="Yassine M." /></label><label className="setting-field">E-mail<input defaultValue="admin@acme.ma" /></label></article><article className="settings-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Suivi & alertes</p><h2>Préférences opérationnelles</h2></div><SlidersHorizontal size={17} color="var(--blue)" /></div>{['Recevoir les alertes de vitesse', 'Notifier les arrêts prolongés', 'Afficher les positions simulées', 'Synchroniser le flux GPS'].map((label, index) => <div className="setting-toggle-row" key={label}><span><strong>{label}</strong><small>{index === 2 ? 'Utile pour la démonstration' : 'Activé pour Casablanca Hub'}</small></span><button className="toggle toggle--on" onClick={() => onNotify(`${label} modifié`)} aria-label={`Modifier ${label}`}><i /></button></div>)}</article></div><article className="integration-panel panel"><div className="section-panel-heading"><div><p className="panel-kicker">Intégrations</p><h2>Services connectés</h2></div><Settings size={17} /></div><div className="integration-row"><span className="integration-status integration-status--green" /><strong>Tracking Service</strong><small>WebSocket · opérationnel</small><b>Connecté</b></div><div className="integration-row"><span className="integration-status integration-status--green" /><strong>OpenStreetMap / OSRM</strong><small>Routage des itinéraires</small><b>Actif</b></div><div className="integration-row"><span className="integration-status integration-status--orange" /><strong>GPS physique</strong><small>Traccar ou boîtier GPS</small><b>À connecter</b></div></article>
  </section>
}
