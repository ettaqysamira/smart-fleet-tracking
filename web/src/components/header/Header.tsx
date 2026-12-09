import { Menu } from 'lucide-react'
import { useStore } from '../../store'

export function Header({ companyId }: { companyId?: number }) {
  const toggleSidebar = useStore((state) => state.toggleSidebar)

  return (
    <header className="border-b border-dark/30 bg-dark/20 sticky top-0 z-20">
      <div className="max-w-7xl mx-auto px-4 py-3 flex items-center justify-between">
        <span className="text-xl font-bold text-primary">Smart Fleet</span>
        <div className="hidden md:flex items-center gap-4">
          <span className="text-sm text-muted">{companyId !== undefined ? `Entreprise ${companyId}` : 'Aucune entreprise'}</span>
          <button type="button" className="btn btn--secondary btn-sm" onClick={toggleSidebar}>Réduire la navigation</button>
        </div>
        <button type="button" onClick={toggleSidebar} className="md:hidden btn btn--secondary" aria-label="Menu"><Menu size={18} /></button>
      </div>
    </header>
  )
}
