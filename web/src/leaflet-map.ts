import { useEffect, useRef } from 'react'
import * as L from 'leaflet'
import 'leaflet/dist/leaflet.css'

export type LeafletRouteEndpoint = {
  lat: number
  lon: number
  label: string
}

export type LeafletFleetTruck = {
  id: string
  name: string
  speed: number
  status: string
  lat: number
  lon: number
  start: LeafletRouteEndpoint
  end: LeafletRouteEndpoint
  heading?: number
  simulated: boolean
  source: string
}

type RoutePoint = [number, number]
type RouteResult = { points: RoutePoint[]; source: 'Valhalla' | 'OSRM / OSM' }
type RouteLayer = {
  line: L.Polyline
  start: L.Marker
  end: L.Marker
  requestKey: string
  loaded: boolean
}

const MAP_CENTER: L.LatLngExpression = [33.59, -7.61]
const ROUTE_COLORS = ['#ef6c43', '#327e8e', '#8b65c7', '#d4952f', '#3d8a67']
const TRUCK_GLYPH = '<svg viewBox="0 0 36 24" aria-hidden="true"><path d="M2.5 4.5h19v11h-19z"/><path d="M21.5 9h6l5.5 5v1.5h-11.5z"/><path d="M24 9v5h8"/><circle cx="8.5" cy="18" r="2.5"/><circle cx="27" cy="18" r="2.5"/><path d="M4.5 18h1.5m5 0h13m5 0h2.5"/></svg>'

function escapeHtml(value: string) {
  return value.replace(/[&<>'"]/g, (character) => ({
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    "'": '&#39;',
    '"': '&quot;',
  })[character] ?? character)
}

function markerIcon(truck: LeafletFleetTruck, selected: boolean) {
  const normalizedStatus = truck.status.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase()
  const tone = normalizedStatus.includes('risque') ? 'risk' : normalizedStatus.includes('arret') ? 'stopped' : 'moving'
  const rotation = truck.heading === undefined ? 0 : truck.heading
  return L.divIcon({
    className: 'fleet-leaflet-icon',
    html: `<span class="fleet-leaflet-marker fleet-leaflet-marker--${tone} ${selected ? 'fleet-leaflet-marker--selected' : ''}" style="--marker-heading:${rotation}deg"><span class="fleet-leaflet-truck">${TRUCK_GLYPH}</span></span>`,
    iconSize: [38, 38],
    iconAnchor: [19, 19],
    popupAnchor: [0, -19],
  })
}

function endpointIcon(color: string, kind: 'start' | 'end') {
  return L.divIcon({
    className: 'fleet-route-endpoint-icon',
    html: `<span class="fleet-route-endpoint fleet-route-endpoint--${kind}" style="--route-color:${color}"></span>`,
    iconSize: [24, 24],
    iconAnchor: [12, 12],
  })
}

function routeColor(id: string) {
  let hash = 0
  for (const character of id) hash = (hash * 31 + character.charCodeAt(0)) >>> 0
  return ROUTE_COLORS[hash % ROUTE_COLORS.length]
}

function routeKey(truck: LeafletFleetTruck) {
  return [truck.start.lat, truck.start.lon, truck.end.lat, truck.end.lon].map((value) => value.toFixed(5)).join(':')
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

async function fetchRoadRoute(start: LeafletRouteEndpoint, end: LeafletRouteEndpoint, signal: AbortSignal): Promise<RouteResult> {
  const host = window.location.hostname || 'localhost'

  try {
    const response = await fetch(`http://${host}:8002/route`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      signal,
      body: JSON.stringify({
        locations: [{ lat: start.lat, lon: start.lon }, { lat: end.lat, lon: end.lon }],
        costing: 'truck',
        directions_options: { units: 'kilometers' },
      }),
    })
    if (!response.ok) throw new Error(`Valhalla HTTP ${response.status}`)
    const data = await response.json() as { trip?: { legs?: Array<{ shape?: string }> } }
    const shape = data.trip?.legs?.[0]?.shape
    if (!shape) throw new Error('Valhalla n’a pas renvoyé de géométrie')
    const points = decodePolyline(shape)
    if (points.length < 2) throw new Error('Géométrie Valhalla insuffisante')
    return { points, source: 'Valhalla' }
  } catch (valhallaError) {
    if (signal.aborted) throw valhallaError
    const osrmUrl = `https://router.project-osrm.org/route/v1/driving/${start.lon},${start.lat};${end.lon},${end.lat}?overview=full&geometries=geojson`
    const response = await fetch(osrmUrl, { headers: { Accept: 'application/json' }, signal })
    if (!response.ok) throw new Error(`OSRM HTTP ${response.status}`)
    const data = await response.json() as { routes?: Array<{ geometry?: { coordinates?: number[][] } }> }
    const coordinates = data.routes?.[0]?.geometry?.coordinates ?? []
    const points = coordinates
      .filter((point) => point.length >= 2)
      .map((point) => [point[1], point[0]] as RoutePoint)
    if (points.length < 2) throw new Error('OSRM n’a pas renvoyé de géométrie')
    return { points, source: 'OSRM / OSM' }
  }
}

function popupHtml(truck: LeafletFleetTruck) {
  const status = escapeHtml(truck.status)
  const source = truck.simulated ? 'Position simulée par le backend' : `Source : ${escapeHtml(truck.source)}`
  const speed = truck.speed > 0 ? `${Math.round(truck.speed)} km/h` : 'À l’arrêt'
  return `<div class="fleet-popup"><strong>${escapeHtml(truck.name)}</strong><span>${escapeHtml(truck.id)} · ${speed}</span><small>${truck.lat.toFixed(5)}, ${truck.lon.toFixed(5)}</small><em>${status} · ${source}</em></div>`
}

function addRecenterControl(map: L.Map) {
  const control = new L.Control({ position: 'topright' })
  control.onAdd = () => {
    const button = L.DomUtil.create('button', 'leaflet-recenter-control')
    button.type = 'button'
    button.title = 'Centrer la flotte'
    button.setAttribute('aria-label', 'Centrer la flotte')
    button.textContent = '⌾'
    L.DomEvent.disableClickPropagation(button)
    L.DomEvent.on(button, 'click', () => map.setView(MAP_CENTER, 11, { animate: true }))
    return button
  }
  control.addTo(map)
}

export function useLeafletFleetMap(
  trucks: LeafletFleetTruck[],
  selectedTruckId: string,
  onSelect: (truckId: string) => void,
) {
  const mapRef = useRef<L.Map | null>(null)
  const markersRef = useRef(new Map<string, L.Marker>())
  const routesRef = useRef(new Map<string, RouteLayer>())
  const routeRequestsRef = useRef(new Map<string, AbortController>())
  const onSelectRef = useRef(onSelect)

  useEffect(() => {
    onSelectRef.current = onSelect
  }, [onSelect])

  useEffect(() => {
    const element = document.querySelector<HTMLElement>('.map-canvas')
    if (!element || mapRef.current) return

    const map = L.map(element, {
      center: MAP_CENTER,
      zoom: 11,
      minZoom: 8,
      maxZoom: 18,
      zoomControl: true,
      scrollWheelZoom: true,
      attributionControl: true,
    })

    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap contributors',
    }).addTo(map)

    addRecenterControl(map)
    mapRef.current = map
    window.setTimeout(() => map.invalidateSize(), 0)

    return () => {
      routeRequestsRef.current.forEach((controller) => controller.abort())
      routeRequestsRef.current.clear()
      routesRef.current.forEach((route) => {
        route.line.removeFrom(map)
        route.start.removeFrom(map)
        route.end.removeFrom(map)
      })
      routesRef.current.clear()
      markersRef.current.clear()
      map.remove()
      mapRef.current = null
    }
  }, [])

  useEffect(() => {
    const map = mapRef.current
    if (!map) return

    const activeIds = new Set(trucks.map((truck) => truck.id))
    trucks.forEach((truck) => {
      const color = routeColor(truck.id)
      const key = routeKey(truck)
      let route = routesRef.current.get(truck.id)

      if (!route || route.requestKey !== key) {
        routeRequestsRef.current.get(truck.id)?.abort()
        if (route) {
          route.line.removeFrom(map)
          route.start.removeFrom(map)
          route.end.removeFrom(map)
        }

        const line = L.polyline([], {
          color,
          weight: truck.id === selectedTruckId ? 5 : 3.5,
          opacity: 0,
          lineCap: 'round',
          lineJoin: 'round',
          className: 'fleet-real-route',
        }).addTo(map)
        const start = L.marker([truck.start.lat, truck.start.lon], { icon: endpointIcon(color, 'start'), zIndexOffset: 200 })
          .addTo(map)
          .bindTooltip(`Départ · ${escapeHtml(truck.start.label)}`, { direction: 'top', offset: [0, -9] })
        const end = L.marker([truck.end.lat, truck.end.lon], { icon: endpointIcon(color, 'end'), zIndexOffset: 200 })
          .addTo(map)
          .bindTooltip(`Arrêt · ${escapeHtml(truck.end.label)}`, { direction: 'top', offset: [0, -9] })
        route = { line, start, end, requestKey: key, loaded: false }
        routesRef.current.set(truck.id, route)

        const controller = new AbortController()
        routeRequestsRef.current.set(truck.id, controller)
        const currentRoute = route
        fetchRoadRoute(truck.start, truck.end, controller.signal)
          .then((result) => {
            if (routesRef.current.get(truck.id) !== currentRoute) return
            currentRoute.line.setLatLngs(result.points)
            currentRoute.line.setStyle({ opacity: truck.id === selectedTruckId ? 0.95 : 0.78 })
            currentRoute.loaded = true
            currentRoute.start.setTooltipContent(`Départ · ${escapeHtml(truck.start.label)} · ${result.source}`)
            currentRoute.end.setTooltipContent(`Arrêt · ${escapeHtml(truck.end.label)} · ${result.source}`)
          })
          .catch(() => {
            if (routesRef.current.get(truck.id) !== currentRoute || controller.signal.aborted) return
            currentRoute.start.setTooltipContent(`Départ · ${escapeHtml(truck.start.label)} · Routage indisponible`)
            currentRoute.end.setTooltipContent(`Arrêt · ${escapeHtml(truck.end.label)} · Routage indisponible`)
          })
          .finally(() => {
            if (routeRequestsRef.current.get(truck.id) === controller) routeRequestsRef.current.delete(truck.id)
          })
      } else {
        route.start.setLatLng([truck.start.lat, truck.start.lon])
        route.end.setLatLng([truck.end.lat, truck.end.lon])
      }

      route.line.setStyle({
        color,
        weight: truck.id === selectedTruckId ? 5 : 3.5,
        opacity: route.loaded ? (truck.id === selectedTruckId ? 0.95 : 0.78) : 0,
      })

      const existing = markersRef.current.get(truck.id)
      if (existing) {
        existing.setLatLng([truck.lat, truck.lon])
        existing.setIcon(markerIcon(truck, truck.id === selectedTruckId))
        existing.setPopupContent(popupHtml(truck))
        return
      }

      const marker = L.marker([truck.lat, truck.lon], {
        icon: markerIcon(truck, truck.id === selectedTruckId),
        title: `${truck.name} — ${truck.speed} km/h`,
        zIndexOffset: 500,
      })
        .addTo(map)
        .bindPopup(popupHtml(truck), { closeButton: true, className: 'fleet-leaflet-popup' })

      marker.on('click', () => onSelectRef.current(truck.id))
      markersRef.current.set(truck.id, marker)
    })

    routesRef.current.forEach((route, id) => {
      if (!activeIds.has(id)) {
        routeRequestsRef.current.get(id)?.abort()
        routeRequestsRef.current.delete(id)
        route.line.removeFrom(map)
        route.start.removeFrom(map)
        route.end.removeFrom(map)
        routesRef.current.delete(id)
      }
    })

    markersRef.current.forEach((marker, id) => {
      if (!activeIds.has(id)) {
        marker.removeFrom(map)
        markersRef.current.delete(id)
      }
    })
  }, [trucks, selectedTruckId])
}
