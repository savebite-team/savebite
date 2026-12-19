import { describe, expect, it, vi } from 'vitest';
import { ApiError, createApiClient, unwrap } from '../src/index';

describe('api client', () => {
  it('adds bearer token and maps Problem Details to ApiError', async () => {
    const fetchMock = vi.fn(async (req: Request) => {
      expect(req.headers.get('Authorization')).toBe('Bearer t-1');
      return new Response(JSON.stringify({ type: 'x', title: 'Conflict', status: 409, code: 'OFFER_SOLD_OUT' }), {
        status: 409,
        headers: { 'Content-Type': 'application/problem+json' },
      });
    });
    vi.stubGlobal('fetch', fetchMock);
    const client = createApiClient({ baseUrl: 'http://api.test', getAccessToken: () => 't-1' });
    const err = await unwrap(
      client.POST('/api/v1/orders', {
        params: { header: { 'Idempotency-Key': 'key-12345' } },
        body: { offerId: '00000000-0000-0000-0000-000000000001', quantity: 1 },
      }),
    ).catch((e) => e);
    expect(err).toBeInstanceOf(ApiError);
    expect((err as ApiError).code).toBe('OFFER_SOLD_OUT');
    expect((err as ApiError).status).toBe(409);
  });

  it('calls onUnauthorized on 401', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response('{}', { status: 401 })));
    const onUnauthorized = vi.fn();
    const client = createApiClient({ baseUrl: 'http://api.test', getAccessToken: () => null, onUnauthorized });
    await client.GET('/api/v1/users/me');
    expect(onUnauthorized).toHaveBeenCalledOnce();
  });
});
