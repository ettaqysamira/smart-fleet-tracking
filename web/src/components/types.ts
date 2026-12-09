export type FabOnClick = () => void

export type EmptyStateProps = {
  iconName: 'truck' | 'alert-circle' | 'route'
  title: string
  description: string
}

export type RouteCardData = {
  name: string
  origin?: string
  destination?: string
  distance?: number
  duration?: number
  cost?: number
  score?: number
}

export type RouteCardProps = {
  route: RouteCardData
  onSelect?: (route: RouteCardData) => void
}
