import { API_ROOT } from './routes.js';

export class ApiError extends Error {
  constructor(message, status, fields = []) {
    super(message);
    this.status = status;
    this.fields = fields;
  }
}

// A failed guest capability, a 403, or a late reply for an old token must not sign out another workspace.
const listeners = new Set();
export function onSessionExpired(token, callback) {
  if (!token) return () => {};
  const listener = (failedToken) => failedToken === token && callback();
  listeners.add(listener);
  return () => listeners.delete(listener);
}

async function send(path, { method = 'GET', body, token, signal } = {}) {
  let res;
  try {
    res = await fetch(API_ROOT + path, {
      method,
      headers: {
        ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
      cache: 'no-store',
      credentials: 'omit',
      redirect: 'error',
      signal,
    });
  } catch (e) {
    if (signal?.aborted || e.name === 'AbortError') throw e;
    throw new ApiError('Could not reach the store. Check your connection and try again.', 0);
  }
  if (!res.ok) {
    if (res.status === 401 && token) listeners.forEach((listener) => listener(token));
    const failure = await res.json().catch(() => null);
    const fields = Array.isArray(failure?.errorResponseDTO) ? failure.errorResponseDTO : [];
    const message =
      failure?.message || 'The store could not complete that request. Please try again.';
    throw new ApiError(
      [message, ...fields.map((f) => `${f.field}: ${f.message}`)].join(' '),
      res.status,
      fields,
    );
  }
  return res;
}

export async function envelope(path, options) {
  const res = await send(path, options);
  if (res.status === 204) return null;
  const dto = await res.json().catch(() => null);
  if (!dto || dto.statusCode !== res.status || !Object.hasOwn(dto, 'content')) {
    throw new ApiError(
      'The store returned an unexpected response. Refresh and try again.',
      res.status,
    );
  }
  return dto;
}

export async function request(path, options) {
  return (await envelope(path, options))?.content;
}

// Same call signature for all existing feature components; only the transport knows the wire format.
export function api(path, body, token, signal) {
  return request(path, { body, token, signal, method: body === undefined ? 'GET' : 'POST' });
}

export async function downloadArchive(path, token) {
  const res = await send(path, { token });
  if (res.headers.get('content-type')?.split(';')[0] !== 'application/octet-stream') {
    throw new ApiError('The store did not return an archive.', res.status);
  }
  return res.blob();
}
