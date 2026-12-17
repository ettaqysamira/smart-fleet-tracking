import react from '@vitejs/plugin-react'
import { resolve } from 'node:path'
import { defineConfig, loadEnv, type Plugin } from 'vite'

export default defineConfig(({ mode }) => {
  // Keep demo credentials on the Vite server. They are never exposed as VITE_ values.
  const projectEnv = loadEnv(mode, resolve(process.cwd(), '..'), '')
  const webEnv = loadEnv(mode, process.cwd(), '')
  const gatewayUrl = `http://localhost:${projectEnv.GATEWAY_PORT || '8080'}`
  const companyId = webEnv.VITE_TRACKING_COMPANY_ID || '1'
  let accessToken = ''
  let tokenExpiresAt = 0
  let loginInFlight: Promise<string | null> | null = null

  const getAccessToken = async (): Promise<string | null> => {
    if (accessToken && Date.now() < tokenExpiresAt - 60_000) return accessToken
    if (loginInFlight) return loginInFlight

    loginInFlight = (async () => {
      try {
        if (!projectEnv.AUTH_EMAIL || !projectEnv.AUTH_PASSWORD) return null
        const response = await fetch(`${gatewayUrl}/api/v1/auth/login`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ email: projectEnv.AUTH_EMAIL, password: projectEnv.AUTH_PASSWORD }),
          signal: AbortSignal.timeout(5_000),
        })
        if (!response.ok) return null
        const session = await response.json() as { accessToken?: string }
        accessToken = session.accessToken ?? ''
        // Access tokens last 15 minutes; refresh locally with a safe margin.
        tokenExpiresAt = Date.now() + 8 * 60_000
        return accessToken || null
      } catch {
        accessToken = ''
        tokenExpiresAt = 0
        return null
      } finally {
        loginInFlight = null
      }
    })()
    return loginInFlight
  }

  const attachTrackingAuth = (proxyRequest: { setHeader: (name: string, value: string) => void }) => {
    if (accessToken) proxyRequest.setHeader('Authorization', `Bearer ${accessToken}`)
    proxyRequest.setHeader('X-Company-Id', companyId)
  }

  const localTrackingSession: Plugin = {
    name: 'smartfleet-local-tracking-session',
    apply: 'serve',
    async configureServer(server) {
      // Prime the token before the browser's first REST/WebSocket request.
      await getAccessToken()
      server.middlewares.use((request, response, next) => {
        if (!(request.url ?? '').split('?')[0].startsWith('/__tracking_api/')) return next()
        void getAccessToken().then((token) => {
          if (token) return next()
          response.statusCode = 503
          response.setHeader('Content-Type', 'application/json')
          response.end(JSON.stringify({ detail: 'Connexion Tracking indisponible : vérifie la Gateway et AUTH_EMAIL/AUTH_PASSWORD dans .env.' }))
        })
      })
    },
  }

  return {
    plugins: [react(), localTrackingSession],
    server: {
      proxy: {
        '/__tracking_api': {
          target: gatewayUrl,
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/__tracking_api/, ''),
          configure: (proxy) => {
            proxy.on('proxyReq', (proxyRequest) => attachTrackingAuth(proxyRequest))
          },
        },
        '/__tracking_ws': {
          target: gatewayUrl.replace(/^http/, 'ws'),
          changeOrigin: true,
          ws: true,
          rewrite: (path) => path.replace(/^\/__tracking_ws/, '/ws'),
          configure: (proxy) => {
            proxy.on('proxyReqWs', (proxyRequest) => attachTrackingAuth(proxyRequest))
          },
        },
        '/__routing_osrm': {
          target: 'https://router.project-osrm.org',
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/__routing_osrm/, ''),
        },
        '/__routing_valhalla': {
          target: 'http://localhost:8002',
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/__routing_valhalla/, ''),
        },
        '/__map_tiles': {
          target: 'https://basemaps.cartocdn.com',
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/__map_tiles/, ''),
        },
      },
    },
  }
})
