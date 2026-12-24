/**
 * The per-user preference client (report-print-template batch 6 task 6.3;
 * contract mirror `UserPrefController` - self-service endpoints under
 * `/api/v1/system/user-prefs/{key}`, authenticated-only, no perm family). The
 * value rides as its string form; an absent row reads back `{value: null}`
 * (NOT an error) and the client applies the key's documented default.
 */
import { apiRequest } from './client';

export interface UserPrefView {
  key: string;
  /** The stored value; null when the user holds no row. */
  value: string | null;
}

/** Reads the current user's value; an absent row carries the null default carrier. */
export function getUserPref(key: string): Promise<UserPrefView> {
  return apiRequest<UserPrefView>(`/system/user-prefs/${encodeURIComponent(key)}`, { method: 'GET' });
}

/** Upserts the current user's value (the registry validates key + allowed set). */
export function putUserPref(key: string, value: string): Promise<UserPrefView> {
  return apiRequest<UserPrefView>(`/system/user-prefs/${encodeURIComponent(key)}`, {
    method: 'PUT',
    body: { value },
  });
}
