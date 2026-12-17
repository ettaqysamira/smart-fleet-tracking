import { useEffect, useMemo, useRef, useState } from 'react'

export type TrackingConnection = 'connecting' | 'live' | 'offline'

export type LivePosition = {
  deviceId: string
  tripId?: number | null
  lat: number
  lon: number
  speedKmh: number
  heading?: number
  recordedAt: string
  receivedAt: string
  simulated: boolean
  source: string
}

export type TelemetryState = 'live' | 'simulated' | 'stale' | 'offline'
export const POSITION_FRESHNESS_MS = 15_000

export function telemetryState(recordedAt: string | null | undefined, simulated: boolean, now = Date.now()): TelemetryState {
  const timestamp = recordedAt ? Date.parse(recordedAt) : Number.NaN
  const age = now - timestamp
  if (!Number.isFinite(timestamp) || age < -60_000) return 'offline'
  if (age > POSITION_FRESHNESS_MS) return 'stale'
  return simulated ? 'simulated' : 'live'
}

export function telemetryLabel(state: TelemetryState) {
  return state === 'live' ? 'Temps réel' : state === 'simulated' ? 'Simulé' : state === 'stale' ? 'Données anciennes' : 'Hors ligne'
}

export type LiveAlert = {
  id: number | null
  deviceId: string
  type: string
  severity: string
  message: string
  triggeredAt: string
  acknowledged: boolean
  positionId?: number | null
  zoneId?: number | null
}

type TrackingEnv = ImportMetaEnv & {
  VITE_TRACKING_API_URL?: string
  VITE_TRACKING_WS_URL?: string
  VITE_TRACKING_COMPANY_ID?: string
  VITE_TRACKING_TOKEN?: string
}

const env = import.meta.env as TrackingEnv
const TRACKING_POLL_INTERVAL_MS = 2000

function defaultTrackingHost() {
  if (typeof window === 'undefined') return 'localhost'
  return window.location.hostname || 'localhost'
}

function parseStompFrame(frame: string) {
  const clean = frame.replace(/^\n+/, '')
  const separator = clean.indexOf('\n\n')
  const headerBlock = separator >= 0 ? clean.slice(0, separator) : clean
  const body = separator >= 0 ? clean.slice(separator + 2) : ''
  const lines = headerBlock.split('\n')
  const headers: Record<string, string> = {}
  for (const line of lines.slice(1)) {
    const index = line.indexOf(':')
    if (index > 0) headers[line.slice(0, index)] = line.slice(index + 1)
  }
  return { command: lines[0], headers, body }
}

function sendStompFrame(socket: WebSocket, command: string, headers: Record<string, string>) {
  const headerText = Object.entries(headers).map(([key, value]) => `${key}:${value}`).join('\n')
  socket.send(`${command}\n${headerText}\n\n\0`)
}

export function useTrackingFeed(companyId: number, deviceIds: string[] = []) {
  const [positions, setPositions] = useState<Record<string, LivePosition>>({})
  const [alerts, setAlerts] = useState<LiveAlert[]>([])
  const [connection, setConnection] = useState<TrackingConnection>('connecting')
  const [lastReceivedAt, setLastReceivedAt] = useState<string | null>(null)
  const bufferRef = useRef('')

  const config = useMemo(() => {
    const host = defaultTrackingHost()
    const webSocketProtocol = window.location.protocol === 'https:' ? 'wss' : 'ws'
    const webSocketPort = window.location.port ? `:${window.location.port}` : ''
    return {
      apiUrl: env.VITE_TRACKING_API_URL?.trim()
        || (import.meta.env.DEV ? '/__tracking_api' : `http://${host}:8080`),
      wsUrl: env.VITE_TRACKING_WS_URL?.trim()
        || (import.meta.env.DEV
          ? `${webSocketProtocol}://${host}${webSocketPort}/__tracking_ws`
          : `${webSocketProtocol}://${host}:8080/ws`),
      companyId: env.VITE_TRACKING_COMPANY_ID ?? String(companyId),
      token: env.VITE_TRACKING_TOKEN,
    }
  }, [companyId])

  useEffect(() => {
    let disposed = false
    let retryTimer: number | undefined
    let socket: WebSocket | null = null
    bufferRef.current = ''

    const mergePosition = (raw: Partial<LivePosition> & { deviceId?: string; lat?: number; lon?: number }) => {
      if (!raw.deviceId || raw.lat === undefined || raw.lon === undefined || !raw.recordedAt) return
      const latitude = Number(raw.lat)
      const longitude = Number(raw.lon)
      const speedKmh = Number(raw.speedKmh)
      if (!Number.isFinite(latitude) || !Number.isFinite(longitude) || !Number.isFinite(speedKmh)) return
      const recordedAt = String(raw.recordedAt)
      if (!Number.isFinite(Date.parse(recordedAt))) return
      const receivedAt = new Date().toISOString()
      const position: LivePosition = {
        deviceId: raw.deviceId,
        tripId: raw.tripId === undefined || raw.tripId === null ? raw.tripId : Number(raw.tripId),
        lat: latitude,
        lon: longitude,
        speedKmh,
        heading: raw.heading === undefined ? undefined : Number(raw.heading),
        recordedAt,
        receivedAt,
        simulated: Boolean(raw.simulated),
        source: raw.source ?? 'gps',
      }
      setPositions((current) => ({ ...current, [position.deviceId]: position }))
      setLastReceivedAt(position.receivedAt)
    }

    const fetchLatest = async () => {
      // The repository simulator emits SIM-xxx device ids. Real trackers can
      // still appear dynamically through the WebSocket stream below.
      const knownDevices = deviceIds.length > 0
        ? deviceIds
        : Array.from({ length: 12 }, (_, index) => `SIM-${String(index).padStart(3, '0')}`)
      const headers: HeadersInit = { 'X-Company-Id': config.companyId }
      if (config.token) headers.Authorization = `Bearer ${config.token}`
      const results = await Promise.all(knownDevices.map(async (deviceId) => {
        try {
          const response = await fetch(`${config.apiUrl}/api/v1/tracking/devices/${deviceId}/latest`, { headers })
          return response.ok ? await response.json() as LivePosition : null
        } catch {
          return null
        }
      }))
      if (disposed) return
      const livePositions = results.filter((position): position is LivePosition => position !== null)
      livePositions.forEach(mergePosition)
      if (livePositions.length > 0) setConnection('live')
    }

    const mergeAlert = (raw: Partial<LiveAlert> & { deviceId?: string; message?: string }) => {
      if (!raw.deviceId || !raw.message) return
      const alert: LiveAlert = {
        id: raw.id === undefined || raw.id === null ? null : Number(raw.id),
        deviceId: raw.deviceId,
        type: raw.type ?? 'TRACKING',
        severity: raw.severity ?? 'WARNING',
        message: raw.message,
        triggeredAt: raw.triggeredAt ?? new Date().toISOString(),
        acknowledged: Boolean(raw.acknowledged),
        positionId: raw.positionId,
        zoneId: raw.zoneId,
      }
      setAlerts((current) => {
        const sameAlert = alert.id !== null ? (item: LiveAlert) => item.id === alert.id : (item: LiveAlert) => item.deviceId === alert.deviceId && item.message === alert.message
        return [alert, ...current.filter((item) => !sameAlert(item))].slice(0, 40)
      })
    }

    const fetchAlerts = async () => {
      const headers: HeadersInit = { 'X-Company-Id': config.companyId }
      if (config.token) headers.Authorization = `Bearer ${config.token}`
      try {
        const response = await fetch(`${config.apiUrl}/api/v1/tracking/alerts?acknowledged=false`, { headers })
        if (!response.ok || disposed) return
        const data = await response.json() as Array<Partial<LiveAlert> & { deviceId?: string; message?: string }>
        setAlerts(data.filter((item) => item.deviceId && item.message).map((item) => ({
          id: item.id === undefined || item.id === null ? null : Number(item.id),
          deviceId: item.deviceId as string,
          type: item.type ?? 'TRACKING',
          severity: item.severity ?? 'WARNING',
          message: item.message as string,
          triggeredAt: item.triggeredAt ?? new Date().toISOString(),
          acknowledged: Boolean(item.acknowledged),
          positionId: item.positionId,
          zoneId: item.zoneId,
        })).slice(0, 40))
      } catch {
        // Le flux de positions reste utilisable même si l’API d’alertes est temporairement indisponible.
      }
    }

    const connect = () => {
      if (disposed) return
      setConnection('connecting')
      try {
        socket = new WebSocket(config.wsUrl)
        socket.onopen = () => {
          const headers: Record<string, string> = {
            'accept-version': '1.2',
            host: defaultTrackingHost(),
            'X-Company-Id': config.companyId,
          }
          if (config.token) headers.Authorization = `Bearer ${config.token}`
          sendStompFrame(socket as WebSocket, 'CONNECT', headers)
        }
        socket.onmessage = (event) => {
          if (typeof event.data !== 'string') return
          bufferRef.current += event.data
          const frames = bufferRef.current.split('\0')
          bufferRef.current = frames.pop() ?? ''
          for (const frame of frames) {
            if (!frame.trim()) continue
            const parsed = parseStompFrame(frame)
            if (parsed.command === 'CONNECTED') {
              sendStompFrame(socket as WebSocket, 'SUBSCRIBE', { id: 'smart-fleet-positions', destination: `/topic/positions/${config.companyId}`, ack: 'auto' })
              sendStompFrame(socket as WebSocket, 'SUBSCRIBE', { id: 'smart-fleet-alerts', destination: `/topic/alerts/${config.companyId}`, ack: 'auto' })
              setConnection('live')
            } else if (parsed.command === 'MESSAGE') {
              try {
                const payload = JSON.parse(parsed.body) as Partial<LivePosition> & Partial<LiveAlert>
                if (parsed.headers.destination?.includes('/alerts/')) mergeAlert(payload)
                else mergePosition(payload)
              } catch { /* Ignore malformed telemetry frames. */ }
            }
          }
        }
        socket.onerror = () => { if (!disposed) setConnection('offline') }
        socket.onclose = () => {
          if (disposed) return
          setConnection('offline')
          retryTimer = window.setTimeout(connect, 5000)
        }
      } catch {
        setConnection('offline')
        retryTimer = window.setTimeout(connect, 5000)
      }
    }

    const pollTimer = window.setInterval(() => { void fetchLatest(); void fetchAlerts() }, TRACKING_POLL_INTERVAL_MS)
    void fetchLatest()
    void fetchAlerts()
    connect()

    return () => {
      disposed = true
      window.clearInterval(pollTimer)
      if (retryTimer) window.clearTimeout(retryTimer)
      socket?.close()
    }
  }, [config, deviceIds])

  return { positions, alerts, connection, lastReceivedAt }
}

export const OSM_CENTER = { lat: 33.5731, lon: -7.5898 }
export const OSM_ZOOM = 7
export const OSM_TILE_SIZE = 256

export function worldPixel(lat: number, lon: number, zoom = OSM_ZOOM) {
  const scale = 2 ** zoom
  const safeLat = Math.max(-85.05112878, Math.min(85.05112878, lat))
  const x = ((lon + 180) / 360) * scale * OSM_TILE_SIZE
  const sin = Math.sin((safeLat * Math.PI) / 180)
  const y = (0.5 - Math.log((1 + sin) / (1 - sin)) / (4 * Math.PI)) * scale * OSM_TILE_SIZE
  return { x, y }
}

export function osmTileUrl(x: number, y: number, zoom = OSM_ZOOM) {
  const tilesPerAxis = 2 ** zoom
  const wrappedX = ((x % tilesPerAxis) + tilesPerAxis) % tilesPerAxis
  if (y < 0 || y >= tilesPerAxis) return null
  return `https://tile.openstreetmap.org/${zoom}/${wrappedX}/${y}.png`
}
