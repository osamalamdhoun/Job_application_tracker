import { afterEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import { setTokens } from '../../api/client';
import { RemindersPanel } from './RemindersPanel';
import { UpcomingPage } from './UpcomingPage';
import { SettingsPage } from './SettingsPage';
import { PasteEmailModal } from './PasteEmailModal';
vi.mock('../auth/AuthProvider',()=>({useAuth:()=>({user:{id:'owner'}})}));
const base='http://localhost:8080';
const app={id:'app1',companyId:'co',company:'Acme',title:'Engineer',status:'APPLIED' as const,position:0,version:0};
function mount(node:React.ReactNode) { setTokens({accessToken:'access',refreshToken:'refresh',tokenType:'Bearer',expiresIn:900}); const client=new QueryClient({defaultOptions:{queries:{retry:false},mutations:{retry:false}}}); return render(<QueryClientProvider client={client}><MemoryRouter>{node}</MemoryRouter></QueryClientProvider>); }
afterEach(()=>setTokens(null));
describe('reminders and calendar',()=>{
 it('adds, completes and deletes a reminder',async()=>{
   let rows:any[]=[];
   server.use(http.get(`${base}/api/applications/app1/reminders`,()=>HttpResponse.json(rows)),http.post(`${base}/api/applications/app1/reminders`,async({request})=>{const body=await request.json() as Record<string,unknown>; rows=[{id:'r1',applicationId:'app1',status:'PENDING',sentAt:null,...body}];return HttpResponse.json(rows[0],{status:201});}),http.put(`${base}/api/applications/app1/reminders/r1`,async({request})=>{const body=await request.json() as Record<string,unknown>;rows=[{...rows[0],...body}];return HttpResponse.json(rows[0]);}),http.delete(`${base}/api/applications/app1/reminders/r1`,()=>{rows=[];return new HttpResponse(null,{status:204});}));
   mount(<RemindersPanel applicationId="app1"/>);const user=userEvent.setup();await screen.findByText('No reminders yet.');await user.type(screen.getByLabelText('Reminder'),'Call recruiter');await user.type(screen.getByLabelText('Date and time'),'2099-05-12T14:30');await user.click(screen.getByRole('button',{name:'Add reminder'}));
   expect(await screen.findByText('Call recruiter')).toBeInTheDocument();await user.click(screen.getByRole('button',{name:'Done'}));await waitFor(()=>expect(rows[0].status).toBe('DONE'));await user.click(screen.getByRole('button',{name:'Delete Call recruiter'}));expect(await screen.findByText('No reminders yet.')).toBeInTheDocument();
 });
 it('allows a sent reminder to be marked done',async()=>{
   let rows=[{id:'sent',applicationId:'app1',status:'SENT',sentAt:'2026-01-02T00:00:00Z',dueAt:'2026-01-01T00:00:00Z',message:'Sent reminder',type:'CUSTOM'}];
   server.use(http.get(`${base}/api/applications/app1/reminders`,()=>HttpResponse.json(rows)),http.put(`${base}/api/applications/app1/reminders/sent`,async({request})=>{const body=await request.json() as {status:string};rows=[{...rows[0],status:body.status}];return HttpResponse.json(rows[0]);}));
   mount(<RemindersPanel applicationId="app1"/>);await screen.findByText('Sent reminder');await userEvent.click(screen.getByRole('button',{name:'Done'}));await waitFor(()=>expect(rows[0].status).toBe('DONE'));
 });
 it('groups open reminders and shows application names',async()=>{
   const now=Date.now();const reminders=[{id:'past',applicationId:'app1',dueAt:new Date(now-86400000).toISOString(),message:'Past due',type:'CUSTOM',status:'SENT',sentAt:null},{id:'later',applicationId:'app1',dueAt:new Date(now+86400000*20).toISOString(),message:'Later task',type:'CUSTOM',status:'PENDING',sentAt:null}];
   server.use(http.get(`${base}/api/reminders`,()=>HttpResponse.json(reminders)),http.get(`${base}/api/applications`,()=>HttpResponse.json([app])));
   mount(<UpcomingPage/>);expect(await screen.findByText('Past due')).toBeInTheDocument();expect(screen.getByRole('heading',{name:'Overdue'})).toBeInTheDocument();expect(screen.getByText('Later task')).toBeInTheDocument();expect(screen.getAllByText('Engineer · Acme')).toHaveLength(2);
 });
 it('saves follow-up days and generates a copyable feed link',async()=>{
   let saved=0;let rotations=0;server.use(http.get(`${base}/api/me/reminder-settings`,()=>HttpResponse.json({followUpDays:7})),http.put(`${base}/api/me/reminder-settings`,async({request})=>{const body=await request.json() as {followUpDays:number};saved=body.followUpDays;return HttpResponse.json(body);}),http.post(`${base}/api/calendar/token`,()=>HttpResponse.json({token:++rotations===1?'secret-token':'replacement-token'})));
   mount(<SettingsPage/>);const user=userEvent.setup();const days=await screen.findByLabelText('Default follow-up days');await user.clear(days);await user.type(days,'3');await user.click(screen.getByRole('button',{name:'Save setting'}));await waitFor(()=>expect(saved).toBe(3));await user.click(screen.getByRole('button',{name:'Generate link'}));expect(await screen.findByLabelText('Calendar feed URL')).toHaveValue(`${base}/api/calendar/feed.ics?token=secret-token`);expect(screen.getByRole('button',{name:'Copy link'})).toBeEnabled();await user.click(screen.getByRole('button',{name:'Copy link'}));expect(await navigator.clipboard.readText()).toBe(`${base}/api/calendar/feed.ics?token=secret-token`);await user.click(screen.getByRole('button',{name:'Regenerate link'}));await waitFor(()=>expect(screen.getByLabelText('Calendar feed URL')).toHaveValue(`${base}/api/calendar/feed.ics?token=replacement-token`));
 });
 it('parses, edits and confirms an interview suggestion',async()=>{
   let applied:unknown;const close=vi.fn();server.use(http.post(`${base}/api/parsing/email`,()=>HttpResponse.json({detectedType:'INTERVIEW',company:'Acme',title:'Engineer',suggestedStatus:'INTERVIEW',interviewAt:'2099-05-12T14:30:00Z',interviewLink:'https://meet.example/room',confidence:0.9,matchedApplicationId:'app1'})),http.post(`${base}/api/parsing/apply`,async({request})=>{applied=await request.json();return HttpResponse.json({applicationId:'app1',status:'INTERVIEW',reminderId:'r1'});}));
   mount(<PasteEmailModal applications={[app]} onClose={close}/>);const user=userEvent.setup();await user.type(screen.getByLabelText('Subject'),'Interview');await user.type(screen.getByLabelText('From'),'jobs@example.com');await user.type(screen.getByLabelText('Email body'),'Please join us');await user.click(screen.getByRole('button',{name:'Review suggestion'}));expect(await screen.findByText('90% confidence')).toBeInTheDocument();await user.click(screen.getByRole('button',{name:'Edit'}));expect(screen.getByLabelText('Application')).toHaveValue('app1');await user.click(screen.getByRole('button',{name:'Confirm'}));await waitFor(()=>expect(close).toHaveBeenCalledOnce());expect(applied).toMatchObject({applicationId:'app1',suggestedStatus:'INTERVIEW',interviewAt:'2099-05-12T14:30:00.000Z',interviewLink:'https://meet.example/room'});
 });
});
