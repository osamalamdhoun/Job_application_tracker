import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { api } from '../../api/client';
import { Card, Spinner } from '../../components/ui';
import { useAuth } from '../auth/AuthProvider';
import { reminderGroups, usePendingReminders } from './useReminders';
export function UpcomingPage() {
 const {user}=useAuth(); const reminders=usePendingReminders(); const applications=useQuery({queryKey:['applications',user?.id],queryFn:api.applications});
 const apps=new Map((applications.data||[]).map(a=>[a.id,a]));
 return <main className="content-page"><span className="eyebrow">STAY ON TRACK</span><h1>Upcoming</h1><p className="page-intro">Your open reminders, grouped in your local time.</p>{reminders.isLoading?<Spinner label="Loading reminders"/>:reminders.isError?<p role="alert">Could not load reminders. <button onClick={()=>void reminders.refetch()}>Retry</button></p>:!reminders.data?.length?<Card><div className="upcoming-empty"><h2>You're all caught up</h2><p>No open reminders yet. Add one from an application on your <Link to="/">board</Link>.</p></div></Card>:<div className="upcoming-groups">{reminderGroups(reminders.data,new Date()).map(group=><section key={group.title}><div className="upcoming-heading"><h2>{group.title}</h2><span className="column-count">{group.items.length}</span></div>{group.items.length ? <Card><ul className="upcoming-list">{group.items.map(r=><li key={r.id}><div><strong>{r.message}</strong><span>{apps.get(r.applicationId)?.title || 'Application'}{apps.get(r.applicationId)?.company ? ` · ${apps.get(r.applicationId)?.company}` : ''}</span></div><time dateTime={r.dueAt}>{new Date(r.dueAt).toLocaleString()}</time></li>)}</ul></Card>:<p className="muted">No reminders in this group.</p>}</section>)}</div>}</main>;
}
