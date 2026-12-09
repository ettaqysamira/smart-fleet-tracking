import { Truck } from 'lucide-react'
import { type FabOnClick } from '../types'

export function Fab({ onClick }: { onClick: FabOnClick }) {
  return (
    <button className="fab" onClick={onClick} aria-label="Nouvelle mission" title="Nouvelle mission">
      <Truck size={20} />
    </button>
  )
}
