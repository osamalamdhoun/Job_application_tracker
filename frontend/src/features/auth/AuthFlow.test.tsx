import { afterEach, describe, expect, it } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { server } from '../../test/setup';
import { setTokens } from '../../api/client';
import { AuthProvider } from './AuthProvider';
import { AuthPage } from './AuthPage';
import { ProtectedRoute } from '../../routes/ProtectedRoute';
import { Dashboard } from '../board/Dashboard';
import { Layout } from '../../routes/Layout';
const base = 'http://localhost:8080';
const token = { accessToken: 'access', refreshToken: 'refresh', tokenType: 'Bearer', expiresIn: 900 };
function renderApp(path: string) {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  server.use(http.get(`${base}/api/applications`, () => HttpResponse.json([])), http.get(`${base}/api/reminders`, () => HttpResponse.json([]))); 
  return render(<QueryClientProvider client={queryClient}><MemoryRouter initialEntries={[path]}><AuthProvider><Routes><Route path="/login" element={<AuthPage mode="login" />} /><Route path="/register" element={<AuthPage mode="register" />} /><Route element={<ProtectedRoute />}><Route element={<Layout />}><Route path="/" element={<Dashboard />} /></Route></Route></Routes></AuthProvider></MemoryRouter></QueryClientProvider>);
}
afterEach(() => setTokens(null));
describe('authentication', () => {
  it('redirects an unauthenticated user to sign in', async () => { renderApp('/'); expect(await screen.findByRole('heading', { name: 'Good to see you again' })).toBeInTheDocument(); });
  it('registers and shows the protected dashboard', async () => {
    server.use(http.post(`${base}/api/auth/register`, async ({ request }) => { expect(await request.json()).toEqual({ displayName: 'Ada Lovelace', email: 'ada@example.com', password: 'password123' }); return HttpResponse.json(token); }), http.get(`${base}/api/me`, ({ request }) => { expect(request.headers.get('Authorization')).toBe('Bearer access'); return HttpResponse.json({ id: '1', displayName: 'Ada Lovelace', email: 'ada@example.com' }); }));
    renderApp('/register'); const user = userEvent.setup(); await user.type(screen.getByLabelText('Full name'), 'Ada Lovelace'); await user.type(screen.getByLabelText('Email address'), 'ada@example.com'); await user.type(screen.getByLabelText('Password'), 'password123'); await user.click(screen.getByRole('button', { name: 'Create account' }));
    expect(await screen.findByRole('heading', { name: 'Application board' })).toBeInTheDocument(); expect(await screen.findAllByText('No applications here yet')).toHaveLength(3);
  });
  it('logs in and refreshes an expired access token once', async () => {
    let calls = 0; let refreshes = 0;
    server.use(http.post(`${base}/api/auth/login`, () => HttpResponse.json(token)), http.post(`${base}/api/auth/refresh`, async ({ request }) => { refreshes++; expect(await request.json()).toEqual({ refreshToken: 'refresh' }); return HttpResponse.json({ ...token, accessToken: 'new-access', refreshToken: 'new-refresh' }); }), http.get(`${base}/api/me`, ({ request }) => { calls++; return request.headers.get('Authorization') === 'Bearer access' ? new HttpResponse(null, { status: 401 }) : HttpResponse.json({ id: '1', displayName: 'Ada', email: 'ada@example.com' }); }));
    renderApp('/login'); const user = userEvent.setup(); await user.type(screen.getByLabelText('Email address'), 'ada@example.com'); await user.type(screen.getByLabelText('Password'), 'password123'); await user.click(screen.getByRole('button', { name: 'Sign in' }));
    expect(await screen.findByRole('heading', { name: 'Application board' })).toBeInTheDocument(); expect(refreshes).toBe(1); expect(calls).toBeGreaterThanOrEqual(2);
  });
  it('clears the session and requests refresh-token revocation on logout', async () => {
    let logoutBody: unknown;
    server.use(
      http.post(`${base}/api/auth/login`, () => HttpResponse.json(token)),
      http.get(`${base}/api/me`, () => HttpResponse.json({ id: '1', displayName: 'Ada', email: 'ada@example.com' })),
      http.post(`${base}/api/auth/logout`, async ({ request }) => { logoutBody = await request.json(); return new HttpResponse(null, { status: 204 }); }),
    );
    renderApp('/login'); const user = userEvent.setup();
    await user.type(screen.getByLabelText('Email address'), 'ada@example.com');
    await user.type(screen.getByLabelText('Password'), 'password123');
    await user.click(screen.getByRole('button', { name: 'Sign in' }));
    await screen.findByRole('heading', { name: 'Application board' });
    await user.click(screen.getByRole('button', { name: 'Sign out' }));
    expect(await screen.findByRole('heading', { name: 'Good to see you again' })).toBeInTheDocument();
    await waitFor(() => expect(logoutBody).toEqual({ refreshToken: 'refresh' }));
  });
  it('clears the session when logout fails', async () => {
    server.use(
      http.post(`${base}/api/auth/login`, () => HttpResponse.json(token)),
      http.get(`${base}/api/me`, () => HttpResponse.json({ id: '1', displayName: 'Ada', email: 'ada@example.com' })),
      http.post(`${base}/api/auth/logout`, () => new HttpResponse(null, { status: 503 })),
    );
    renderApp('/login'); const user = userEvent.setup();
    await user.type(screen.getByLabelText('Email address'), 'ada@example.com');
    await user.type(screen.getByLabelText('Password'), 'password123');
    await user.click(screen.getByRole('button', { name: 'Sign in' }));
    await screen.findByRole('heading', { name: 'Application board' });
    await user.click(screen.getByRole('button', { name: 'Sign out' }));
    expect(await screen.findByRole('heading', { name: 'Good to see you again' })).toBeInTheDocument();
  });
  it('shows a registration conflict without entering the dashboard', async () => {
    server.use(http.post(`${base}/api/auth/register`, () => HttpResponse.json({ detail: 'Email is already registered.' }, { status: 409 })));
    renderApp('/register'); const user = userEvent.setup();
    await user.type(screen.getByLabelText('Full name'), 'Ada');
    await user.type(screen.getByLabelText('Email address'), 'ada@example.com');
    await user.type(screen.getByLabelText('Password'), 'password123');
    await user.click(screen.getByRole('button', { name: 'Create account' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Email is already registered.');
    expect(screen.queryByRole('heading', { name: 'Application board' })).not.toBeInTheDocument();
  });
  it('shows an error for invalid credentials', async () => {
    server.use(http.post(`${base}/api/auth/login`, () => HttpResponse.json({ detail: 'Invalid credentials or token.' }, { status: 401 })));
    renderApp('/login'); const user = userEvent.setup(); await user.type(screen.getByLabelText('Email address'), 'ada@example.com'); await user.type(screen.getByLabelText('Password'), 'wrong'); await user.click(screen.getByRole('button', { name: 'Sign in' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid credentials or token.');
  });
});
