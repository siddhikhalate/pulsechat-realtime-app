export type RoomType = 'DIRECT' | 'GROUP';
export type RoomRole = 'ADMIN' | 'MEMBER';
export type ConnectionState = 'connected' | 'reconnecting' | 'disconnected';

export interface User {
  id: number;
  username: string;
  email: string;
  displayName: string;
  online: boolean;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInMs: number;
  user: User;
}

export interface RoomMember {
  userId: number;
  username: string;
  displayName: string;
  role: RoomRole;
  online: boolean;
}

export interface ChatMessage {
  id: number;
  roomId: number;
  senderId: number;
  senderUsername: string;
  senderDisplayName: string;
  content: string;
  clientMessageId: string | null;
  createdAt: string;
}

export interface ChatRoom {
  id: number;
  name: string;
  type: RoomType;
  createdAt: string;
  unreadCount: number;
  lastMessage: ChatMessage | null;
  members: RoomMember[];
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
}

export interface TypingEvent {
  roomId: number;
  userId: number;
  username: string;
  displayName: string;
  typing: boolean;
}

export interface PresenceEvent {
  userId: number;
  username: string;
  online: boolean;
}
