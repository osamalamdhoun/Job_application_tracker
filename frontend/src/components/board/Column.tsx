import { useDroppable } from '@dnd-kit/core';
import { SortableContext, verticalListSortingStrategy } from '@dnd-kit/sortable';
import type { Application, Status } from '../../features/board/types';
import { statusLabels } from '../../features/board/types';
import { SortableApplicationCard } from './ApplicationCard';
export function Column({ status, items, onOpen, disabled, collapsed, onToggle }: { status: Status; items: Application[]; onOpen: (app: Application) => void; disabled: boolean; collapsed?: boolean; onToggle?: () => void }) {
  const { setNodeRef, isOver }=useDroppable({ id: `column-${status}`, disabled: collapsed });
  return <section className={`board-column ${isOver ? 'board-column--over' : ''}`} ref={setNodeRef} aria-label={`${statusLabels[status]} column`}><div className="column-heading"><div><span className={`column-dot column-dot--${status.toLowerCase()}`} /><h2>{statusLabels[status]}</h2><span className="column-count">{items.length}</span></div>{onToggle && <button className="collapse-button" onClick={onToggle} aria-expanded={!collapsed}>{collapsed ? 'Show' : 'Hide'}</button>}</div>{!collapsed && <SortableContext items={items.map(item=>item.id)} strategy={verticalListSortingStrategy}><div className="column-content">{items.map(item=><SortableApplicationCard key={item.id} application={item} onOpen={onOpen} disabled={disabled} />)}{items.length===0 && <div className="column-empty">No applications here yet</div>}</div></SortableContext>}</section>;
}
