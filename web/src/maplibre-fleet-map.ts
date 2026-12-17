import { useEffect, useRef, useState } from 'react'
import * as maplibregl from 'maplibre-gl'
import maplibreWorkerUrl from 'maplibre-gl/dist/maplibre-gl-worker.mjs?url'
import 'maplibre-gl/dist/maplibre-gl.css'

maplibregl.setWorkerUrl(maplibreWorkerUrl)

export type MapRouteEndpoint = {
  lat: number
  lon: number
  label: string
}

export type MapFleetTruck = {
  id: string
  name: string
  driver?: string
  mission: string
  speed: number
  status: string
  tripId?: number | null
  lat: number
  lon: number
  start: MapRouteEndpoint
  end: MapRouteEndpoint
  stops?: MapRouteEndpoint[]
  heading?: number
  simulated: boolean
  source: string
  telemetryState: 'live' | 'simulated' | 'stale' | 'offline'
  recordedAt?: string | null
  receivedAt?: string | null
  updatedAt?: string | null
  routeProgressPct?: number
  routeDistanceKm?: number | null
  routeDistanceRemainingKm?: number | null
}

type RoutePoint = [number, number]
type TruckRouteProfile = {
  heightM: number
  widthM: number
  lengthM: number
  weightT: number
}
export type RouteResult = {
  points: RoutePoint[]
  distanceKm: number
  durationMin: number
  source: 'valhalla' | 'osrm'
}
export type FleetRouteState = {
  status: 'loading' | 'ready' | 'error'
  distanceKm?: number
  durationMin?: number
  source?: RouteResult['source']
  geometry?: RouteResult['points']
  error?: string
}
type RouteLayer = {
  sourceId: string
  casingLayerId: string
  layerId: string
  progressSourceId: string
  progressLayerId: string
  start: maplibregl.Marker
  end: maplibregl.Marker
  stops: maplibregl.Marker[]
  directionMarkers: maplibregl.Marker[]
  geometry: RoutePoint[]
  distanceKm: number | null
  durationMin: number | null
  source: RouteResult['source'] | null
  error: string | null
  requestKey: string
  loaded: boolean
}

type MapEnv = ImportMetaEnv & {
  VITE_CARTO_API_KEY?: string
  VITE_MAP_STYLE_URL?: string
  VITE_MAP_TOKEN?: string
  VITE_ROUTING_API_URL?: string
  VITE_ROUTING_TOKEN?: string
  VITE_VALHALLA_URL?: string
  VITE_OSRM_URL?: string
  VITE_OSRM_PROFILE?: string
}

const env = import.meta.env as MapEnv
const MAP_CENTER: [number, number] = [-7.61, 33.59]
const DEFAULT_3D_STYLE = 'https://tiles.openfreemap.org/styles/liberty'
const ROUTE_COLORS = ['#2563eb', '#14b8a6', '#f97316', '#8b5cf6', '#ef4444', '#0ea5e9', '#22c55e', '#e11d48', '#f59e0b', '#7c3aed', '#06b6d4', '#84cc16']
const ROUTE_COLOR_OVERRIDES: Record<string, string> = {
  'SF-214': '#2563eb', 'SF-089': '#14b8a6', 'SF-301': '#f97316', 'SF-117': '#8b5cf6',
  'SF-442': '#ef4444', 'SF-526': '#0ea5e9', 'SF-638': '#22c55e', 'SF-704': '#e11d48',
  'SF-815': '#f59e0b', 'SF-927': '#7c3aed', 'SF-103': '#06b6d4', 'SF-248': '#84cc16',
}
const DEFAULT_TRUCK_PROFILE: TruckRouteProfile = { heightM: 4, widthM: 2.6, lengthM: 16.5, weightT: 40 }
const TRUCK_GLYPH = '<svg viewBox="0 0 96 48" aria-hidden="true"><path d="M5 9h54v25H5z" fill="#f8fbff" stroke="#71819a" stroke-width="1.5"/><path d="M59 17h16l13 10v7H59z" fill="currentColor" stroke="#214c9a" stroke-width="1.5"/><path d="M75 19h-8v10h17" fill="#bfe0ff" stroke="#214c9a" stroke-width="1.2"/><path d="M9 13h43v4H9zM9 29h43v3H9z" fill="#d9e7f6"/><path d="M16 18h5v12h-3V22h-2zm5 0h8v3h-5v2h4v3h-4v4h-3z" fill="currentColor" opacity=".92"/><path d="M0 35h91" stroke="#8a98a9" stroke-width="2"/><circle cx="20" cy="38" r="5" fill="#253142" stroke="#f8fbff" stroke-width="2"/><circle cx="72" cy="38" r="5" fill="#253142" stroke="#f8fbff" stroke-width="2"/><path d="M3 35h9m16 0h37m17 0h8" stroke="#d7e0ea" stroke-width="1.5"/></svg>'

function escapeHtml(value: string) {
  return value.replace(/[&<>'"]/g, (character) => ({
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    "'": '&#39;',
    '"': '&quot;',
  })[character] ?? character)
}

function routeColor(id: string) {
  if (ROUTE_COLOR_OVERRIDES[id]) return ROUTE_COLOR_OVERRIDES[id]
  let hash = 0
  for (const character of id) hash = (hash * 31 + character.charCodeAt(0)) >>> 0
  return ROUTE_COLORS[hash % ROUTE_COLORS.length]
}

function routeKey(truck: MapFleetTruck) {
  return [truck.start, ...(truck.stops ?? []), truck.end]
    .flatMap((point) => [point.lat, point.lon])
    .map((value) => value.toFixed(5))
    .join(':')
}

function fitAllRoutes(map: maplibregl.Map, routes: Map<string, RouteLayer>, markers: Map<string, maplibregl.Marker>) {
  const bounds = new maplibregl.LngLatBounds()
  routes.forEach((route) => {
    route.geometry.forEach(([lat, lon]) => bounds.extend([lon, lat]))
    bounds.extend(route.start.getLngLat())
    bounds.extend(route.end.getLngLat())
    route.stops.forEach((stop) => bounds.extend(stop.getLngLat()))
  })
  markers.forEach((marker) => bounds.extend(marker.getLngLat()))
  if (!bounds.isEmpty()) map.fitBounds(bounds, { padding: 34, maxZoom: 13, duration: 900, essential: true })
}

function decodePolyline(encoded: string, precision = 5): RoutePoint[] {
  const points: RoutePoint[] = []
  let index = 0
  let latitude = 0
  let longitude = 0
  const factor = 10 ** precision

  while (index < encoded.length) {
    const readCoordinate = () => {
      let result = 0
      let shift = 0
      let byte = 0
      do {
        byte = encoded.charCodeAt(index++) - 63
        result |= (byte & 0x1f) << shift
        shift += 5
      } while (byte >= 0x20)
      return (result & 1) ? ~(result >> 1) : result >> 1
    }
    latitude += readCoordinate()
    longitude += readCoordinate()
    points.push([latitude / factor, longitude / factor])
  }

  return points
}

function coordinateDistanceKm(a: RoutePoint, b: RoutePoint) {
  const earthRadiusKm = 6371
  const lat1 = (a[0] * Math.PI) / 180
  const lat2 = (b[0] * Math.PI) / 180
  const deltaLat = ((b[0] - a[0]) * Math.PI) / 180
  const deltaLon = ((b[1] - a[1]) * Math.PI) / 180
  const value = Math.sin(deltaLat / 2) ** 2 + Math.cos(lat1) * Math.cos(lat2) * Math.sin(deltaLon / 2) ** 2
  return earthRadiusKm * 2 * Math.atan2(Math.sqrt(value), Math.sqrt(1 - value))
}

function routeDistanceKm(points: RoutePoint[]) {
  return points.slice(1).reduce((total, point, index) => total + coordinateDistanceKm(points[index], point), 0)
}

function nearestRouteProgress(points: RoutePoint[], target: RoutePoint) {
  if (points.length < 2) return 0
  const totalDistance = routeDistanceKm(points)
  if (totalDistance <= 0) return 0
  let travelled = 0
  let nearest = 0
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
    const distance = coordinateDistanceKm(candidate, target)
    if (distance < nearestDistance) {
      nearestDistance = distance
      nearest = (travelled + coordinateDistanceKm(start, end) * ratio) / totalDistance
    }
    travelled += coordinateDistanceKm(start, end)
  }
  return Math.min(0.999, Math.max(0, nearest))
}

function routeSlice(points: RoutePoint[], progress: number) {
  if (points.length < 2) return points
  const targetDistance = routeDistanceKm(points) * Math.min(0.999, Math.max(0, progress))
  if (targetDistance <= 0) return points.slice(0, 2)
  let travelled = 0
  for (let index = 1; index < points.length; index += 1) {
    const start = points[index - 1]
    const end = points[index]
    const segmentDistance = coordinateDistanceKm(start, end)
    if (travelled + segmentDistance >= targetDistance) {
      const ratio = segmentDistance === 0 ? 0 : (targetDistance - travelled) / segmentDistance
      return [...points.slice(0, index), [
        start[0] + (end[0] - start[0]) * ratio,
        start[1] + (end[1] - start[1]) * ratio,
      ]]
    }
    travelled += segmentDistance
  }
  return points
}

function updateRouteProgress(map: maplibregl.Map, route: RouteLayer, truck: MapFleetTruck) {
  const source = map.getSource(route.progressSourceId) as maplibregl.GeoJSONSource | undefined
  if (!source || !route.loaded || route.geometry.length < 2) return
  const progress = truck.routeProgressPct === undefined
    ? nearestRouteProgress(route.geometry, [truck.lat, truck.lon])
    : Math.min(0.999, Math.max(0, truck.routeProgressPct / 100))
  const travelled = routeSlice(route.geometry, progress)
  source.setData({
    type: 'Feature',
    properties: { progressPct: Math.round(progress * 100) },
    geometry: { type: 'LineString', coordinates: travelled.map(([lat, lon]) => [lon, lat]) },
  })
}

function validateRoadGeometry(points: RoutePoint[], waypoints: MapRouteEndpoint[]) {
  if (points.length < 2) throw new Error('Le service de routage n’a retourné aucune géométrie exploitable')
  if (points.some(([lat, lon]) => !Number.isFinite(lat) || !Number.isFinite(lon) || Math.abs(lat) > 90 || Math.abs(lon) > 180)) {
    throw new Error('La géométrie retournée contient des coordonnées invalides')
  }
  const nearestDistance = (waypoint: MapRouteEndpoint) => Math.min(...points.map((point) => coordinateDistanceKm([waypoint.lat, waypoint.lon], point)))
  if (waypoints.some((waypoint) => nearestDistance(waypoint) > 3)) {
    throw new Error('La géométrie retournée ne correspond pas aux départ, arrêts et arrivée')
  }
}

async function fetchRoadRoute(start: MapRouteEndpoint, end: MapRouteEndpoint, stops: MapRouteEndpoint[], signal: AbortSignal, truckProfile = DEFAULT_TRUCK_PROFILE): Promise<RouteResult> {
  const host = window.location.hostname || 'localhost'
  const waypoints = [start, ...stops, end]
  const routingApiUrl = env.VITE_ROUTING_API_URL?.trim()
  let routingApiError = ''

  if (routingApiUrl) {
    try {
      const normalizedRoutingApiUrl = routingApiUrl.replace(/\/$/, '')
      const endpoint = normalizedRoutingApiUrl.endsWith('/plan')
        ? normalizedRoutingApiUrl
        : normalizedRoutingApiUrl.endsWith('/api/v1/routes')
          ? `${normalizedRoutingApiUrl}/plan`
          : `${normalizedRoutingApiUrl}/api/v1/routes/plan`
      const headers: Record<string, string> = { 'Content-Type': 'application/json' }
      if (env.VITE_ROUTING_TOKEN?.trim()) headers.Authorization = `Bearer ${env.VITE_ROUTING_TOKEN.trim()}`
      const response = await fetch(endpoint, {
        method: 'POST',
        headers,
        signal,
        body: JSON.stringify({
          origin: { lat: start.lat, lon: start.lon },
          stops: stops.map((point) => ({ lat: point.lat, lon: point.lon })),
          destination: { lat: end.lat, lon: end.lon },
          truck: {
            height_m: truckProfile.heightM,
            width_m: truckProfile.widthM,
            length_m: truckProfile.lengthM,
            weight_t: truckProfile.weightT,
          },
        }),
      })
      const data = await response.json() as { detail?: string; source?: string; distance_km?: number; duration_min?: number; geometry_geojson?: { type?: string; coordinates?: number[][] } }
      if (!response.ok) throw new Error(data.detail ?? `Service de routage HTTP ${response.status}`)
      const coordinates = data.geometry_geojson?.coordinates ?? []
      const points = coordinates
        .filter((coordinate) => coordinate.length >= 2)
        .map((coordinate) => [coordinate[1], coordinate[0]] as RoutePoint)
      validateRoadGeometry(points, waypoints)
      const distanceKm = Number(data.distance_km ?? 0)
      const durationMin = Number(data.duration_min ?? 0)
      if (distanceKm <= 0 || durationMin <= 0) throw new Error('Le service de routage n’a pas renvoyé de métriques valides')
      return {
        points,
        distanceKm,
        durationMin,
        source: data.source?.toLowerCase().includes('osrm') ? 'osrm' : 'valhalla',
      }
    } catch (error) {
      if (signal.aborted) throw error
      routingApiError = error instanceof Error ? error.message : 'erreur inconnue'
    }
  }

  let valhallaError = 'Valhalla indisponible'

  try {
    const valhallaBase = env.VITE_VALHALLA_URL?.trim().replace(/\/$/, '')
      || (import.meta.env.DEV ? '/__routing_valhalla' : `http://${host}:8002`)
    const valhallaEndpoint = valhallaBase.endsWith('/route') ? valhallaBase : `${valhallaBase}/route`
    const response = await fetch(valhallaEndpoint, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      signal,
      body: JSON.stringify({
        locations: waypoints.map((point) => ({ lat: point.lat, lon: point.lon })),
        costing: 'truck',
        shape_format: 'polyline6',
        costing_options: {
          truck: {
            height: truckProfile.heightM,
            width: truckProfile.widthM,
            length: truckProfile.lengthM,
            weight: truckProfile.weightT,
          },
        },
        directions_options: { units: 'kilometers' },
      }),
    })
    if (!response.ok) throw new Error(`Valhalla HTTP ${response.status}`)
    const data = await response.json() as { trip?: { summary?: { length?: number; time?: number }; legs?: Array<{ shape?: string }> } }
    const points = (data.trip?.legs ?? []).reduce<RoutePoint[]>((all, leg) => {
      const legPoints = leg.shape ? decodePolyline(leg.shape, 6) : []
      return all.concat(all.length > 0 ? legPoints.slice(1) : legPoints)
    }, [])
    if (points.length >= 2) {
      validateRoadGeometry(points, waypoints)
      const distanceKm = Number(data.trip?.summary?.length ?? 0)
      const durationMin = Number(data.trip?.summary?.time ?? 0) / 60
      if (!Number.isFinite(distanceKm) || distanceKm <= 0 || !Number.isFinite(durationMin) || durationMin <= 0) {
        throw new Error('Valhalla n’a pas renvoyé la distance ou la durée du trajet')
      }
      return {
        points,
        distanceKm,
        durationMin,
        source: 'valhalla',
      }
    }
  } catch (error) {
    if (signal.aborted) throw error
    valhallaError = error instanceof Error ? error.message : valhallaError
  }

  try {
    const osrmBase = env.VITE_OSRM_URL?.trim().replace(/\/$/, '')
      || (import.meta.env.DEV ? '/__routing_osrm' : 'https://router.project-osrm.org')
    const profile = env.VITE_OSRM_PROFILE?.trim() || 'driving'
    const coordinates = waypoints.map((point) => `${point.lon},${point.lat}`).join(';')
    const url = `${osrmBase}/route/v1/${encodeURIComponent(profile)}/${coordinates}?overview=full&geometries=geojson&steps=false`
    const response = await fetch(url, { headers: { Accept: 'application/json' }, signal })
    if (!response.ok) throw new Error(`OSRM HTTP ${response.status}`)
    const data = await response.json() as { code?: string; message?: string; routes?: Array<{ distance?: number; duration?: number; geometry?: { coordinates?: number[][] } }> }
    if (data.code && data.code !== 'Ok') throw new Error(`OSRM ${data.code}${data.message ? ` : ${data.message}` : ''}`)
    const route = data.routes?.[0]
    const points = (route?.geometry?.coordinates ?? [])
      .filter((coordinate) => coordinate.length >= 2)
      .map((coordinate) => [coordinate[1], coordinate[0]] as RoutePoint)
    validateRoadGeometry(points, waypoints)
    const distanceKm = Number(route?.distance ?? 0) / 1000
    const durationMin = Number(route?.duration ?? 0) / 60
    if (points.length < 2 || distanceKm <= 0 || durationMin <= 0) throw new Error('OSRM n’a pas renvoyé un trajet exploitable')
    return { points, distanceKm, durationMin, source: 'osrm' }
  } catch (error) {
    if (signal.aborted) throw error
    const osrmError = error instanceof Error ? error.message : 'erreur inconnue'
    const serviceError = routingApiError ? `Service configuré indisponible : ${routingApiError}. ` : ''
    throw new Error(`${serviceError}${valhallaError}. OSRM indisponible : ${osrmError}`)
  }
}

function roadFallbackStyle(): maplibregl.StyleSpecification {
  const tileBase = import.meta.env.DEV
    ? '/__map_tiles/rastertiles/voyager'
    : 'https://basemaps.cartocdn.com/rastertiles/voyager'
  const cartoApiKey = env.VITE_CARTO_API_KEY?.trim()
  const tileTemplate = `${tileBase}/{z}/{x}/{y}.png${cartoApiKey ? `?key=${encodeURIComponent(cartoApiKey)}` : ''}`
  return {
    version: 8,
    sources: {
      'fleet-fallback-raster': {
        type: 'raster',
        tiles: [tileTemplate],
        tileSize: 256,
        attribution: '© OpenStreetMap contributors © CARTO',
      },
    },
    layers: [{
      id: 'fleet-fallback-raster',
      type: 'raster',
      source: 'fleet-fallback-raster',
      paint: { 'raster-fade-duration': 0 },
    }],
  }
}

function styleConfig() {
  const styleUrl = env.VITE_MAP_STYLE_URL?.trim()
  const token = env.VITE_MAP_TOKEN?.trim()
  if (!styleUrl) return { style: DEFAULT_3D_STYLE, configured3d: true, token: '' }

  if (styleUrl.startsWith('mapbox://styles/')) {
    if (!token) return { style: DEFAULT_3D_STYLE, configured3d: true, token: '' }
    const path = styleUrl.replace('mapbox://styles/', '')
    return {
      style: `https://api.mapbox.com/styles/v1/${path}.json?access_token=${encodeURIComponent(token)}`,
      configured3d: true,
      token,
    }
  }

  try {
    const url = new URL(styleUrl, window.location.origin)
    if (url.hostname.includes('maptiler.com') && token && !url.searchParams.has('key')) url.searchParams.set('key', token)
    if (url.hostname.includes('mapbox.com') && token && !url.searchParams.has('access_token')) url.searchParams.set('access_token', token)
    return { style: url.toString(), configured3d: true, token: token ?? '' }
  } catch {
    return { style: DEFAULT_3D_STYLE, configured3d: true, token: '' }
  }
}

function addToken(url: string, token: string) {
  if (!token || !/^https?:/.test(url)) return url
  try {
    const parsed = new URL(url)
    if (parsed.hostname.includes('mapbox.com') && !parsed.searchParams.has('access_token')) parsed.searchParams.set('access_token', token)
    if (parsed.hostname.includes('maptiler.com') && !parsed.searchParams.has('key')) parsed.searchParams.set('key', token)
    return parsed.toString()
  } catch {
    return url
  }
}

function enable3DBuildings(map: maplibregl.Map) {
  const layers: maplibregl.LayerSpecification[] = map.getStyle().layers ?? []
  if (layers.some((layer) => layer.type === 'fill-extrusion')) return
  const building = layers.find((layer) => layer.type === 'fill' && /building/i.test(layer.id) && 'source-layer' in layer)
  if (!building || !('source' in building) || !building.source || !('source-layer' in building)) return

  map.addLayer({
    id: 'smartfleet-3d-buildings',
    type: 'fill-extrusion',
    source: building.source,
    'source-layer': building['source-layer'],
    minzoom: 14,
    paint: {
      'fill-extrusion-color': '#d8e0e5',
      'fill-extrusion-height': ['coalesce', ['get', 'render_height'], ['get', 'height'], 8],
      'fill-extrusion-base': ['coalesce', ['get', 'render_min_height'], ['get', 'min_height'], 0],
      'fill-extrusion-opacity': 0.8,
    },
  })
}

function markerTone(status: string) {
  const normalized = status.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase()
  return normalized.includes('risque') ? 'risk' : normalized.includes('arret') ? 'stopped' : 'moving'
}

function normalizeHeading(heading?: number) {
  if (heading === undefined || !Number.isFinite(heading)) return 0
  return ((heading % 360) + 360) % 360
}

function formatPopupTimestamp(timestamp?: string | null) {
  if (!timestamp) return 'Indisponible'
  const date = new Date(timestamp)
  if (Number.isNaN(date.getTime())) return 'Indisponible'
  return date.toLocaleString('fr-FR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  })
}

function truckPopupHtml(truck: MapFleetTruck) {
  const speed = truck.speed > 0 ? `${Math.round(truck.speed)} km/h` : 'À l’arrêt'
  const lastUpdate = formatPopupTimestamp(truck.receivedAt ?? truck.recordedAt ?? truck.updatedAt)
  const tone = markerTone(truck.status)
  const progress = truck.routeProgressPct === undefined ? '—' : `${Math.round(truck.routeProgressPct)}%`
  const remaining = truck.routeDistanceRemainingKm === null || truck.routeDistanceRemainingKm === undefined ? '—' : `${truck.routeDistanceRemainingKm.toFixed(1)} km`
  return `<section class="fleet-truck-popup-card"><header><span class="fleet-truck-popup-status fleet-truck-popup-status--${tone}">${escapeHtml(truck.status)}</span><strong>${escapeHtml(truck.id)}</strong></header><h3>${escapeHtml(truck.name)}</h3><dl><div><dt>Conducteur</dt><dd>${escapeHtml(truck.driver ?? 'Non affecté')}</dd></div><div><dt>Vitesse</dt><dd>${speed}</dd></div><div><dt>Mission</dt><dd>${escapeHtml(truck.mission)}</dd></div><div><dt>Progression</dt><dd>${progress} · ${remaining} restants</dd></div><div><dt>Coordonnées</dt><dd>${truck.lat.toFixed(5)}, ${truck.lon.toFixed(5)}</dd></div><div><dt>Dernière mise à jour</dt><dd>${escapeHtml(lastUpdate)}</dd></div></dl></section>`
}

function markerHtml(truck: MapFleetTruck, selected: boolean) {
  const driver = truck.driver ?? 'Conducteur non affecté'
  const rotation = normalizeHeading(truck.heading) - 90
  const stopped = markerTone(truck.status) === 'stopped'
  return `<span class="fleet-maplibre-marker fleet-maplibre-marker--${markerTone(truck.status)} ${selected ? 'fleet-maplibre-marker--selected' : ''}" style="--marker-heading:${rotation}deg"><span class="fleet-maplibre-truck">${TRUCK_GLYPH}</span><span class="fleet-maplibre-label"><strong>${escapeHtml(truck.id)}</strong><small>${escapeHtml(driver)}</small>${stopped ? '<small class="fleet-maplibre-stopped-label">À l’arrêt · 0 km/h</small>' : ''}</span></span>`
}

function telemetryBadgeHtml(truck: MapFleetTruck) {
  const label = truck.telemetryState === 'live' ? 'Temps réel' : truck.telemetryState === 'simulated' ? 'Simulé' : truck.telemetryState === 'stale' ? 'Données anciennes' : 'Hors ligne'
  const received = truck.receivedAt ? new Date(truck.receivedAt).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit', second: '2-digit' }) : 'jamais'
  const driver = truck.driver ? `Conducteur : ${escapeHtml(truck.driver)}` : 'Conducteur : non affecté'
  return `<span class="fleet-maplibre-data-badge fleet-maplibre-data-badge--${truck.telemetryState}"><strong>${label}</strong><small>${driver}</small><small>Mission : ${escapeHtml(truck.mission)}</small><small>Reçu : ${received}</small></span>`
}

function endpointElement(kind: 'start' | 'end' | 'stop', color: string, label: string) {
  const element = document.createElement('button')
  element.type = 'button'
  element.className = `fleet-maplibre-endpoint fleet-maplibre-endpoint--${kind}`
  element.style.setProperty('--route-color', color)
  element.title = label
  element.setAttribute('aria-label', label)
  element.dataset.label = label
  return element
}

function routeBearing(a: RoutePoint, b: RoutePoint) {
  const latitude = (a[0] * Math.PI) / 180
  const deltaLongitude = ((b[1] - a[1]) * Math.PI) / 180
  const y = Math.sin(deltaLongitude) * Math.cos((b[0] * Math.PI) / 180)
  const x = Math.cos(latitude) * Math.sin((b[0] * Math.PI) / 180) - Math.sin(latitude) * Math.cos((b[0] * Math.PI) / 180) * Math.cos(deltaLongitude)
  return ((Math.atan2(y, x) * 180) / Math.PI + 360) % 360
}

function routeDirectionElement(color: string, bearing: number) {
  const element = document.createElement('span')
  element.className = 'fleet-route-direction'
  element.style.setProperty('--route-color', color)
  element.style.setProperty('--route-angle', `${bearing - 90}deg`)
  return element
}

function updateRouteDirectionMarkers(map: maplibregl.Map, route: RouteLayer, points: RoutePoint[], color: string) {
  route.directionMarkers.forEach((marker) => marker.remove())
  route.directionMarkers = []
  if (points.length < 4) return
  const sampleIndexes = [0.2, 0.42, 0.64, 0.84].map((ratio) => Math.min(points.length - 2, Math.max(1, Math.round((points.length - 1) * ratio))))
  sampleIndexes.forEach((index) => {
    const marker = new maplibregl.Marker({ element: routeDirectionElement(color, routeBearing(points[index], points[index + 1])), anchor: 'center' })
      .setLngLat([points[index][1], points[index][0]])
      .addTo(map)
    route.directionMarkers.push(marker)
  })
}

function markerElement(truck: MapFleetTruck, selected: boolean, onSelect: () => void) {
  const element = document.createElement('button')
  element.type = 'button'
  element.className = `fleet-maplibre-marker-hit-area${markerTone(truck.status) === 'stopped' ? ' fleet-maplibre-marker-hit-area--stopped' : ''}`
  element.innerHTML = `${markerHtml(truck, selected)}${telemetryBadgeHtml(truck)}`
  element.title = `${truck.id} — ${truck.name}`
  element.setAttribute('aria-label', `Voir ${truck.name}`)
  element.addEventListener('click', (event) => {
    event.stopPropagation()
    onSelect()
  })
  return element
}

function updateMarkerElement(element: HTMLElement, truck: MapFleetTruck, selected: boolean) {
  element.classList.toggle('fleet-maplibre-marker-hit-area--stopped', markerTone(truck.status) === 'stopped')
  const marker = element.querySelector<HTMLElement>('.fleet-maplibre-marker')
  const labelId = marker?.querySelector<HTMLElement>('.fleet-maplibre-label strong')
  const labelDriver = marker?.querySelector<HTMLElement>('.fleet-maplibre-label small')
  if (!marker || !labelId || !labelDriver) {
    element.innerHTML = `${markerHtml(truck, selected)}${telemetryBadgeHtml(truck)}`
  } else {
    marker.className = `fleet-maplibre-marker fleet-maplibre-marker--${markerTone(truck.status)} ${selected ? 'fleet-maplibre-marker--selected' : ''}`
    marker.style.setProperty('--marker-heading', `${normalizeHeading(truck.heading) - 90}deg`)
    labelId.textContent = truck.id
    labelDriver.textContent = truck.driver ?? 'Conducteur non affecté'
    const badge = element.querySelector<HTMLElement>('.fleet-maplibre-data-badge')
    if (badge) badge.outerHTML = telemetryBadgeHtml(truck)
  }
  element.title = `${truck.id} — ${truck.name}`
}

function animateMarker(marker: maplibregl.Marker, target: [number, number], duration = 900) {
  const start = marker.getLngLat()
  const distance = Math.hypot(start.lng - target[0], start.lat - target[1])
  if (distance < 0.000001) {
    marker.setLngLat(target)
    return 0
  }
  const startedAt = performance.now()
  const tick = (now: number) => {
    const progress = Math.min(1, (now - startedAt) / duration)
    const eased = progress < 0.5 ? 2 * progress * progress : 1 - ((-2 * progress + 2) ** 2) / 2
    marker.setLngLat([
      start.lng + (target[0] - start.lng) * eased,
      start.lat + (target[1] - start.lat) * eased,
    ])
    if (progress < 1) return window.requestAnimationFrame(tick)
    return 0
  }
  return window.requestAnimationFrame(tick)
}

function routeErrorMessage(error: unknown) {
  const detail = error instanceof Error && error.message ? error.message : 'service de routage indisponible'
  return `Trajet indisponible : ${detail}. Aucune ligne n’a été dessinée.`
}

type RecenterTarget = { center: [number, number]; zoom: number; pitch: number; label: string }

export function useMapLibreFleetMap(
  trucks: MapFleetTruck[],
  selectedTruckId: string,
  onSelect: (truckId: string) => void,
  containerSelector = '.map-canvas',
  focusSelectedTruck = false,
  onRouteState?: (truckId: string, state: FleetRouteState) => void,
  onExitFocus?: () => void,
  onManualCameraChange?: (paused: boolean) => void,
) {
  const mapRef = useRef<maplibregl.Map | null>(null)
  const hostRef = useRef<HTMLElement | null>(null)
  const markersRef = useRef(new Map<string, maplibregl.Marker>())
  const markerElementsRef = useRef(new Map<string, HTMLElement>())
  const markerPopupsRef = useRef(new Map<string, maplibregl.Popup>())
  const routesRef = useRef(new Map<string, RouteLayer>())
  const routeRequestsRef = useRef(new Map<string, AbortController>())
  const markerAnimationsRef = useRef(new Map<string, number>())
  const onSelectRef = useRef(onSelect)
  const onRouteStateRef = useRef(onRouteState)
  const onManualCameraChangeRef = useRef(onManualCameraChange)
  const selectedRef = useRef(selectedTruckId)
  const focusedViewKeyRef = useRef<string | null>(null)
  const previousSelectedIdRef = useRef<string | null>(null)
  const globalViewKeyRef = useRef<string | null>(null)
  const manualCameraRef = useRef(false)
  const recenterTargetRef = useRef<RecenterTarget>({ center: MAP_CENTER, zoom: 11, pitch: 0, label: 'Centrer la flotte' })
  const [mapReady, setMapReady] = useState(false)
  const truckToFocus = focusSelectedTruck ? trucks.find((truck) => truck.id === selectedTruckId) : undefined

  useEffect(() => {
    onSelectRef.current = onSelect
    selectedRef.current = selectedTruckId
  }, [onSelect, selectedTruckId])

  useEffect(() => {
    onRouteStateRef.current = onRouteState
  }, [onRouteState])

  useEffect(() => {
    onManualCameraChangeRef.current = onManualCameraChange
  }, [onManualCameraChange])

  useEffect(() => {
    recenterTargetRef.current = truckToFocus
      ? { center: [truckToFocus.lon, truckToFocus.lat], zoom: 16.8, pitch: 62, label: `Centrer ${truckToFocus.id}` }
      : { center: MAP_CENTER, zoom: 11, pitch: 0, label: 'Centrer la flotte' }
  }, [truckToFocus])

  useEffect(() => {
    const element = document.querySelector<HTMLElement>(containerSelector)
    if (!element || mapRef.current) return

    const markers = markersRef.current
    const markerElements = markerElementsRef.current
    const markerPopups = markerPopupsRef.current
    const routes = routesRef.current
    const routeRequests = routeRequestsRef.current
    const markerAnimations = markerAnimationsRef.current

    const config = styleConfig()
    element.dataset.mapMode = config.configured3d ? '3d' : '2d'
    const host = document.createElement('div')
    host.className = 'fleet-maplibre-host'
    element.prepend(host)
    hostRef.current = host

    const map = new maplibregl.Map({
      container: host,
      style: config.style,
      center: recenterTargetRef.current.center,
      zoom: recenterTargetRef.current.zoom,
      pitch: config.configured3d ? 50 : 0,
      bearing: config.configured3d ? -18 : 0,
      maxPitch: 70,
      minZoom: 3,
      maxZoom: 20,
      attributionControl: { compact: true },
      scrollZoom: true,
      dragRotate: true,
      touchZoomRotate: true,
      transformRequest: (url: string) => ({ url: addToken(url, config.token) }),
    })
    let fallbackApplied = false
    let styleErrorCount = 0
    let fallbackTimer: number | undefined

    const applyRoadFallback = () => {
      if (fallbackApplied) return
      fallbackApplied = true
      if (fallbackTimer !== undefined) window.clearTimeout(fallbackTimer)
      routeRequests.forEach((controller) => controller.abort())
      routeRequests.clear()
      routes.forEach((route, id) => {
        route.start.remove()
        route.end.remove()
        route.stops.forEach((stop) => stop.remove())
        route.directionMarkers.forEach((marker) => marker.remove())
        onRouteStateRef.current?.(id, { status: 'loading' })
      })
      routes.clear()
      setMapReady(false)
      element.dataset.mapMode = '2d'
      const locationChip = host.querySelector<HTMLElement>('.fleet-maplibre-location-chip')
      if (locationChip) locationChip.textContent = 'Casablanca · carte routière'
      map.once('style.load', () => {
        setMapReady(true)
        window.setTimeout(() => map.resize(), 0)
      })
      map.setStyle(roadFallbackStyle(), { diff: false })
    }

    map.addControl(new maplibregl.NavigationControl({ visualizePitch: true }), 'top-left')
    map.addControl(new maplibregl.FullscreenControl(), 'top-right')
    map.addControl(new maplibregl.ScaleControl({ maxWidth: 90, unit: 'metric' }), 'bottom-left')

    const locationControl: maplibregl.IControl = {
      onAdd: () => {
        const chip = document.createElement('div')
        chip.className = 'fleet-maplibre-location-chip maplibregl-ctrl'
        chip.textContent = 'Casablanca, Maroc'
        return chip
      },
      onRemove: () => undefined,
    }
    map.addControl(locationControl, 'top-left')

    const toolsControl: maplibregl.IControl = {
      onAdd: (controlMap: maplibregl.Map) => {
        const wrapper = document.createElement('div')
        wrapper.className = 'fleet-maplibre-tools maplibregl-ctrl'
        const allRoutes = document.createElement('button')
        allRoutes.type = 'button'
        allRoutes.className = 'fleet-maplibre-tool fleet-maplibre-tool--routes'
        allRoutes.textContent = 'Tous les trajets'
        allRoutes.title = 'Afficher tous les trajets'
        const recenter = document.createElement('button')
        recenter.type = 'button'
        recenter.className = 'fleet-maplibre-tool fleet-maplibre-tool--recenter'
        recenter.textContent = '⌾'
        recenter.title = recenterTargetRef.current.label

        allRoutes.addEventListener('click', () => {
          onExitFocus?.()
          manualCameraRef.current = false
          onManualCameraChangeRef.current?.(false)
          fitAllRoutes(controlMap, routesRef.current, markersRef.current)
        })
        recenter.addEventListener('click', () => {
          const target = recenterTargetRef.current
          manualCameraRef.current = false
          onManualCameraChangeRef.current?.(false)
          controlMap.easeTo({ center: target.center, zoom: target.zoom, pitch: target.pitch, duration: 800, essential: true })
        })
        wrapper.append(allRoutes, recenter)
        return wrapper
      },
      onRemove: () => undefined,
    }
    map.addControl(toolsControl, 'top-right')

    const markManualCameraInteraction = (event: { originalEvent?: Event }) => {
      if (event.originalEvent) {
        manualCameraRef.current = true
        onManualCameraChangeRef.current?.(true)
      }
    }
    map.on('dragstart', markManualCameraInteraction)
    map.on('zoomstart', markManualCameraInteraction)
    map.on('rotatestart', markManualCameraInteraction)
    map.on('pitchstart', markManualCameraInteraction)

    map.on('error', (event) => {
      if (fallbackApplied) return
      const sourceId = 'sourceId' in event ? String(event.sourceId ?? '') : ''
      const message = event.error?.message ?? ''
      if (sourceId.startsWith('fleet-route-') || sourceId.startsWith('fleet-progress-') || /fleet-(route|progress)-/i.test(message)) return
      styleErrorCount += 1
      if (styleErrorCount >= 4) applyRoadFallback()
    })

    map.on('load', () => {
      if (fallbackTimer !== undefined) window.clearTimeout(fallbackTimer)
      if (config.configured3d) enable3DBuildings(map)
      setMapReady(true)
      window.setTimeout(() => map.resize(), 0)
      fallbackTimer = window.setTimeout(() => {
        if (fallbackApplied) return
        const baseLayers = (map.getStyle().layers ?? [])
          .filter((layer) => !layer.id.startsWith('fleet-') && layer.type !== 'background' && 'source' in layer)
          .map((layer) => layer.id)
        if (baseLayers.length === 0 || map.queryRenderedFeatures({ layers: baseLayers }).length === 0) applyRoadFallback()
      }, 6500)
    })
    mapRef.current = map

    return () => {
      routeRequests.forEach((controller) => controller.abort())
      routeRequests.clear()
      if (fallbackTimer !== undefined) window.clearTimeout(fallbackTimer)
      markerAnimations.forEach((animation) => window.cancelAnimationFrame(animation))
      markerAnimations.clear()
      routes.clear()
      markerPopups.forEach((popup) => popup.remove())
      markerPopups.clear()
      markers.clear()
      markerElements.clear()
      focusedViewKeyRef.current = null
      globalViewKeyRef.current = null
      manualCameraRef.current = false
      setMapReady(false)
      map.remove()
      host.remove()
      hostRef.current = null
      mapRef.current = null
    }
  }, [containerSelector])

  useEffect(() => {
    const map = mapRef.current
    if (!map || !mapReady) return
    const allRoutesTool = document.querySelector<HTMLButtonElement>(`${containerSelector} .fleet-maplibre-tool--routes`)
    if (allRoutesTool) {
      allRoutesTool.textContent = focusSelectedTruck ? 'Retour à toute la flotte' : 'Tous les trajets'
      allRoutesTool.title = focusSelectedTruck ? 'Retour à toute la flotte' : 'Afficher tous les trajets'
    }
    if (focusSelectedTruck) globalViewKeyRef.current = null
    else focusedViewKeyRef.current = null

    const activeIds = new Set(trucks.map((truck) => truck.id))
    trucks.forEach((truck) => {
      const color = routeColor(truck.id)
      const key = routeKey(truck)
      let route = routesRef.current.get(truck.id)

      if (!route || route.requestKey !== key) {
        routeRequestsRef.current.get(truck.id)?.abort()
        if (route) {
          if (map.getLayer(route.casingLayerId)) map.removeLayer(route.casingLayerId)
          if (map.getLayer(route.layerId)) map.removeLayer(route.layerId)
          if (map.getLayer(route.progressLayerId)) map.removeLayer(route.progressLayerId)
          if (map.getSource(route.sourceId)) map.removeSource(route.sourceId)
          if (map.getSource(route.progressSourceId)) map.removeSource(route.progressSourceId)
          route.start.remove()
          route.end.remove()
          route.stops.forEach((stop) => stop.remove())
          route.directionMarkers.forEach((marker) => marker.remove())
        }

        const sourceId = `fleet-route-${truck.id.replace(/[^a-zA-Z0-9_-]/g, '-')}`
        const casingLayerId = `${sourceId}-casing`
        const layerId = `${sourceId}-line`
        const progressSourceId = `${sourceId}-progress`
        const progressLayerId = `${sourceId}-progress-line`
        map.addSource(sourceId, { type: 'geojson', lineMetrics: true, data: { type: 'Feature', properties: {}, geometry: { type: 'LineString', coordinates: [] } } })
        map.addSource(progressSourceId, { type: 'geojson', lineMetrics: true, data: { type: 'Feature', properties: {}, geometry: { type: 'LineString', coordinates: [] } } })
        map.addLayer({
          id: casingLayerId,
          type: 'line',
          source: sourceId,
          layout: { 'line-cap': 'round', 'line-join': 'round' },
          paint: { 'line-color': '#ffffff', 'line-width': truck.id === selectedTruckId ? 13 : 7, 'line-opacity': 0 },
        })
        map.addLayer({
          id: layerId,
          type: 'line',
          source: sourceId,
          layout: { 'line-cap': 'round', 'line-join': 'round' },
          paint: { 'line-color': color, 'line-width': truck.id === selectedTruckId ? 4 : 3, 'line-opacity': 0, 'line-dasharray': [1.2, 1.6] },
        })
        map.addLayer({
          id: progressLayerId,
          type: 'line',
          source: progressSourceId,
          layout: { 'line-cap': 'round', 'line-join': 'round' },
          paint: { 'line-color': color, 'line-width': truck.id === selectedTruckId ? 8 : 4, 'line-opacity': 0 },
        })

        const start = new maplibregl.Marker({ element: endpointElement('start', color, `Départ · ${truck.start.label}`), anchor: 'center' })
          .setLngLat([truck.start.lon, truck.start.lat]).addTo(map)
        const end = new maplibregl.Marker({ element: endpointElement('end', color, `Arrivée · ${truck.end.label}`), anchor: 'center' })
          .setLngLat([truck.end.lon, truck.end.lat]).addTo(map)
        const stops = (truck.stops ?? []).map((stop, index) => new maplibregl.Marker({ element: endpointElement('stop', color, `Arrêt ${index + 1} · ${stop.label}`), anchor: 'center' })
          .setLngLat([stop.lon, stop.lat]).addTo(map))
        route = {
          sourceId,
          casingLayerId,
          layerId,
          progressSourceId,
          progressLayerId,
          start,
          end,
          stops,
          directionMarkers: [],
          geometry: [],
          distanceKm: null,
          durationMin: null,
          source: null,
          error: null,
          requestKey: key,
          loaded: false,
        }
        routesRef.current.set(truck.id, route)

        const controller = new AbortController()
        routeRequestsRef.current.set(truck.id, controller)
        const currentRoute = route
        onRouteStateRef.current?.(truck.id, { status: 'loading' })
        fetchRoadRoute(truck.start, truck.end, truck.stops ?? [], controller.signal)
          .then((result) => {
            if (routesRef.current.get(truck.id) !== currentRoute) return
            currentRoute.geometry = result.points
            currentRoute.distanceKm = result.distanceKm
            currentRoute.durationMin = result.durationMin
            currentRoute.source = result.source
            currentRoute.error = null
            currentRoute.loaded = true
            const source = map.getSource(sourceId) as maplibregl.GeoJSONSource | undefined
            source?.setData({ type: 'Feature', properties: {}, geometry: { type: 'LineString', coordinates: result.points.map(([lat, lon]) => [lon, lat]) } })
            const activeRoute = truck.id === selectedRef.current
            const pathColor = color
            updateRouteDirectionMarkers(map, currentRoute, result.points, pathColor)
            updateRouteProgress(map, currentRoute, truck)
            map.setPaintProperty(currentRoute.casingLayerId, 'line-color', '#ffffff')
            map.setPaintProperty(currentRoute.casingLayerId, 'line-opacity', activeRoute ? 0.18 : 0.08)
            map.setPaintProperty(layerId, 'line-color', pathColor)
            map.setPaintProperty(layerId, 'line-opacity', activeRoute ? 0.3 : 0.16)
            map.setPaintProperty(currentRoute.progressLayerId, 'line-color', pathColor)
            map.setPaintProperty(currentRoute.progressLayerId, 'line-opacity', activeRoute ? 1 : 0.72)
            currentRoute.directionMarkers.forEach((marker) => {
              marker.getElement().style.opacity = activeRoute ? '0.95' : '0.12'
            })
            onRouteStateRef.current?.(truck.id, {
              status: 'ready',
              distanceKm: result.distanceKm,
              durationMin: result.durationMin,
              source: result.source,
              geometry: result.points,
            })
          })
          .catch((error) => {
            if (routesRef.current.get(truck.id) !== currentRoute || controller.signal.aborted) return
            currentRoute.geometry = []
            currentRoute.distanceKm = null
            currentRoute.durationMin = null
            currentRoute.source = null
            currentRoute.error = routeErrorMessage(error)
            currentRoute.loaded = false
            currentRoute.directionMarkers.forEach((marker) => marker.remove())
            currentRoute.directionMarkers = []
            map.setPaintProperty(currentRoute.casingLayerId, 'line-opacity', 0)
            map.setPaintProperty(layerId, 'line-opacity', 0)
            map.setPaintProperty(currentRoute.progressLayerId, 'line-opacity', 0)
            const progressSource = map.getSource(currentRoute.progressSourceId) as maplibregl.GeoJSONSource | undefined
            progressSource?.setData({ type: 'Feature', properties: {}, geometry: { type: 'LineString', coordinates: [] } })
            onRouteStateRef.current?.(truck.id, { status: 'error', error: currentRoute.error })
          })
          .finally(() => {
            if (routeRequestsRef.current.get(truck.id) === controller) routeRequestsRef.current.delete(truck.id)
          })
      } else {
        route.start.setLngLat([truck.start.lon, truck.start.lat])
        route.end.setLngLat([truck.end.lon, truck.end.lat])
        route.stops.forEach((marker, index) => {
          const stop = truck.stops?.[index]
          if (stop) marker.setLngLat([stop.lon, stop.lat])
        })
      }

      const activeRoute = truck.id === selectedTruckId
      const pathColor = color
      route.start.getElement().classList.toggle('fleet-maplibre-endpoint--active', activeRoute)
      route.end.getElement().classList.toggle('fleet-maplibre-endpoint--active', activeRoute)
      route.stops.forEach((stop) => stop.getElement().classList.toggle('fleet-maplibre-endpoint--active', activeRoute))
      map.setPaintProperty(route.casingLayerId, 'line-color', '#ffffff')
      map.setPaintProperty(route.casingLayerId, 'line-width', activeRoute ? 13 : 7)
      map.setPaintProperty(route.casingLayerId, 'line-opacity', route.loaded ? (activeRoute ? 0.18 : 0.08) : 0)
      map.setPaintProperty(route.layerId, 'line-color', pathColor)
      map.setPaintProperty(route.layerId, 'line-width', activeRoute ? 4 : 3)
      if (route.loaded) map.setPaintProperty(route.layerId, 'line-opacity', activeRoute ? 0.3 : 0.16)
      map.setPaintProperty(route.progressLayerId, 'line-color', pathColor)
      map.setPaintProperty(route.progressLayerId, 'line-width', activeRoute ? 8 : 4)
      if (route.loaded) {
        map.setPaintProperty(route.progressLayerId, 'line-opacity', activeRoute ? 1 : 0.72)
        updateRouteProgress(map, route, truck)
      }
      route.directionMarkers.forEach((marker) => {
        marker.getElement().style.setProperty('--route-color', pathColor)
        marker.getElement().style.opacity = activeRoute ? '0.95' : '0.12'
      })

      const existing = markersRef.current.get(truck.id)
      if (existing) {
        const previousAnimation = markerAnimationsRef.current.get(truck.id)
        if (previousAnimation) window.cancelAnimationFrame(previousAnimation)
        const animation = animateMarker(existing, [truck.lon, truck.lat])
        if (animation) markerAnimationsRef.current.set(truck.id, animation)
        const element = markerElementsRef.current.get(truck.id)
        if (element) updateMarkerElement(element, truck, truck.id === selectedTruckId)
        markerPopupsRef.current.get(truck.id)?.setHTML(truckPopupHtml(truck))
        return
      }

      const element = markerElement(truck, truck.id === selectedTruckId, () => onSelectRef.current(truck.id))
      const popup = new maplibregl.Popup({
        closeButton: true,
        closeOnClick: false,
        offset: 28,
        className: 'fleet-maplibre-popup',
      }).setHTML(truckPopupHtml(truck))
      const marker = new maplibregl.Marker({ element, anchor: 'center', pitchAlignment: 'map', rotationAlignment: 'map' })
        .setPopup(popup)
        .setLngLat([truck.lon, truck.lat]).addTo(map)
      markersRef.current.set(truck.id, marker)
      markerElementsRef.current.set(truck.id, element)
      markerPopupsRef.current.set(truck.id, popup)
    })

    routesRef.current.forEach((route, id) => {
      if (!activeIds.has(id)) {
        routeRequestsRef.current.get(id)?.abort()
        routeRequestsRef.current.delete(id)
        if (map.getLayer(route.casingLayerId)) map.removeLayer(route.casingLayerId)
        if (map.getLayer(route.layerId)) map.removeLayer(route.layerId)
        if (map.getLayer(route.progressLayerId)) map.removeLayer(route.progressLayerId)
        if (map.getSource(route.sourceId)) map.removeSource(route.sourceId)
        if (map.getSource(route.progressSourceId)) map.removeSource(route.progressSourceId)
        route.start.remove()
        route.end.remove()
        route.stops.forEach((stop) => stop.remove())
        route.directionMarkers.forEach((marker) => marker.remove())
        routesRef.current.delete(id)
      }
    })
    markersRef.current.forEach((marker, id) => {
      if (!activeIds.has(id)) {
        const animation = markerAnimationsRef.current.get(id)
        if (animation) window.cancelAnimationFrame(animation)
        markerAnimationsRef.current.delete(id)
        marker.remove()
        markersRef.current.delete(id)
        markerElementsRef.current.delete(id)
        markerPopupsRef.current.get(id)?.remove()
        markerPopupsRef.current.delete(id)
      }
    })

    const selectedTruck = trucks.find((truck) => truck.id === selectedTruckId)
    if (selectedTruck && previousSelectedIdRef.current !== selectedTruckId) {
      markersRef.current.forEach((_marker, id) => {
        const element = markerElementsRef.current.get(id)
        const truck = trucks.find((item) => item.id === id)
        if (element && truck) updateMarkerElement(element, truck, id === selectedTruckId)
      })
      if (previousSelectedIdRef.current && !focusSelectedTruck) {
        map.flyTo({ center: [selectedTruck.lon, selectedTruck.lat], zoom: 17.1, pitch: 60, bearing: (selectedTruck.heading ?? 0) - 90, duration: 1150, essential: true })
      }
      previousSelectedIdRef.current = selectedTruckId
    }

    if (!focusSelectedTruck && trucks.length > 0) {
      const globalKey = `${containerSelector}:${trucks.map((truck) => `${truck.id}:${routeKey(truck)}`).sort().join('|')}`
      if (globalViewKeyRef.current !== globalKey) {
        fitAllRoutes(map, routesRef.current, markersRef.current)
        globalViewKeyRef.current = globalKey
      }
    }

    if (focusSelectedTruck && selectedTruck) {
      const key = `${containerSelector}:${selectedTruckId}:${routeKey(selectedTruck)}`
      const isNewFocus = focusedViewKeyRef.current !== key
      if (isNewFocus) {
        manualCameraRef.current = false
        onManualCameraChangeRef.current?.(false)
        map.flyTo({ center: [selectedTruck.lon, selectedTruck.lat], zoom: 16.8, pitch: 62, bearing: (selectedTruck.heading ?? 0) - 90, duration: 1200, essential: true })
        focusedViewKeyRef.current = key
      } else if (!manualCameraRef.current && map.getZoom() >= 14) {
        map.easeTo({ center: [selectedTruck.lon, selectedTruck.lat], duration: 650, essential: true })
      }
    }
  }, [containerSelector, focusSelectedTruck, mapReady, trucks, selectedTruckId])
}
