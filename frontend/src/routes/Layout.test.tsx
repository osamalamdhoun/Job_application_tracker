import { afterEach, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { server } from '../test/setup';
import { setTokens } from '../api/client';
import { Layout } from './Layout';
vi.mock('../features/auth/AuthProvider',()=>({useAuth:()=>({user:{id:'owner',displayName:'Ada'},logout:vi.fn()})}));
afterEach(()=>setTokens(null));
it('shows the overdue pending reminder count in navigation',async()=>{
 setTokens({accessToken:'access',refreshToken:'refresh',tokenType:'Bearer',expiresIn:900});
 const old=new Date(Date.now()-86400000).toISOString();const future=new Date(Date.now()+86400000).toISOString();
 server.use(http.get('http://localhost:8080/api/reminders',()=>HttpResponse.json([{id:'1',applicationId:'a',dueAt:old,status:'PENDING',message:'Past',type:'CUSTOM'},{id:'2',applicationId:'a',dueAt:future,status:'PENDING',message:'Future',type:'CUSTOM'},{id:'3',applicationId:'a',dueAt:old,status:'SENT',message:'Sent',type:'CUSTOM'},{id:'4',applicationId:'a',dueAt:old,status:'DONE',message:'Done',type:'CUSTOM'}])));
 const client=new QueryClient({defaultOptions:{queries:{retry:false}}});render(<QueryClientProvider client={client}><MemoryRouter><Layout/></MemoryRouter></QueryClientProvider>);
 expect(await screen.findByLabelText('2 overdue reminders')).toHaveTextContent('2');
});
