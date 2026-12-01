import { afterEach, describe, expect, it, vi } from 'vitest';
import { http, HttpResponse } from 'msw';
import { server } from '../test/setup';
import { api, getTokens, setSessionExpiredHandler, setTokens } from './client';
const base = 'http://localhost:8080';
const initial = { accessToken: 'old', refreshToken: 'refresh', tokenType: 'Bearer', expiresIn: 900 };
afterEach(() => { setTokens(null); setSessionExpiredHandler(); });
describe('authenticated requests', () => {
  it('shares refresh for concurrent 401 responses', async () => {
    let refreshCount = 0;
    server.use(http.get(`${base}/api/me`, ({ request }) => request.headers.get('Authorization') === 'Bearer old' ? new HttpResponse(null, { status: 401 }) : HttpResponse.json({ id: '1', displayName: 'Ada', email: 'ada@example.com' })), http.post(`${base}/api/auth/refresh`, async () => { refreshCount++; await new Promise(resolve => setTimeout(resolve, 20)); return HttpResponse.json({ ...initial, accessToken: 'new', refreshToken: 'rotated' }); }));
    setTokens(initial);
    const users = await Promise.all([api.me(), api.me()]);
    expect(users.map(u => u.displayName)).toEqual(['Ada', 'Ada']); expect(refreshCount).toBe(1); expect(getTokens()?.refreshToken).toBe('rotated');
  });
  it('clears the session when refresh fails', async () => {
    const expired = vi.fn(); setSessionExpiredHandler(expired); setTokens(initial);
    server.use(http.get(`${base}/api/me`, () => new HttpResponse(null, { status: 401 })), http.post(`${base}/api/auth/refresh`, () => new HttpResponse(null, { status: 401 })));
    await expect(api.me()).rejects.toMatchObject({ status: 401 }); expect(getTokens()).toBeNull(); expect(expired).toHaveBeenCalledOnce();
  });
  it('does not restore a session when logout happens during refresh', async () => {
    let markStarted!: () => void;
    let finishRefresh!: () => void;
    const started = new Promise<void>(resolve => { markStarted = resolve; });
    const release = new Promise<void>(resolve => { finishRefresh = resolve; });
    setTokens(initial);
    server.use(
      http.get(`${base}/api/me`, () => new HttpResponse(null, { status: 401 })),
      http.post(`${base}/api/auth/refresh`, async () => { markStarted(); await release; return HttpResponse.json({ ...initial, accessToken: 'new', refreshToken: 'rotated' }); }),
    );
    const pending = api.me().catch(error => error);
    await started;
    setTokens(null);
    finishRefresh();
    expect(await pending).toMatchObject({ status: 401 });
    expect(getTokens()).toBeNull();
  });
  it('does not refresh or attach a bearer token for a failed login', async () => {
    let refreshCount = 0;
    setTokens(initial);
    server.use(
      http.post(`${base}/api/auth/login`, ({ request }) => { expect(request.headers.get('Authorization')).toBeNull(); return new HttpResponse(null, { status: 401 }); }),
      http.post(`${base}/api/auth/refresh`, () => { refreshCount++; return new HttpResponse(null, { status: 401 }); }),
    );
    await expect(api.login({ email: 'ada@example.com', password: 'wrong' })).rejects.toMatchObject({ status: 401 });
    expect(refreshCount).toBe(0);
  });
  it('retries the original request no more than once', async () => {
    let requests = 0; let refreshes = 0; setTokens(initial);
    server.use(http.get(`${base}/api/me`, () => { requests++; return new HttpResponse(null, { status: 401 }); }), http.post(`${base}/api/auth/refresh`, () => { refreshes++; return HttpResponse.json({ ...initial, accessToken: 'new' }); }));
    await expect(api.me()).rejects.toMatchObject({ status: 401 }); expect(requests).toBe(2); expect(refreshes).toBe(1);
  });
});
