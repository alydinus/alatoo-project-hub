import { ApiError } from './api';

const MAPPED_STATUSES = [400, 401, 403, 404, 409];

export function errorKey(error: unknown): string {
  if (error instanceof ApiError) {
    return MAPPED_STATUSES.includes(error.status) ? `error.${error.status}` : 'error.generic';
  }
  if (error instanceof TypeError) {
    return 'error.network';
  }
  return 'error.generic';
}
