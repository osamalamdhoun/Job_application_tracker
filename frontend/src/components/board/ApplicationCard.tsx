import { useSortable } from '@dnd-kit/sortable';
import { CSS } from '@dnd-kit/utilities';
import type { Application } from '../../features/board/types';
export function ApplicationCard({ application, onOpen }: { application: Application; onOpen: (application: Application) => void }) {
  return <article className="application-card"><div className="application-card-top"><span className="company-avatar">{application.company.slice(0,1).toUpperCase()}</span><span className="card-company">{application.company}</span></div><button className="card-title" onClick={() => onOpen(application)}>{application.title}</button><div className="card-meta">{application.location || 'Location not specified'}</div></article>;
}
export function SortableApplicationCard({ application, onOpen, disabled }: { application: Application; onOpen: (application: Application) => void; disabled: boolean }) {
  const { attributes, listeners, setNodeRef, transform, transition, isDragging }=useSortable({ id: application.id, disabled });
  return <div ref={setNodeRef} style={{ transform:CSS.Transform.toString(transform), transition, opacity:isDragging ? .35 : 1 }} className="sortable-card"><ApplicationCard application={application} onOpen={onOpen} /><button className="drag-handle" aria-label={`Move ${application.title} at ${application.company}`} {...attributes} {...listeners} disabled={disabled}>⠿</button></div>;
}
