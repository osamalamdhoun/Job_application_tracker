import { Link, Navigate, useNavigate } from 'react-router-dom';
import { useState } from 'react';
import type { FormEvent } from 'react';
import { Button, FormField, Input } from '../../components/ui';
import { useAuth } from './AuthProvider';

export function AuthPage({ mode }: { mode: 'login' | 'register' }) {
  const registering = mode === 'register'; const { user, login, register } = useAuth(); const navigate = useNavigate();
  const [email, setEmail] = useState(''); const [password, setPassword] = useState(''); const [displayName, setDisplayName] = useState('');
  const [error, setError] = useState(''); const [busy, setBusy] = useState(false);
  if (user) return <Navigate to="/" replace />;
  async function submit(event: FormEvent) {
    event.preventDefault(); setError(''); setBusy(true);
    try { if (registering) await register({ email, password, displayName }); else await login({ email, password }); navigate('/', { replace: true }); }
    catch (err) { setError(err instanceof Error ? err.message : 'Unable to sign in.'); }
    finally { setBusy(false); }
  }
  return <main className="auth-layout"><div className="auth-story"><Link className="brand brand--light" to="/login"><span className="brand-mark">&#10035;</span> pathway<span className="brand-period">.</span></Link><div className="story-content"><span className="eyebrow eyebrow--light">YOUR NEXT CHAPTER STARTS HERE</span><h1>Make your next move with clarity.</h1><p>Keep your opportunities, follow-ups, and progress together in one calm space.</p><div className="story-quote"><div className="quote-icon">“</div><p>Every application is a step forward. Give each one the attention it deserves.</p><span>YOUR CAREER, IN MOTION</span></div></div><span className="story-footer">A LITTLE ORGANIZATION GOES A LONG WAY.</span></div>
    <div className="auth-main"><div className="auth-box"><div className="mobile-brand"><span className="brand-mark">&#10035;</span> pathway<span className="brand-period">.</span></div><span className="eyebrow">{registering ? 'GET STARTED' : 'WELCOME BACK'}</span><h2>{registering ? 'Create your account' : 'Good to see you again'}</h2><p className="auth-subtitle">{registering ? 'A more thoughtful job search begins here.' : 'Pick up right where you left off.'}</p>
    <form onSubmit={submit} className="auth-form">{registering && <FormField label="Full name" htmlFor="displayName"><Input id="displayName" autoComplete="name" required maxLength={255} value={displayName} onChange={e => setDisplayName(e.target.value)} placeholder="Your name" /></FormField>}
    <FormField label="Email address" htmlFor="email"><Input id="email" type="email" autoComplete="email" required value={email} onChange={e => setEmail(e.target.value)} placeholder="you@example.com" /></FormField>
    <FormField label="Password" htmlFor="password" hint={registering ? 'At least 8 characters.' : undefined}><Input id="password" type="password" autoComplete={registering ? 'new-password' : 'current-password'} minLength={registering ? 8 : undefined} required value={password} onChange={e => setPassword(e.target.value)} placeholder="Enter your password" /></FormField>
    {error && <div className="form-error" role="alert">{error}</div>}<Button type="submit" disabled={busy} className="auth-submit">{busy ? 'Just a moment…' : registering ? 'Create account' : 'Sign in'}</Button></form>
    <p className="auth-switch">{registering ? 'Already have an account?' : 'New to Pathway?'} <Link to={registering ? '/login' : '/register'}>{registering ? 'Sign in' : 'Create an account'}</Link></p></div><p className="auth-bottom">A clearer path to what’s next.</p></div></main>;
}
