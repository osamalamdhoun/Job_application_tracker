import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import type { FormEvent } from 'react';
import { api } from '../../api/client';
import { Button, FormField, Input, Select, Spinner } from '../../components/ui';
import type { Reminder, ReminderType } from './types';
import { useAuth } from '../auth/AuthProvider';
export function RemindersPanel({applicationId}:{applicationId:string}) {
 const {user}=useAuth(); const client=useQueryClient(); const key=['application-reminders',user?.id,applicationId];
 const query=useQuery({queryKey:key,queryFn:()=>api.applicationReminders(applicationId)});
 const [message,setMessage]=useState(''); const [due,setDue]=useState(''); const [type,setType]=useState<ReminderType>('CUSTOM'); const [error,setError]=useState('');
 const refresh=async()=>{await Promise.all([client.invalidateQueries({queryKey:key}),client.invalidateQueries({queryKey:['reminders',user?.id]})]);};
 const action=useMutation({mutationFn:async(fn:()=>Promise<unknown>)=>fn(),onSuccess:refresh,onError:e=>setError(e instanceof Error?e.message:'Unable to update reminder')});
 async function add(e:FormEvent) { e.preventDefault();setError(''); const date=new Date(due); if(Number.isNaN(date.getTime())) {setError('Choose a valid date and time.');return;} try {await action.mutateAsync(()=>api.createReminder(applicationId,{dueAt:date.toISOString(),message:message.trim(),type}));setMessage('');setDue('');} catch { /* mutation reports the error */ } }
 function done(r:Reminder) { setError('');action.mutate(()=>api.updateReminder(applicationId,r.id,{dueAt:r.dueAt,message:r.message,type:r.type,status:'DONE'})); }
 function remove(r:Reminder) { setError('');action.mutate(()=>api.deleteReminder(applicationId,r.id)); }
 return <section className="reminder-panel" aria-label="Application reminders"><h3>Reminders</h3>{query.isLoading?<Spinner label="Loading reminders"/>:query.isError?<p role="alert">Could not load reminders. <button onClick={()=>void query.refetch()}>Retry</button></p>:query.data?.length ? <ul className="reminder-list">{query.data.map(r=><li key={r.id}><div><strong>{r.message}</strong><small>{new Date(r.dueAt).toLocaleString()} · {r.status.toLowerCase()}</small></div><div className="reminder-actions">{(r.status==='PENDING' || r.status==='SENT') && <Button variant="secondary" disabled={action.isPending} onClick={()=>done(r)}>Done</Button>}<Button variant="ghost" disabled={action.isPending} aria-label={`Delete ${r.message}`} onClick={()=>remove(r)}>Delete</Button></div></li>)}</ul>:<p className="muted">No reminders yet.</p>}
 <form onSubmit={add} className="reminder-form"><FormField label="Reminder" htmlFor="reminder-message"><Input id="reminder-message" required maxLength={1000} value={message} onChange={e=>setMessage(e.target.value)} placeholder="What needs a follow-up?"/></FormField><FormField label="Date and time" htmlFor="reminder-due"><Input id="reminder-due" type="datetime-local" required value={due} onChange={e=>setDue(e.target.value)}/></FormField><FormField label="Reminder type" htmlFor="reminder-type"><Select id="reminder-type" value={type} onChange={e=>setType(e.target.value as ReminderType)}><option value="CUSTOM">Custom</option><option value="FOLLOW_UP">Follow up</option><option value="INTERVIEW">Interview</option></Select></FormField>{error && <p role="alert" className="form-error">{error}</p>}<Button type="submit" disabled={action.isPending}>Add reminder</Button></form></section>;
}
