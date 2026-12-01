import { useQuery } from '@tanstack/react-query';
import { api } from '../../api/client';
import { useAuth } from '../auth/AuthProvider';
import type { Reminder } from './types';
export function usePendingReminders() { const {user}=useAuth(); return useQuery({queryKey:['reminders',user?.id],queryFn:async()=> (await api.reminders()).filter(r=>r.status==='PENDING' || r.status==='SENT'),enabled:!!user,refetchInterval:60_000,refetchIntervalInBackground:true}); }
export function reminderGroups(reminders:Reminder[],now:Date) {
  const dayEnd=new Date(now); dayEnd.setHours(24,0,0,0);
  const weekEnd=new Date(dayEnd); const daysUntilMonday=(8-weekEnd.getDay())%7; weekEnd.setDate(weekEnd.getDate()+daysUntilMonday);
  const groups:{title:string;items:Reminder[]}[]=['Overdue','Today','This week','Later'].map(title=>({title,items:[]}));
  for(const reminder of reminders) { const due=new Date(reminder.dueAt).getTime(); const index=due<now.getTime()?0:due<dayEnd.getTime()?1:due<weekEnd.getTime()?2:3; groups[index].items.push(reminder); }
  groups.forEach(group=>group.items.sort((a,b)=>Date.parse(a.dueAt)-Date.parse(b.dueAt))); return groups;
}
export function localDateTime(value:string) { const d=new Date(value); if(Number.isNaN(d.getTime()))return ''; const pad=(n:number)=>String(n).padStart(2,'0'); return `${d.getFullYear()}-${pad(d.getMonth()+1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`; }
