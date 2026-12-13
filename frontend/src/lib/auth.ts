// Token storage. The access token stays in memory; the refresh token is in
// localStorage so a page reload keeps the user logged in (see docs/decisions.md).
const REFRESH_KEY = "eventora.refreshToken";

let accessToken: string | null = null;
const expiryListeners = new Set<() => void>();

export const getAccessToken = () => accessToken;
export const setAccessToken = (token: string) => {
  accessToken = token;
};
export const getRefreshToken = () => window.localStorage.getItem(REFRESH_KEY);

export function saveTokens(access: string, refresh: string) {
  accessToken = access;
  window.localStorage.setItem(REFRESH_KEY, refresh);
}

export function clearTokens() {
  accessToken = null;
  window.localStorage.removeItem(REFRESH_KEY);
}

export function onSessionExpired(listener: () => void) {
  expiryListeners.add(listener);
  return () => {
    expiryListeners.delete(listener);
  };
}

export function expireSession() {
  clearTokens();
  expiryListeners.forEach((listener) => listener());
}
