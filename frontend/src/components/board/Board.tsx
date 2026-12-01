import { DndContext, DragOverlay, KeyboardSensor, PointerSensor, TouchSensor, closestCorners, pointerWithin, useSensor, useSensors } from '@dnd-kit/core';
import type { CollisionDetection, DragEndEvent, DragStartEvent } from '@dnd-kit/core';
import { sortableKeyboardCoordinates } from '@dnd-kit/sortable';
import { useState } from 'react';
import type { Application, Status } from '../../features/board/types';
import { statuses } from '../../features/board/types';
import { ApplicationCard } from './ApplicationCard';
import { Column } from './Column';
// Prefer a card over its containing column so dropping on a card preserves
// the intended insertion position. Empty column space remains a drop target.
const collision: CollisionDetection = args => {
  const hits=pointerWithin(args);
  if (!hits.length) return closestCorners(args);
  const cards=hits.filter(hit=>!String(hit.id).startsWith('column-'));
  return cards.length ? cards : hits;
};
export function Board({ applications, onMove, onOpen, disabled=false }: { applications: Application[]; onMove: (id: string, status: Status, position: number) => void; onOpen: (item: Application) => void; disabled?: boolean }) {
  const [active,setActive]=useState<string | null>(null); const [collapsed,setCollapsed]=useState(true);
  const sensors=useSensors(useSensor(PointerSensor,{activationConstraint:{distance:6}}),useSensor(TouchSensor,{activationConstraint:{delay:150,tolerance:8}}),useSensor(KeyboardSensor,{coordinateGetter:sortableKeyboardCoordinates}));
  const ordered=(status: Status) => applications.filter(a=>a.status===status).sort((a,b)=>a.position-b.position || a.id.localeCompare(b.id));
  function end(event: DragEndEvent) { setActive(null); if (!event.over || event.over.id===event.active.id) return; const item=applications.find(a=>a.id===String(event.active.id)); if(!item) return; const target=applications.find(a=>a.id===String(event.over!.id)); const status=target?.status ?? (String(event.over.id).startsWith('column-') ? String(event.over.id).slice(7) as Status : null); if(!status || !statuses.includes(status)) return; const list=ordered(status).filter(a=>a.id!==item.id); let index=target ? list.findIndex(a=>a.id===target.id) : list.length; if(index<0) index=list.length; if(target && item.status===status && item.position<target.position) index++; onMove(item.id,status,index); }
  return <DndContext sensors={sensors} collisionDetection={collision} onDragStart={(event: DragStartEvent)=>setActive(String(event.active.id))} onDragCancel={()=>setActive(null)} onDragEnd={end}><div className="board-grid">{statuses.map(status=><Column key={status} status={status} items={ordered(status)} onOpen={onOpen} disabled={disabled} collapsed={status==='REJECTED' && collapsed} onToggle={status==='REJECTED' ? ()=>setCollapsed(value=>!value):undefined} />)}</div><DragOverlay>{active && applications.find(a=>a.id===active) ? <ApplicationCard application={applications.find(a=>a.id===active)!} onOpen={()=>{}} /> : null}</DragOverlay></DndContext>;
}
