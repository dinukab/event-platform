import { expireSession, getAccessToken, getRefreshToken, setAccessToken } from "@/lib/auth";

const API_URL = process.env.NEXT_PUBLIC_API_URL;

export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
    public fieldErrors: Record<string, string> = {},
    public code?: string,
  ) {
    super(message);
  }
}

let refreshing: Promise<boolean> | null = null;

/** Parallel requests that all get a 401 share one refresh call. */
function refreshAccessToken() {
  refreshing ??= (async () => {
    const refreshToken = getRefreshToken();
    if (!refreshToken) return false;
    const res = await send("POST", "/auth/refresh", { refreshToken });
    if (res.status === 401) return false;
    if (!res.ok) throw new ApiError(res.status, "Could not renew your session");
    setAccessToken((await res.json()).accessToken);
    return true;
  })().finally(() => {
    refreshing = null;
  });
  return refreshing;
}

function send(method: string, path: string, body?: unknown) {
  const headers: Record<string, string> = {};
  const token = getAccessToken();
  if (token && !path.startsWith("/auth/")) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";
  return fetch(`${API_URL}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
    cache: "no-store",
  });
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  let res = await send(method, path, body);
  if (res.status === 401 && !path.startsWith("/auth/")) {
    if (await refreshAccessToken()) res = await send(method, path, body);
    if (res.status === 401) expireSession();
  }
  if (!res.ok) {
    const error = await res.json().catch(() => null);
    throw new ApiError(res.status, error?.message ?? `API error ${res.status}`, error?.fieldErrors, error?.error);
  }
  return res.status === 204 ? (undefined as T) : res.json();
}

export const apiGet = <T>(path: string) => request<T>("GET", path);
export const apiPost = <T>(path: string, body?: unknown) => request<T>("POST", path, body);
export const apiPut = <T>(path: string, body?: unknown) => request<T>("PUT", path, body);
export const apiPatch = <T>(path: string, body?: unknown) => request<T>("PATCH", path, body);
export const apiDelete = <T = void>(path: string) => request<T>("DELETE", path);
