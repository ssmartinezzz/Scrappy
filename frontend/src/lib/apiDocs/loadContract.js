import { parse } from 'yaml';
import { authedFetch } from '../authedFetch';
import { BASE } from '../../api';

const STATUS_MESSAGES = {
  401: 'Your session expired. Reload the page to sign in again.',
  403: 'The server refused to serve the API contract.',
  404: 'The API contract was not found on the server.',
  500: 'The server could not serve the API contract. Check the backend logs.',
};

export class LoadContractError extends Error {
  constructor(status, message) {
    super(message);
    this.name = 'LoadContractError';
    this.status = status;
  }
}

function messageFor(status) {
  return STATUS_MESSAGES[status]
    || `The API contract request failed with an unexpected status (${status}).`;
}

export async function loadContract() {
  const response = await authedFetch(`${BASE}/api/openapi.yaml`);
  if (!response.ok) {
    throw new LoadContractError(response.status, messageFor(response.status));
  }

  const text = await response.text();
  const spec = parse(text);

  const origin = BASE || (typeof window !== 'undefined' ? window.location.origin : '');
  spec.servers = [{ url: origin }];

  return spec;
}
