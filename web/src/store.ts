import { create } from 'zustand'

export type Route = 'dashboard' | 'fleet' | 'missions' | 'settings'

export interface RouteInfo {
  id: string
  name: string
  path: string
  icon: string
  permission: 'admin' | 'driver' | 'viewer'
}

export interface AppState {
  companyId?: number
  routes: RouteInfo[]
  selectedRoute: Route | null
  isLoading: boolean
  error: string | null
  vehicleStatuses: Record<string, string>
  routeColors: Record<string, string>
  sidebarCollapsed: boolean
  setCompanyId: (id: number) => void
  setRoutes: (routes: RouteInfo[]) => void
  setSelectedRoute: (route: Route | null) => void
  setLoading: (loading: boolean) => void
  setError: (error: string | null) => void
  addVehicleStatus: (vehicleId: string, status: string) => void
  removeVehicleStatus: (vehicleId: string) => void
  updateVehicleStatus: (vehicleId: string, status: string) => void
  selectRoute: (route: Route) => void
  deselectRoute: () => void
  openNewMission: () => void
  toggleSidebar: () => void
}

export const useStore = create<AppState>()((set) => ({
  companyId: 1,
  routes: [
    { id: 'route-1', name: 'Route directe', path: '/routes/direct', icon: 'TrendingUp', permission: 'viewer' },
    { id: 'route-2', name: 'Route optimisée', path: '/routes/optimized', icon: 'Map', permission: 'viewer' },
    { id: 'route-3', name: 'Économie carburant', path: '/routes/fuel', icon: 'Droplet', permission: 'viewer' },
    { id: 'route-4', name: 'Sensibilité école', path: '/routes/school', icon: 'Shield', permission: 'admin' },
  ],
  selectedRoute: null,
  isLoading: false,
  error: null,
  vehicleStatuses: {},
  routeColors: { 'route-1': '#4c79d8', 'route-2': '#9074d6', 'route-3': '#28a779', 'route-4': '#ff6b3d' },
  sidebarCollapsed: false,
  setCompanyId: (companyId) => set({ companyId }),
  setRoutes: (routes) => set({ routes }),
  setSelectedRoute: (selectedRoute) => set({ selectedRoute }),
  setLoading: (isLoading) => set({ isLoading }),
  setError: (error) => set({ error }),
  addVehicleStatus: (vehicleId, status) => set((state) => ({ vehicleStatuses: { ...state.vehicleStatuses, [vehicleId]: status } })),
  removeVehicleStatus: (vehicleId) => set((state) => {
    const nextStatuses = { ...state.vehicleStatuses }
    delete nextStatuses[vehicleId]
    return { vehicleStatuses: nextStatuses }
  }),
  updateVehicleStatus: (vehicleId, status) => set((state) => ({ vehicleStatuses: { ...state.vehicleStatuses, [vehicleId]: status } })),
  selectRoute: (selectedRoute) => set({ selectedRoute }),
  deselectRoute: () => set({ selectedRoute: null }),
  openNewMission: () => set({ selectedRoute: 'missions' }),
  toggleSidebar: () => set((state) => ({ sidebarCollapsed: !state.sidebarCollapsed })),
}))
