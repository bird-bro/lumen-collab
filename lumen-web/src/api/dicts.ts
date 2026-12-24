/**
 * Dictionary typed clients (task 4.3). Paths verbatim from the
 * web-system-console spec delta section "Dictionary Management" -
 * `/system/dicts/catal/**` catalogs (IPage list) and `/system/dicts/detail/**`
 * per-catalog details (plain array ordered by `sort` asc). The by-name/by-id
 * single lookups are retired frontend-side (dict-batch-map-web) - the batch map
 * in `@/utils/dict-items` is the vocabulary transport; the by-name/by-id
 * ENDPOINT contracts stay live in the backend.
 */
import { apiRequest } from './client';
import type {
  CityDict,
  CreateDictCatalBody,
  DictItem,
  CreateDictDetailBody,
  DictCatal,
  DictDetail,
  Page,
  UpdateDictCatalBody,
  UpdateDictDetailBody,
} from './types';

/**
 * GET /system/dicts/catal/list - the IPage-wrapped catalog list
 * (pageNum/pageSize per the copied PageSizeConfig convention, id desc).
 */
export function listCatal(pageNum: number = 1, pageSize: number = 20): Promise<Page<DictCatal>> {
  return apiRequest<Page<DictCatal>>('/system/dicts/catal/list', {
    method: 'GET',
    query: { pageNum, pageSize },
  });
}

/** POST /system/dicts/catal - returns the new catalog id (duplicate name rejects with an A-class code). */
export function createCatal(body: CreateDictCatalBody): Promise<number> {
  return apiRequest<number>('/system/dicts/catal', { method: 'POST', body });
}

/**
 * GET /system/dicts/detail/map - the BATCH map lookup (dict-batch-map-web): EVERY
 * live+enabled catalog in one call, the catalog-id-keyed object out (JSON keys =
 * the ids as decimal strings). A catalog with no enabled details is ABSENT.
 * Uncached transport - the session batch lives in `@/utils/dict-items`.
 */
export function fetchDictItemsMap(): Promise<Record<string, DictItem[]>> {
  return apiRequest<Record<string, DictItem[]>>(`/system/dicts/detail/map`, {
    method: 'GET',
  });
}

/** PUT /system/dicts/catal/{id} - partial update. */
export function updateCatal(id: number, body: UpdateDictCatalBody): Promise<boolean> {
  return apiRequest<boolean>(`/system/dicts/catal/${id}`, { method: 'PUT', body });
}

/** DELETE /system/dicts/catal/{id}. */
export function deleteCatal(id: number): Promise<boolean> {
  return apiRequest<boolean>(`/system/dicts/catal/${id}`, { method: 'DELETE' });
}

/**
 * GET /system/dicts/detail/list?caId= - that catalog's details as a plain
 * array ordered by `sort` ascending (V12: the query anchors by the catalog id -
 * the former `caCode=` parameter died with the dict_catal.code column).
 */
export function listDetails(caId: number): Promise<DictDetail[]> {
  return apiRequest<DictDetail[]>('/system/dicts/detail/list', {
    method: 'GET',
    query: { caId },
  });
}

/** POST /system/dicts/detail - returns the new detail id (duplicate value under a catalog rejects). */
export function createDetail(body: CreateDictDetailBody): Promise<number> {
  return apiRequest<number>('/system/dicts/detail', { method: 'POST', body });
}

/** PUT /system/dicts/detail/{id} - partial update. */
export function updateDetail(id: number, body: UpdateDictDetailBody): Promise<boolean> {
  return apiRequest<boolean>(`/system/dicts/detail/${id}`, { method: 'PUT', body });
}

/** DELETE /system/dicts/detail/{id}. */
export function deleteDetail(id: number): Promise<boolean> {
  return apiRequest<boolean>(`/system/dicts/detail/${id}`, { method: 'DELETE' });
}

/**
 * GET /system/dicts/city/list - administrative-divisions reference rows
 * (spec `system-data` § City Reference Query; READ-ONLY dict, no write path).
 * Both filters are optional server-side; callers of the region cascade pass
 * exactly one per request (`level: 1` for provinces, `upId` for one node's
 * children) and NEVER query bare - an unfiltered call returns all 3751 rows.
 */
const CITY_DICT_CACHE = new Map<string, Promise<CityDict[]>>()

/**
 * `city_dict` is read-only reference data, so identical queries are coalesced
 * for the session. This keeps stacked region cells (hospital card + campus
 * rows) from firing the same province/city/district lookup repeatedly. A failed
 * request is not retained: the next caller retries.
 */
function cityDictCacheKey(params: { level?: number; upId?: number }): string {
  return JSON.stringify({ level: params.level ?? null, upId: params.upId ?? null })
}

export function listCityDicts(params: { level?: number; upId?: number }): Promise<CityDict[]> {
  const key = cityDictCacheKey(params)
  const cached = CITY_DICT_CACHE.get(key)
  if (cached) return cached

  const request = apiRequest<CityDict[]>('/system/dicts/city/list', {
    method: 'GET',
    query: params,
  }).catch((error: unknown) => {
    CITY_DICT_CACHE.delete(key)
    throw error
  })
  CITY_DICT_CACHE.set(key, request)
  return request
}
