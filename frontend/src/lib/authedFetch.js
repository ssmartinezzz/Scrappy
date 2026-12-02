import { ensureFreshSession, getAccessToken } from './authSession';

function withAuth(init) {
  const token = getAccessToken();
  if (!token) return init;
  const headers = new Headers(init?.headers || {});
  headers.set('Authorization', `Bearer ${token}`);
  return { ...init, headers };
}

export async function authedFetch(input, init) {
  const first = await fetch(input, withAuth(init));
  if (first.status !== 401) return first;

  const refreshed = await ensureFreshSession({ reason: '401' });
  if (!refreshed) return first;

  return fetch(input, withAuth(init));
}
