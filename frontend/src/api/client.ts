import type { LoginRequest, RegisterRequest, TokenResponse, User } from '../types';
import type { Application, ApplicationInput, Company, MoveInput } from '../features/board/types';
import type { Reminder, ReminderInput, EmailInput, Suggestion, ApplySuggestion } from '../features/reminders/types';

export const apiBaseUrl = (import.meta.env.VITE_API_URL || 'http://localhost:8080').replace(/\/$/, '');
let tokens: TokenResponse | null = null;
let refreshInFlight: Promise<boolean> | null = null;
let onSessionExpired: (() => void) | undefined;
let sessionVersion = 0;

export class ApiError extends Error {
  constructor(public status: number, message: string) { super(message); this.name = 'ApiError'; }
}
export function setTokens(value: TokenResponse | null) { sessionVersion++; tokens = value; if (value?.refreshToken) sessionStorage.setItem('jobtracker.refresh', value.refreshToken); else sessionStorage.removeItem('jobtracker.refresh'); }
export async function restoreSession(): Promise<boolean> { const saved = sessionStorage.getItem('jobtracker.refresh'); if (!saved) return false; tokens = { accessToken: '', refreshToken: saved, expiresIn: 0, tokenType: 'Bearer' }; return refresh(); }
export function getTokens() { return tokens; }
export function setSessionExpiredHandler(handler?: () => void) { onSessionExpired = handler; }

async function errorFor(response: Response): Promise<ApiError> {
  let message = 'Something went wrong. Please try again.';
  try { const body = await response.json(); if (typeof body.detail === 'string') message = body.detail; } catch { /* Non-JSON error */ }
  return new ApiError(response.status, message);
}
async function refresh(): Promise<boolean> {
  if (refreshInFlight) return refreshInFlight;
  if (!tokens?.refreshToken) return false;
  const captured = tokens.refreshToken;
  const version = sessionVersion;
  refreshInFlight = (async () => {
    try {
      const res = await fetch(`${apiBaseUrl}/api/auth/refresh`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ refreshToken: captured }) });
      if (!res.ok) throw await errorFor(res);
      const next: TokenResponse = await res.json();
      if (version !== sessionVersion) return false;
      tokens = next; sessionStorage.setItem('jobtracker.refresh', next.refreshToken);
      return true;
    } catch {
      if (version === sessionVersion) { setTokens(null); onSessionExpired?.(); }
      return false;
    }
  })().finally(() => { refreshInFlight = null; });
  return refreshInFlight;
}
async function request<T>(path: string, init: RequestInit = {}, authenticated = true): Promise<T> {
  const send = () => {
    const headers = new Headers(init.headers);
    if (init.body) headers.set('Content-Type', 'application/json');
    if (authenticated && tokens?.accessToken) headers.set('Authorization', `Bearer ${tokens.accessToken}`);
    return fetch(`${apiBaseUrl}${path}`, { ...init, headers });
  };
  const accessUsed = tokens?.accessToken;
  let response = await send();
  if (response.status === 401 && authenticated) {
    const refreshed = tokens?.accessToken && tokens.accessToken !== accessUsed ? true : await refresh();
    if (refreshed) response = await send();
  }
  if (!response.ok) throw await errorFor(response);
  if (response.status === 204) return undefined as T;
  return response.json() as Promise<T>;
}
export const api = {
  login: (body: LoginRequest) => request<TokenResponse>('/api/auth/login', { method: 'POST', body: JSON.stringify(body) }, false),
  register: (body: RegisterRequest) => request<TokenResponse>('/api/auth/register', { method: 'POST', body: JSON.stringify(body) }, false),
  me: () => request<User>('/api/me'),
  reminders: () => request<Reminder[]>('/api/reminders'),
  applicationReminders: (id: string) => request<Reminder[]>(`/api/applications/${id}/reminders`),
  createReminder: (id: string, body: ReminderInput) => request<Reminder>(`/api/applications/${id}/reminders`, { method: 'POST', body: JSON.stringify(body) }),
  updateReminder: (id: string, reminderId: string, body: ReminderInput) => request<Reminder>(`/api/applications/${id}/reminders/${reminderId}`, { method: 'PUT', body: JSON.stringify(body) }),
  deleteReminder: (id: string, reminderId: string) => request<void>(`/api/applications/${id}/reminders/${reminderId}`, { method: 'DELETE' }),
  parseEmail: (body: EmailInput) => request<Suggestion>('/api/parsing/email', { method: 'POST', body: JSON.stringify(body) }),
  applySuggestion: (body: ApplySuggestion) => request<{applicationId:string; status:string; reminderId?:string}>('/api/parsing/apply', { method: 'POST', body: JSON.stringify(body) }),
  reminderSettings: () => request<{followUpDays:number}>('/api/me/reminder-settings'),
  updateReminderSettings: (followUpDays:number) => request<{followUpDays:number}>('/api/me/reminder-settings', { method:'PUT', body:JSON.stringify({followUpDays}) }),
  rotateCalendarToken: () => request<{token:string}>('/api/calendar/token', { method:'POST' }),
  applications: () => request<Application[]>('/api/applications'),
  company: (name: string) => request<Company>('/api/companies', { method: 'POST', body: JSON.stringify({ name }) }),
  createApplication: (body: ApplicationInput) => request<Application>('/api/applications', { method: 'POST', body: JSON.stringify(body) }),
  updateApplication: (id: string, body: ApplicationInput) => request<Application>(`/api/applications/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
  move: (id: string, body: MoveInput) => request<void>(`/api/applications/${id}/move`, { method: 'PATCH', body: JSON.stringify(body) }),
  logout: (refreshToken: string) => request<void>('/api/auth/logout', { method: 'POST', body: JSON.stringify({ refreshToken }) }, false),
};
