import axios from 'axios';
import { validateApiBaseUrl } from '../utils/apiDestination';

/**
 * Single axios instance used by every service module.
 * The base URL comes from VITE_API_BASE_URL (see .env.example) and falls back
 * to /api, which the Vite dev server proxies to the Spring Boot backend.
 * The destination is validated so requests only target the /api path on the
 * configured backend origin.
 */
const api = axios.create({
  baseURL: validateApiBaseUrl(import.meta.env.VITE_API_BASE_URL || '/api'),
  headers: {
    'Content-Type': 'application/json',
  },
});

export default api;
