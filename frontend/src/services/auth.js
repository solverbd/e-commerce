import { request } from '../api/client.js';
import { routes } from '../api/routes.js';

export const signIn = (username, password, vendorOnly) =>
  request(vendorOnly ? routes.auth.vendor : routes.auth.staff, {
    method: 'POST',
    body: { username, password },
  });
export const deskSignIn = (email, password) =>
  request(routes.auth.desk, { method: 'POST', body: { username: email, password } });
// Always clear local access at the caller; don't claim the remote session was revoked if offline.
export async function signOut(token) {
  try {
    await request(routes.auth.logout, { method: 'POST', token });
  } catch (e) {
    if (e.status !== 401)
      return 'Signed out on this device. The store could not confirm server sign-out.';
  }
  return '';
}
