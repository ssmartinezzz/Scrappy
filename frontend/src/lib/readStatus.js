import { fetchStatus } from '../api';

export async function readStatus() {
  try {
    return await fetchStatus();
  } catch {
    return null;
  }
}
