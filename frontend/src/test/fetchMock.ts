import { vi } from 'vitest';

interface Reply {
  status?: number;
  body?: unknown;
}

export function mockFetch(replies: Record<string, Reply>) {
  const mock = vi.fn(async (input: string | URL | Request, init?: RequestInit) => {
    const url = new URL(String(input), 'http://localhost');
    const key = `${init?.method ?? 'GET'} ${url.pathname}`;
    const reply = replies[key] ?? { status: 404 };
    const status = reply.status ?? 200;
    if (status === 204 || reply.body === undefined) {
      return new Response(null, { status });
    }
    return new Response(JSON.stringify(reply.body), {
      status,
      headers: { 'Content-Type': 'application/json' },
    });
  });
  vi.stubGlobal('fetch', mock);
  return mock;
}

export function requestsFor(mock: ReturnType<typeof mockFetch>) {
  return mock.mock.calls.map(([input, init]) => ({
    url: String(input),
    method: init?.method ?? 'GET',
    headers: new Headers(init?.headers),
    body: typeof init?.body === 'string' ? (JSON.parse(init.body) as Record<string, unknown>) : undefined,
  }));
}
