/**
 * IndexedDB retry cache for recorded WebM uploads. The server pool remains the
 * authoritative store; these records exist only until one idempotent upload call
 * resolves, so a failed or response-lost upload can be retried without data loss.
 */
export interface PendingVideoUpload {
  uploadId: string;
  orderId: number;
  mime: string;
  fileName: string;
  createdAt: number;
  blob: Blob;
}

const DEFAULT_DATABASE_NAME = 'lumen-us-capture-retry'

export const US_CAPTURE_RETRY_DATABASE = DEFAULT_DATABASE_NAME
export const ENDO_CAPTURE_RETRY_DATABASE = 'lumen-endo-capture-retry'
const DATABASE_VERSION = 1
const STORE_NAME = 'pending-videos'

function openDatabase(databaseName: string = DEFAULT_DATABASE_NAME): Promise<IDBDatabase> {
  if (typeof window === 'undefined' || !window.indexedDB) {
    return Promise.reject(new Error('IndexedDB unavailable'))
  }
  return new Promise((resolve, reject) => {
    const request = window.indexedDB.open(databaseName, DATABASE_VERSION)
    request.onupgradeneeded = () => {
      const database = request.result
      if (!database.objectStoreNames.contains(STORE_NAME)) {
        database.createObjectStore(STORE_NAME, { keyPath: 'uploadId' })
      }
    }
    request.onsuccess = () => resolve(request.result)
    request.onerror = () => reject(request.error ?? new Error('IndexedDB open failed'))
  })
}

function awaitRequest<T>(request: IDBRequest<T>): Promise<T> {
  return new Promise((resolve, reject) => {
    request.onsuccess = () => resolve(request.result)
    request.onerror = () => reject(request.error ?? new Error('IndexedDB request failed'))
  })
}

export async function putPendingVideo(
  record: PendingVideoUpload,
  databaseName?: string,
): Promise<void> {
  const database = await openDatabase(databaseName)
  const request = database
    .transaction(STORE_NAME, 'readwrite')
    .objectStore(STORE_NAME)
    .put(record)
  await awaitRequest(request)
}

export async function listPendingVideos(
  orderId: number,
  databaseName?: string,
): Promise<PendingVideoUpload[]> {
  const database = await openDatabase(databaseName)
  const request = database
    .transaction(STORE_NAME, 'readonly')
    .objectStore(STORE_NAME)
    .getAll()
  const rows = await awaitRequest<PendingVideoUpload[]>(request)
  return rows
    .filter((row) => row?.orderId === orderId && row?.blob)
    .sort((left, right) => left.createdAt - right.createdAt)
}

export async function deletePendingVideo(
  uploadId: string,
  databaseName?: string,
): Promise<void> {
  const database = await openDatabase(databaseName)
  const request = database
    .transaction(STORE_NAME, 'readwrite')
    .objectStore(STORE_NAME)
    .delete(uploadId)
  await awaitRequest(request)
}
