import axios from "axios";
export const api = axios.create({ baseURL: import.meta.env.VITE_API_BASE_URL || "http://localhost:8080/api" });
api.interceptors.request.use((config) => { const token = localStorage.getItem("scf-token"); if (token) config.headers.Authorization = `Bearer ${token}`; return config; });
export const message = (e) => e?.response?.data?.message || e?.response?.data?.error || "Something went wrong. Please try again.";
