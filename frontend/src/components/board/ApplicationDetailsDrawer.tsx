import { Button } from '../ui';
import { RemindersPanel } from '../../features/reminders/RemindersPanel';
import type { Application } from '../../features/board/types';
import { statusLabels } from '../../features/board/types';
export function ApplicationDetailsDrawer({ application, onClose, onEdit }: { application: Application; onClose: () => void; onEdit: () => void }) {
  return <div className="drawer-overlay" onMouseDown={e=>{if(e.target===e.currentTarget)onClose();}}><aside className="drawer" role="dialog" aria-modal="true" aria-labelledby="drawer-title"><div className="drawer-top"><span className="eyebrow">APPLICATION DETAILS</span><button onClick={onClose} aria-label="Close details">×</button></div><h2 id="drawer-title">{application.title}</h2><p className="drawer-company">{application.company}</p><dl><dt>Status</dt><dd>{statusLabels[application.status]}</dd><dt>Location</dt><dd>{application.location || 'Not specified'}</dd>{application.jobUrl && <><dt>Job posting</dt><dd><a href={application.jobUrl}>View posting</a></dd></>}{application.notes && <><dt>Notes</dt><dd>{application.notes}</dd></>}</dl><Button onClick={onEdit}>Edit application</Button><RemindersPanel applicationId={application.id} /></aside></div>;
}
