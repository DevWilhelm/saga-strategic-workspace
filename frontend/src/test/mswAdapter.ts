import { getResponse, type RequestHandler } from 'msw';
import axios, { AxiosError, AxiosHeaders, type AxiosAdapter } from 'axios';

// Stores FormData instances for jsdom tests where undici cannot parse jsdom FormData boundaries
export const mswFormDataStore = new Map<string, FormData>();

// Sends axios requests straight to MSW handlers, without intercepting the
// network. (In jsdom, MSW's network interception trips over jsdom's own
// AbortSignal, so tests use this instead of setupServer.)
export const createMswAdapter = (handlers: RequestHandler[]): AxiosAdapter => async (config) => {
  const url = new URL(axios.getUri(config), 'http://localhost');
  const headers = new Headers();
  Object.entries(AxiosHeaders.from(config.headers).toJSON()).forEach(([name, value]) => {
    if (value != null) headers.set(name, String(value));
  });

  const isFormData = Boolean(
    config.data &&
      ((typeof FormData !== 'undefined' && config.data instanceof FormData) ||
        (typeof config.data === 'object' && config.data !== null && 'append' in config.data && typeof (config.data as { append: unknown }).append === 'function'))
  );

  if (isFormData) {
    const formId = Math.random().toString(36).slice(2);
    mswFormDataStore.set(formId, config.data as FormData);
    headers.set('x-msw-form-id', formId);
    headers.delete('content-type');
  }

  const method = (config.method ?? 'get').toUpperCase();
  const request = new Request(url, {
    method,
    headers,
    body: method === 'GET' || method === 'HEAD' || isFormData ? undefined : (config.data as BodyInit | undefined),
  });

  const response = await getResponse(handlers, request);
  if (!response) {
    throw new Error(`No mock handler for ${method} ${url.pathname}`);
  }

  // Downloads ask for a Blob, as a browser would return one; everything else is JSON.
  let data: unknown;
  if (config.responseType === 'blob') {
    data = new Blob([await response.arrayBuffer()], {
      type: response.headers.get('content-type') ?? 'application/octet-stream',
    });
  } else {
    const text = await response.text();
    data = text ? JSON.parse(text) : undefined;
  }
  const axiosResponse = {
    data,
    status: response.status,
    statusText: response.statusText,
    headers: Object.fromEntries(response.headers),
    config,
    request: {},
  };
  if (response.status >= 400) {
    throw new AxiosError(
      `Request failed with status code ${response.status}`,
      response.status >= 500 ? AxiosError.ERR_BAD_RESPONSE : AxiosError.ERR_BAD_REQUEST,
      config,
      {},
      axiosResponse
    );
  }
  return axiosResponse;
};
