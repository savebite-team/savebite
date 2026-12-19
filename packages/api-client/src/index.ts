import createClient, { type Middleware } from 'openapi-fetch';
import type { components, paths } from './schema';

export type { components, paths };
export type Schemas = components['schemas'];
export type Problem = Schemas['Problem'];

export interface ClientOptions {
  baseUrl: string;
  /** Access token хранится в памяти приложения, не в localStorage. */
  getAccessToken: () => string | null;
  onUnauthorized?: () => void;
}

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly problem: Partial<Problem>,
  ) {
    super(problem.detail ?? problem.title ?? `HTTP ${status}`);
  }
  get code(): string | undefined {
    return this.problem.code;
  }
}

export function createApiClient(opts: ClientOptions) {
  // fetch берётся в момент запроса, а не при создании клиента: так работают MSW и полифиллы.
  const client = createClient<paths>({ baseUrl: opts.baseUrl, fetch: (request) => globalThis.fetch(request) });
  const auth: Middleware = {
    onRequest({ request }) {
      const token = opts.getAccessToken();
      if (token) request.headers.set('Authorization', `Bearer ${token}`);
      return request;
    },
    onResponse({ response }) {
      if (response.status === 401) opts.onUnauthorized?.();
      return response;
    },
  };
  client.use(auth);
  return client;
}

export type ApiClient = ReturnType<typeof createApiClient>;

/** Распаковывает ответ openapi-fetch: данные или ApiError с Problem Details. */
export async function unwrap<T>(promise: Promise<{ data?: T; error?: unknown; response: Response }>): Promise<T> {
  const { data, error, response } = await promise;
  if (error !== undefined || !response.ok) {
    throw new ApiError(response.status, (error ?? {}) as Partial<Problem>);
  }
  return data as T;
}

export function newIdempotencyKey(): string {
  return globalThis.crypto.randomUUID();
}
