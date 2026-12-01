import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { api, ApiError } from '../../api/client';
import { Button, Input, Select, Toast } from '../../components/ui';
import { Board } from '../../components/board/Board';
import { ApplicationForm } from '../../components/board/ApplicationForm';
import type { FormValues } from '../../components/board/ApplicationForm';
import { ApplicationDetailsDrawer } from '../../components/board/ApplicationDetailsDrawer';
import { useAuth } from '../auth/AuthProvider';
import { PasteEmailModal } from '../reminders/PasteEmailModal';
import { reorder } from './reorder';
import { statusLabels, statuses } from './types';
import type { Application, Status } from './types';

export function Dashboard() {
  const { user }=useAuth(); const client=useQueryClient(); const key=['applications',user?.id];
  const applications=useQuery({queryKey:key,queryFn:api.applications});
  const [search,setSearch]=useState(''); const [filter,setFilter]=useState('ALL'); const [selected,setSelected]=useState<Application | null>(null);
  const [pasteOpen,setPasteOpen]=useState(false); const [editing,setEditing]=useState<Application | null>(null); const [formOpen,setFormOpen]=useState(false); const [saving,setSaving]=useState(false); const [toast,setToast]=useState('');
  const move=useMutation({
    mutationFn: ({id,status,position,version}: {id:string;status:Status;position:number;version:number})=>api.move(id,{status,position,version}),
    onMutate: async ({id,status,position})=>{ await client.cancelQueries({queryKey:key}); const previous=client.getQueryData<Application[]>(key); client.setQueryData<Application[]>(key,old=>reorder(old || [],id,status,position)); return {previous}; },
    onError: (error,_variables,context)=>{ if(context?.previous) client.setQueryData(key,context.previous); setToast(error instanceof ApiError && error.status===409 ? 'This board changed elsewhere. Refreshing the latest version.' : 'Could not move this application. Please try again.'); },
    onSettled: ()=>client.invalidateQueries({queryKey:key}),
  });
  const items=applications.data || [];
  const visible=items.filter(a => (filter==='ALL' || a.status===filter) && `${a.title} ${a.company}`.toLowerCase().includes(search.trim().toLowerCase()));
  async function save(values: FormValues) { setSaving(true); try {
    const company=await api.company(values.company);
    const position=editing && editing.status===values.status ? editing.position : items.filter(a=>a.status===values.status).length;
    const input={companyId:company.id,title:values.title,status:values.status,position};
    if(editing) await api.updateApplication(editing.id,input); else await api.createApplication(input);
    await client.invalidateQueries({queryKey:key}); setFormOpen(false); setEditing(null); setSelected(null); setToast(editing ? 'Application updated.' : 'Application added.');
  } finally { setSaving(false); } }
  function onMove(id: string,status: Status,position: number) { const item=items.find(a=>a.id===id); if(!item || move.isPending || (item.status===status && item.position===position)) return; move.mutate({id,status,position,version:item.version}); }
  return <main className="board-page"><div className="board-page-heading"><div><span className="eyebrow">YOUR WORKSPACE</span><h1>Application board</h1><p>Keep every opportunity moving forward.</p></div><div className="heading-actions"><Button variant="secondary" onClick={()=>setPasteOpen(true)}>Paste email</Button><Button onClick={()=>{setEditing(null);setFormOpen(true);}}>+ Add application</Button></div></div>
    <div className="board-toolbar"><label className="search-box"><span className="sr-only">Search applications</span><Input type="search" placeholder="Search by role or company" value={search} onChange={e=>setSearch(e.target.value)} /></label><label><span className="sr-only">Filter by status</span><Select value={filter} onChange={e=>setFilter(e.target.value)}><option value="ALL">All statuses</option>{statuses.map(status=><option key={status} value={status}>{statusLabels[status]}</option>)}</Select></label><span className="board-total">{visible.length} {visible.length===1?'application':'applications'}</span></div>
    {(search || filter!=='ALL') && <p className="filter-hint">Clear filters to move applications.</p>}
    {applications.isLoading ? <div className="board-skeleton" role="status" aria-label="Loading board">{[1,2,3,4].map(i=><div key={i} />)}</div> : applications.isError ? <div className="board-error" role="alert">Could not load your applications. <Button variant="secondary" onClick={()=>void applications.refetch()}>Try again</Button></div> : <Board applications={visible} onOpen={setSelected} onMove={onMove} disabled={move.isPending || !!search || filter!=='ALL'} />}
    {pasteOpen && <PasteEmailModal applications={items} onClose={()=>setPasteOpen(false)} />}
    {formOpen && <ApplicationForm application={editing || undefined} saving={saving} onSave={save} onClose={()=>{setFormOpen(false);setEditing(null);}} />}
    {selected && <ApplicationDetailsDrawer application={selected} onClose={()=>setSelected(null)} onEdit={()=>{setEditing(selected);setSelected(null);setFormOpen(true);}} />}
    {toast && <Toast message={toast} onClose={()=>setToast('')} />}
  </main>;
}
