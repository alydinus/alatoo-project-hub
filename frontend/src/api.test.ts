import { describe, expect, it } from 'vitest';
import { api, ApiError } from './api';
import { mockFetch, requestsFor } from './test/fetchMock';

describe('api', () => {
  it('sends the CSRF header taken from the XSRF-TOKEN cookie on writes', async () => {
    document.cookie = 'XSRF-TOKEN=token-123; path=/';
    const fetch = mockFetch({ 'POST /api/logout': { status: 204 } });

    await api.post('/api/logout');

    const [request] = requestsFor(fetch);
    expect(request.method).toBe('POST');
    expect(request.headers.get('X-XSRF-TOKEN')).toBe('token-123');
  });

  it('reads /api/me first when the cookie is missing, and sends no header without a token', async () => {
    const fetch = mockFetch({ 'GET /api/me': { body: { user: null, googleSignIn: false } }, 'POST /api/logout': { status: 204 } });

    await api.post('/api/logout');

    const [first, second] = requestsFor(fetch);
    expect(first.url).toBe('/api/me');
    expect(second.headers.has('X-XSRF-TOKEN')).toBe(false);
  });

  it('does not send the CSRF header on reads', async () => {
    document.cookie = 'XSRF-TOKEN=token-123; path=/';
    const fetch = mockFetch({ 'GET /api/reference': { body: { units: [], programs: [], tags: [], supervisors: [] } } });

    await api.get('/api/reference');

    expect(requestsFor(fetch)[0].headers.has('X-XSRF-TOKEN')).toBe(false);
  });

  it('throws ApiError with the HTTP status', async () => {
    mockFetch({ 'GET /api/projects/9': { status: 404 } });

    const failure = api.get('/api/projects/9');

    await expect(failure).rejects.toBeInstanceOf(ApiError);
    await expect(failure).rejects.toMatchObject({ status: 404 });
  });
});
