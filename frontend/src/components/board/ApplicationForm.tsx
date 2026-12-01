import { useState } from 'react';
import type { FormEvent } from 'react';
import { Button, FormField, Input, Modal, Select } from '../ui';
import { statuses, statusLabels } from '../../features/board/types';
import type { Application, Status } from '../../features/board/types';
export type FormValues = { title: string; company: string; status: Status };
export function ApplicationForm({ application, onSave, onClose, saving }: { application?: Application; onSave: (values: FormValues) => Promise<void>; onClose: () => void; saving: boolean }) {
  const [title,setTitle]=useState(application?.title || ''); const [company,setCompany]=useState(application?.company || ''); const [status,setStatus]=useState<Status>(application?.status || 'APPLIED'); const [error,setError]=useState('');
  async function submit(e: FormEvent) { e.preventDefault(); setError(''); try { await onSave({title:title.trim(),company:company.trim(),status}); } catch(err) { setError(err instanceof Error ? err.message : 'Unable to save application'); } }
  return <Modal open title={application ? 'Edit application' : 'Add an application'} onClose={onClose}><form className="application-form" onSubmit={submit}><FormField label="Job title" htmlFor="application-title"><Input id="application-title" required maxLength={255} value={title} onChange={e=>setTitle(e.target.value)} /></FormField><FormField label="Company" htmlFor="application-company"><Input id="application-company" required maxLength={255} value={company} onChange={e=>setCompany(e.target.value)} /></FormField><FormField label="Status" htmlFor="application-status"><Select id="application-status" value={status} onChange={e=>setStatus(e.target.value as Status)}>{statuses.map(s=><option key={s} value={s}>{statusLabels[s]}</option>)}</Select></FormField>{error && <p className="form-error" role="alert">{error}</p>}<div className="dialog-actions"><Button type="button" variant="secondary" onClick={onClose}>Cancel</Button><Button type="submit" disabled={saving}>{saving ? 'Saving...' : 'Save application'}</Button></div></form></Modal>;
}
