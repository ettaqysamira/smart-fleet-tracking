import { useEffect, useMemo, useRef, useState } from 'react'

export type TrackingConnection = 'connecting' | 'live' | 'offline'

export type LivePosition = {
  deviceId: string
  lat: number
  lon: number
  speedKmh: number
  heading?: number
  recordedAt: string
  simulated: boolean
  source: string
}

type TrackingEnv = ImportMetaEnv & {
  VITE_TRACKING_API_URL?: string
  VITE_TRACKING_WS_URL?: string
  VITE_TRACKING_COMPANY_ID?: string
  VITE_TRACKING_TOKEN?: string
}

const env = import.meta.env as TrackingEnv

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

export function useTrackingFeed(companyId: number) {
  const [positions, setPositions] = useState<Record<string, LivePosition>>({})
  const [connection, setConnection] = useState<TrackingConnection>('connecting')
  const [lastReceivedAt, setLastReceivedAt] = useState<string | null>(null)
  const bufferRef = useRef('')

  const config = useMemo(() => {
    const host = defaultTrackingHost()
    return {
      apiUrl: env.VITE_TRACKING_API_URL ?? `http://${host}:8083`,
      wsUrl: env.VITE_TRACKING_WS_URL ?? `ws://${host}:8083/ws`,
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
      if (!raw.deviceId || raw.lat === undefined || raw.lon === undefined) return
      const position: LivePosition = {
        deviceId: raw.deviceId,
        lat: Number(raw.lat),
        lon: Number(raw.lon),
        speedKmh: Number(raw.speedKmh ?? 0),
        heading: raw.heading === undefined ? undefined : Number(raw.heading),
        recordedAt: raw.recordedAt ?? new Date().toISOString(),
        simulated: Boolean(raw.simulated),
        source: raw.source ?? 'gps',
      }
      setPositions((current) => ({ ...current, [position.deviceId]: position }))
      setLastReceivedAt(position.recordedAt)
    }

    const fetchLatest = async () => {
      // The repository simulator emits SIM-xxx device ids. Real trackers can
      // still appear dynamically through the WebSocket stream below.
      const knownDevices = ['SIM-000', 'SIM-001', 'SIM-002', 'SIM-003', 'SIM-004']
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
      results.filter((position): position is LivePosition => position !== null).forEach(mergePosition)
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
              setConnection('live')
            } else if (parsed.command === 'MESSAGE') {
              try { mergePosition(JSON.parse(parsed.body) as LivePosition) } catch { /* Ignore malformed telemetry frames. */ }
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

    void fetchLatest()
    connect()

    return () => {
      disposed = true
      if (retryTimer) window.clearTimeout(retryTimer)
      socket?.close()
    }
  }, [config])

  return { positions, connection, lastReceivedAt }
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
