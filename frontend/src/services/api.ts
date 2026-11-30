import axios from 'axios';
import type {
  AuthResponse,
  ChatMessage,
  ChatRoom,
  PageResponse,
  User,
} from '../types/chat';

export const API_BASE_URL =
  import.meta.env.VITE_API_URL?.replace(/\/$/, '') || 'http://localhost:8080';

export function getWsBaseUrl(): string {
  if (import.meta.env.VITE_WS_URL) {
    return import.meta.env.VITE_WS_URL;
  }
  return API_BASE_URL.replace(/^http/, 'ws') + '/ws';
}

export const TOKEN_STORAGE_KEY = 'pulsechat_token';

export const api = axios.create({
  baseURL: `${API_BASE_URL}/api`,
  headers: {
    'Content-Type': 'application/json',
  },
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_STORAGE_KEY);
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status;
    const url: string = error?.config?.url || '';
    if (status === 401 && !url.includes('/auth/login') && !url.includes('/auth/register')) {
      localStorage.removeItem(TOKEN_STORAGE_KEY);
      window.dispatchEvent(new Event('auth:unauthorized'));
    }
    return Promise.reject(error);
  }
);

export function extractErrorMessage(err: unknown, fallback = 'Something went wrong'): string {
  if (axios.isAxiosError(err)) {
    const data = err.response?.data as { message?: string; fieldErrors?: Record<string, string> } | undefined;
    if (data?.fieldErrors) {
      const firstFieldErr = Object.values(data.fieldErrors)[0];
      if (firstFieldErr) return firstFieldErr;
    }
    if (data?.message) return data.message;
  }
  if (err instanceof Error && err.message) return err.message;
  return fallback;
}

export const authApi = {
  login: async (usernameOrEmail: string, password: string): Promise<AuthResponse> => {
    const { data } = await api.post<AuthResponse>('/auth/login', { usernameOrEmail, password });
    return data;
  },
  register: async (payload: {
    username: string;
    email: string;
    displayName: string;
    password: string;
  }): Promise<AuthResponse> => {
    const { data } = await api.post<AuthResponse>('/auth/register', payload);
    return data;
  },
  me: async (): Promise<User> => {
    const { data } = await api.get<User>('/auth/me');
    return data;
  },
  logout: async (): Promise<void> => {
    await api.post('/auth/logout');
  },
};

export const userApi = {
  search: async (query = ''): Promise<User[]> => {
    const { data } = await api.get<User[]>('/users/search', { params: { query } });
    return data;
  },
  getOnlineUserIds: async (): Promise<number[]> => {
    const { data } = await api.get<number[]>('/presence');
    return data;
  },
};

export const roomApi = {
  list: async (): Promise<ChatRoom[]> => {
    const { data } = await api.get<ChatRoom[]>('/rooms');
    return data;
  },
  openDirect: async (targetUserId: number): Promise<ChatRoom> => {
    const { data } = await api.post<ChatRoom>('/rooms/direct', { targetUserId });
    return data;
  },
  createGroup: async (name: string, memberIds: number[]): Promise<ChatRoom> => {
    const { data } = await api.post<ChatRoom>('/rooms/group', { name, memberIds });
    return data;
  },
  addMember: async (roomId: number, userId: number): Promise<ChatRoom> => {
    const { data } = await api.post<ChatRoom>(`/rooms/${roomId}/members`, { userId });
    return data;
  },
  markRead: async (roomId: number): Promise<void> => {
    await api.post(`/rooms/${roomId}/read`);
  },
  getMessages: async (roomId: number, page = 0, size = 30): Promise<PageResponse<ChatMessage>> => {
    const { data } = await api.get<PageResponse<ChatMessage>>(`/rooms/${roomId}/messages`, {
      params: { page, size },
    });
    return data;
  },
};
