import axios from 'axios';
import { v4 as uuidv4 } from 'uuid';

export const http = axios.create({ baseURL: '/api', timeout: 20000 });
http.interceptors.request.use(config => {
  config.headers.set('X-Trace-Id', uuidv4());
  return config;
});

export function errorMessage(error: unknown) {
  if (axios.isAxiosError(error)) return error.response?.data?.message || 'Request failed. Please try again.';
  return 'Operation failed. Please try again.';
}
