import type { Application, Status } from './types';
/** Returns a new board with contiguous positions in both affected columns. */
export function reorder(items: Application[], id: string, status: Status, position: number): Application[] {
  const moving=items.find(item => item.id===id); if (!moving) return items;
  const sort=(a: Application,b: Application) => a.position-b.position || a.id.localeCompare(b.id);
  const source=items.filter(item => item.status===moving.status && item.id!==id).sort(sort);
  const target=status===moving.status ? source : items.filter(item => item.status===status && item.id!==id).sort(sort);
  target.splice(Math.max(0,Math.min(position,target.length)),0,{...moving,status});
  const changed=new Map<string,Application>();
  source.forEach((item,index) => changed.set(item.id,{...item,position:index}));
  target.forEach((item,index) => changed.set(item.id,{...item,status,position:index}));
  return items.map(item => changed.get(item.id) || item);
}
