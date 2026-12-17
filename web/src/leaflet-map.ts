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
  driver?: string
  speed: number
  status: string
  tripId?: number | null
  lat: number
  lon: number
  start: LeafletRouteEndpoint
  end: LeafletRouteEndpoint
  stops?: LeafletRouteEndpoint[]
  heading?: number
  simulated: boolean
  source: string
}

type RoutePoint = [number, number]
type RouteLayer = {
  line: L.Polyline
  start: L.Marker
  end: L.Marker
  stops: L.Marker[]
  requestKey: string
  loaded: boolean
}

const MAP_CENTER: L.LatLngExpression = [33.59, -7.61]
// The reference video uses a blue route system. Keep separate shades so the
// fleet remains readable without turning the map into a rainbow of lines.
const ROUTE_COLORS = ['#2563eb', '#1d4ed8', '#3b82f6', '#60a5fa', '#1e40af']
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

function endpointIcon(kind: 'start' | 'end' | 'stop', color: string) {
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
  return [truck.start, ...(truck.stops ?? []), truck.end]
    .flatMap((point) => [point.lat, point.lon])
    .map((value) => value.toFixed(5))
    .join(':')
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

async function fetchRoadRoute(start: LeafletRouteEndpoint, end: LeafletRouteEndpoint, stops: LeafletRouteEndpoint[], signal: AbortSignal): Promise<RoutePoint[]> {
  const host = window.location.hostname || 'localhost'
  const waypoints = [start, ...stops, end]

  try {
    const response = await fetch(`http://${host}:8002/route`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      signal,
      body: JSON.stringify({
        locations: waypoints.map((point) => ({ lat: point.lat, lon: point.lon })),
        costing: 'truck',
        shape_format: 'polyline6',
        costing_options: { truck: { height: 4, width: 2.6, length: 16.5, weight: 40 } },
        directions_options: { units: 'kilometers' },
      }),
    })
    if (!response.ok) throw new Error(`Valhalla HTTP ${response.status}`)
    const data = await response.json() as { trip?: { legs?: Array<{ shape?: string }> } }
    const points = (data.trip?.legs ?? []).reduce<RoutePoint[]>((all, leg) => {
      const legPoints = leg.shape ? decodePolyline(leg.shape, 6) : []
      return all.concat(all.length > 0 ? legPoints.slice(1) : legPoints)
    }, [])
    if (points.length >= 2) return points
  } catch (error) {
    if (signal.aborted) throw error
  }

  const segments = await Promise.all(waypoints.slice(1).map(async (point, index) => {
    const previous = waypoints[index]
    const osrmUrl = `https://router.project-osrm.org/route/v1/driving/${previous.lon},${previous.lat};${point.lon},${point.lat}?overview=full&geometries=geojson`
    const response = await fetch(osrmUrl, { headers: { Accept: 'application/json' }, signal })
    if (!response.ok) throw new Error(`OSRM HTTP ${response.status}`)
    const data = await response.json() as { routes?: Array<{ geometry?: { coordinates?: number[][] } }> }
    return (data.routes?.[0]?.geometry?.coordinates ?? [])
      .filter((coordinate) => coordinate.length >= 2)
      .map((coordinate) => [coordinate[1], coordinate[0]] as RoutePoint)
  }))
  const points = segments.reduce<RoutePoint[]>((all, segment) => all.concat(all.length > 0 ? segment.slice(1) : segment), [])
  if (points.length < 2) throw new Error('Aucun trajet routier reçu')
  return points
}

function removeRoute(map: L.Map, route: RouteLayer | undefined) {
  if (!route) return
  route.line.removeFrom(map)
  route.start.removeFrom(map)
  route.end.removeFrom(map)
  route.stops.forEach((stop) => stop.removeFrom(map))
}

function popupHtml(truck: LeafletFleetTruck) {
  const status = escapeHtml(truck.status)
  const source = truck.simulated ? 'Position simulée par le backend' : `Source : ${escapeHtml(truck.source)}`
  const speed = truck.speed > 0 ? `${Math.round(truck.speed)} km/h` : 'À l’arrêt'
  const trip = truck.tripId ? ` · Trajet #${truck.tripId}` : ''
  const stops = truck.stops?.length ? ` · ${truck.stops.length} arrêt${truck.stops.length > 1 ? 's' : ''}` : ''
  return `<div class="fleet-popup"><strong>${escapeHtml(truck.name)}</strong><span>${escapeHtml(truck.id)} · ${speed}</span><small>${truck.lat.toFixed(5)}, ${truck.lon.toFixed(5)}</small><em>${status} · ${source}${trip}${stops}</em></div>`
}

function selectedLabelHtml(truck: LeafletFleetTruck) {
  const person = truck.driver ? ` · ${truck.driver}` : ''
  return `<strong>${escapeHtml(truck.id)}</strong><span>${escapeHtml(truck.name)}${escapeHtml(person)}</span>`
}

type MapRecenterTarget = { center: L.LatLngExpression; zoom: number; label: string }

function addRecenterControl(map: L.Map, getTarget: () => MapRecenterTarget) {
  const control = new L.Control({ position: 'topright' })
  control.onAdd = () => {
    const button = L.DomUtil.create('button', 'leaflet-recenter-control')
    button.type = 'button'
    button.title = getTarget().label
    button.setAttribute('aria-label', getTarget().label)
    button.textContent = '⌾'
    L.DomEvent.disableClickPropagation(button)
    L.DomEvent.on(button, 'click', () => {
      const { center, zoom } = getTarget()
      map.setView(center, zoom, { animate: true })
    })
    return button
  }
  control.addTo(map)
}

function addMapTools(
  map: L.Map,
  element: HTMLElement,
  getTarget: () => MapRecenterTarget,
  getFleetBounds: () => L.LatLngBounds | null,
) {
  const control = new L.Control({ position: 'topright' })
  control.onAdd = () => {
    const wrapper = L.DomUtil.create('div', 'leaflet-map-tools')
    const routesButton = L.DomUtil.create('button', 'leaflet-route-mode', wrapper)
    routesButton.type = 'button'
    routesButton.textContent = 'Tous les trajets'
    routesButton.title = 'Afficher tous les trajets'
    routesButton.setAttribute('aria-label', 'Afficher tous les trajets')
    const fullscreenButton = L.DomUtil.create('button', 'leaflet-fullscreen-control', wrapper)
    fullscreenButton.type = 'button'
    fullscreenButton.textContent = '⛶'
    fullscreenButton.title = 'Agrandir la carte'
    fullscreenButton.setAttribute('aria-label', 'Agrandir la carte')
    L.DomEvent.disableClickPropagation(wrapper)
    L.DomEvent.on(routesButton, 'click', () => {
      const bounds = getFleetBounds()
      if (bounds?.isValid()) map.fitBounds(bounds, { padding: [24, 24], maxZoom: 13, animate: true })
    })
    L.DomEvent.on(fullscreenButton, 'click', () => {
      const fullscreen = element.classList.toggle('fleet-map--fullscreen')
      fullscreenButton.textContent = fullscreen ? '×' : '⛶'
      fullscreenButton.title = fullscreen ? 'Réduire la carte' : 'Agrandir la carte'
      fullscreenButton.setAttribute('aria-label', fullscreen ? 'Réduire la carte' : 'Agrandir la carte')
      window.setTimeout(() => {
        map.invalidateSize()
        const target = getTarget()
        if (fullscreen) map.setView(target.center, Math.max(target.zoom, 13), { animate: true })
      }, 80)
    })
    return wrapper
  }
  control.addTo(map)
}

function addMapLocationControl(map: L.Map) {
  const control = new L.Control({ position: 'topleft' })
  control.onAdd = () => {
    const chip = L.DomUtil.create('div', 'leaflet-location-chip')
    chip.textContent = 'Casablanca, Maroc'
    chip.setAttribute('aria-label', 'Zone actuellement affichée : Casablanca, Maroc')
    L.DomEvent.disableClickPropagation(chip)
    return chip
  }
  control.addTo(map)
}

function animateMarker(marker: L.Marker, target: L.LatLngExpression, duration = 900) {
  const start = marker.getLatLng()
  const end = L.latLng(target)
  const distance = start.distanceTo(end)
  if (distance < 0.5) {
    marker.setLatLng(end)
    return 0
  }
  const startedAt = performance.now()
  const tick = (now: number) => {
    const progress = Math.min(1, (now - startedAt) / duration)
    const eased = progress < 0.5 ? 2 * progress * progress : 1 - ((-2 * progress + 2) ** 2) / 2
    marker.setLatLng([
      start.lat + (end.lat - start.lat) * eased,
      start.lng + (end.lng - start.lng) * eased,
    ])
    if (progress < 1) return window.requestAnimationFrame(tick)
    return 0
  }
  return window.requestAnimationFrame(tick)
}

export function useLeafletFleetMap(
  trucks: LeafletFleetTruck[],
  selectedTruckId: string,
  onSelect: (truckId: string) => void,
  containerSelector = '.map-canvas',
  focusSelectedTruck = false,
) {
  const mapRef = useRef<L.Map | null>(null)
  const markersRef = useRef(new Map<string, L.Marker>())
  const routesRef = useRef(new Map<string, RouteLayer>())
  const routeRequestsRef = useRef(new Map<string, AbortController>())
  const markerAnimationsRef = useRef(new Map<string, number>())
  const onSelectRef = useRef(onSelect)
  const focusedViewKeyRef = useRef<string | null>(null)
  const previousSelectedIdRef = useRef<string | null>(null)
  const recenterTargetRef = useRef<MapRecenterTarget>({ center: MAP_CENTER, zoom: 11, label: 'Centrer la flotte' })
  const truckToFocus = focusSelectedTruck ? trucks.find((truck) => truck.id === selectedTruckId) : undefined

  useEffect(() => {
    onSelectRef.current = onSelect
  }, [onSelect])

  useEffect(() => {
    recenterTargetRef.current = truckToFocus
      ? { center: [truckToFocus.lat, truckToFocus.lon], zoom: 14, label: `Centrer ${truckToFocus.id}` }
      : { center: MAP_CENTER, zoom: 11, label: 'Centrer la flotte' }
  }, [truckToFocus])

  useEffect(() => {
    const element = document.querySelector<HTMLElement>(containerSelector)
    if (!element || mapRef.current) return

    const map = L.map(element, {
      center: recenterTargetRef.current.center,
      zoom: recenterTargetRef.current.zoom,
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

    addRecenterControl(map, () => recenterTargetRef.current)
    addMapLocationControl(map)
    addMapTools(map, element, () => recenterTargetRef.current, () => {
      const bounds = L.latLngBounds([])
      routesRef.current.forEach((route) => {
        if (route.loaded) bounds.extend(route.line.getBounds())
        bounds.extend(route.start.getLatLng())
        bounds.extend(route.end.getLatLng())
        route.stops.forEach((stop) => bounds.extend(stop.getLatLng()))
      })
      markersRef.current.forEach((marker) => bounds.extend(marker.getLatLng()))
      return bounds.isValid() ? bounds : null
    })
    mapRef.current = map
    window.setTimeout(() => map.invalidateSize(), 0)

    return () => {
      routeRequestsRef.current.forEach((controller) => controller.abort())
      routeRequestsRef.current.clear()
      markerAnimationsRef.current.forEach((animation) => window.cancelAnimationFrame(animation))
      markerAnimationsRef.current.clear()
      routesRef.current.forEach((route) => removeRoute(map, route))
      routesRef.current.clear()
      markersRef.current.forEach((marker) => marker.removeFrom(map))
      markersRef.current.clear()
      focusedViewKeyRef.current = null
      map.remove()
      mapRef.current = null
    }
  }, [containerSelector])

  useEffect(() => {
    const map = mapRef.current
    if (!map) return
    if (!focusSelectedTruck) focusedViewKeyRef.current = null

    const activeIds = new Set(trucks.map((truck) => truck.id))
    trucks.forEach((truck) => {
      const color = routeColor(truck.id)
      const key = routeKey(truck)
      let route = routesRef.current.get(truck.id)

      if (!route || route.requestKey !== key) {
        routeRequestsRef.current.get(truck.id)?.abort()
        removeRoute(map, route)

        const line = L.polyline([], {
          color,
          weight: truck.id === selectedTruckId ? 5 : 3,
          opacity: 0,
          lineCap: 'round',
          lineJoin: 'round',
          className: 'fleet-real-route',
        }).addTo(map)
        const start = L.marker([truck.start.lat, truck.start.lon], { icon: endpointIcon('start', color), zIndexOffset: 200 })
          .addTo(map)
          .bindTooltip(`Départ · ${escapeHtml(truck.start.label)}`, { direction: 'top', offset: [0, -9] })
        const end = L.marker([truck.end.lat, truck.end.lon], { icon: endpointIcon('end', color), zIndexOffset: 200 })
          .addTo(map)
          .bindTooltip(`Arrivée · ${escapeHtml(truck.end.label)}`, { direction: 'top', offset: [0, -9] })
        const stops = (truck.stops ?? []).map((stop, index) => L.marker([stop.lat, stop.lon], { icon: endpointIcon('stop', color), zIndexOffset: 180 })
          .addTo(map)
          .bindTooltip(`Point d'arrêt ${index + 1} · ${escapeHtml(stop.label)}`, { direction: 'top', offset: [0, -9] }))
        route = { line, start, end, stops, requestKey: key, loaded: false }
        routesRef.current.set(truck.id, route)

        const controller = new AbortController()
        routeRequestsRef.current.set(truck.id, controller)
        const currentRoute = route
        fetchRoadRoute(truck.start, truck.end, truck.stops ?? [], controller.signal)
          .then((points) => {
            if (routesRef.current.get(truck.id) !== currentRoute) return
            currentRoute.line.setLatLngs(points).setStyle({
              color,
              weight: truck.id === selectedTruckId ? 5 : 3,
              opacity: truck.id === selectedTruckId ? 0.95 : 0.68,
            })
            currentRoute.loaded = true
          })
          .catch(() => {
            if (routesRef.current.get(truck.id) !== currentRoute || controller.signal.aborted) return
            currentRoute.line.setStyle({ opacity: 0 })
            currentRoute.start.setTooltipContent(`Départ · ${escapeHtml(truck.start.label)} · Routage indisponible`)
            currentRoute.end.setTooltipContent(`Arrivée · ${escapeHtml(truck.end.label)} · Routage indisponible`)
          })
          .finally(() => {
            if (routeRequestsRef.current.get(truck.id) === controller) routeRequestsRef.current.delete(truck.id)
          })
      } else {
        route.start.setLatLng([truck.start.lat, truck.start.lon])
        route.end.setLatLng([truck.end.lat, truck.end.lon])
        route?.stops.forEach((marker, index) => {
          const stop = truck.stops?.[index]
          if (stop) marker.setLatLng([stop.lat, stop.lon])
        })
      }

      if (route.loaded) {
        route.line.setStyle({
          color,
          weight: truck.id === selectedTruckId ? 5 : 3,
          opacity: truck.id === selectedTruckId ? 0.95 : 0.68,
        })
      }

      const existing = markersRef.current.get(truck.id)
      if (existing) {
        const previousAnimation = markerAnimationsRef.current.get(truck.id)
        if (previousAnimation) window.cancelAnimationFrame(previousAnimation)
        const animation = animateMarker(existing, [truck.lat, truck.lon])
        if (animation) markerAnimationsRef.current.set(truck.id, animation)
        existing.setIcon(markerIcon(truck, truck.id === selectedTruckId))
        existing.setPopupContent(popupHtml(truck))
        if (truck.id === selectedTruckId) existing.setTooltipContent(selectedLabelHtml(truck))
        return
      }

      const marker = L.marker([truck.lat, truck.lon], {
        icon: markerIcon(truck, truck.id === selectedTruckId),
        title: `${truck.name} — ${truck.speed} km/h`,
        zIndexOffset: 500,
      })
        .addTo(map)
        .bindPopup(popupHtml(truck), { closeButton: true, className: 'fleet-leaflet-popup' })

      marker.bindTooltip(selectedLabelHtml(truck), {
        direction: 'top',
        offset: [0, -18],
        className: 'fleet-selected-label',
        permanent: truck.id === selectedTruckId,
        opacity: truck.id === selectedTruckId ? 1 : 0,
      })
      marker.on('click', () => onSelectRef.current(truck.id))
      markersRef.current.set(truck.id, marker)
    })

    routesRef.current.forEach((route, id) => {
      if (!activeIds.has(id)) {
        routeRequestsRef.current.get(id)?.abort()
        routeRequestsRef.current.delete(id)
        removeRoute(map, route)
        routesRef.current.delete(id)
      }
    })
    markersRef.current.forEach((marker, id) => {
      if (!activeIds.has(id)) {
        const animation = markerAnimationsRef.current.get(id)
        if (animation) window.cancelAnimationFrame(animation)
        markerAnimationsRef.current.delete(id)
        marker.removeFrom(map)
        markersRef.current.delete(id)
      }
    })

    const selectedTruck = trucks.find((truck) => truck.id === selectedTruckId)
    if (selectedTruck && previousSelectedIdRef.current && previousSelectedIdRef.current !== selectedTruckId && !focusSelectedTruck) {
      map.flyTo([selectedTruck.lat, selectedTruck.lon], 15, { animate: true, duration: 1.15 })
    }
    if (selectedTruck && previousSelectedIdRef.current !== selectedTruckId) {
      markersRef.current.forEach((marker, id) => {
        const selected = id === selectedTruckId
        marker.setTooltipContent(selectedLabelHtml(trucks.find((truck) => truck.id === id) ?? selectedTruck))
        if (selected) marker.openTooltip()
        else marker.closeTooltip()
      })
      previousSelectedIdRef.current = selectedTruckId
    }

    if (focusSelectedTruck) {
      const focusedTruck = trucks.find((truck) => truck.id === selectedTruckId)
      if (focusedTruck) {
        const key = `${containerSelector}:${selectedTruckId}:${routeKey(focusedTruck)}`
        const isNewFocus = focusedViewKeyRef.current !== key
        if (isNewFocus) {
          const bounds = L.latLngBounds([
            [focusedTruck.start.lat, focusedTruck.start.lon],
            [focusedTruck.lat, focusedTruck.lon],
            [focusedTruck.end.lat, focusedTruck.end.lon],
          ])
          window.requestAnimationFrame(() => {
            if (mapRef.current !== map) return
            map.invalidateSize()
            map.fitBounds(bounds, { padding: [26, 26], maxZoom: 15, animate: false })
          })
          focusedViewKeyRef.current = key
        } else if (map.getZoom() >= 14) {
          // In the focused view the camera follows the selected truck instead
          // of leaving it behind while the live position changes.
          map.panTo([focusedTruck.lat, focusedTruck.lon], { animate: true, duration: 0.65 })
        }
      }
    }
  }, [containerSelector, focusSelectedTruck, trucks, selectedTruckId])
}
