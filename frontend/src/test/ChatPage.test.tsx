import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ChatPage } from '../pages/ChatPage';
import { authApi, roomApi, TOKEN_STORAGE_KEY, userApi } from '../services/api';

const mockSendMessage = vi.fn(() => true);
const mockSendTyping = vi.fn();

vi.mock('../hooks/useChatSocket', () => ({
  useChatSocket: () => ({
    connectionState: 'connected',
    sendMessage: mockSendMessage,
    sendTyping: mockSendTyping,
  }),
}));

vi.mock('../services/api', async () => {
  const actual = await vi.importActual<typeof import('../services/api')>('../services/api');
  return {
    ...actual,
    authApi: {
      login: vi.fn(),
      register: vi.fn(),
      me: vi.fn(),
      logout: vi.fn(),
    },
    userApi: {
      search: vi.fn(),
      getOnlineUserIds: vi.fn(),
    },
    roomApi: {
      list: vi.fn(),
      openDirect: vi.fn(),
      createGroup: vi.fn(),
      addMember: vi.fn(),
      markRead: vi.fn(),
      getMessages: vi.fn(),
    },
  };
});

describe('ChatPage', () => {
  beforeEach(() => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'valid-jwt');
    vi.clearAllMocks();

    vi.mocked(authApi.me).mockResolvedValue({
      id: 1,
      username: 'alex',
      email: 'alex@chatapp.dev',
      displayName: 'Alex Morgan',
      online: true,
    });

    vi.mocked(userApi.search).mockResolvedValue([
      { id: 2, username: 'priya', email: 'priya@chatapp.dev', displayName: 'Priya Sharma', online: true },
    ]);
    vi.mocked(userApi.getOnlineUserIds).mockResolvedValue([1, 2]);

    vi.mocked(roomApi.list).mockResolvedValue([
      {
        id: 10,
        name: 'General Lounge',
        type: 'GROUP',
        createdAt: '2026-11-27T10:00:00Z',
        unreadCount: 0,
        lastMessage: null,
        members: [
          { userId: 1, username: 'alex', displayName: 'Alex Morgan', role: 'ADMIN', online: true },
          { userId: 2, username: 'priya', displayName: 'Priya Sharma', role: 'MEMBER', online: true },
        ],
      },
    ]);

    vi.mocked(roomApi.getMessages).mockResolvedValue({
      content: [
        {
          id: 101,
          roomId: 10,
          senderId: 2,
          senderUsername: 'priya',
          senderDisplayName: 'Priya Sharma',
          content: 'Hello Alex!',
          clientMessageId: 'c-1',
          createdAt: '2026-11-27T10:01:00Z',
        },
      ],
      page: 0,
      size: 30,
      totalElements: 2,
      totalPages: 2,
      hasNext: true,
    });
    vi.mocked(roomApi.markRead).mockResolvedValue();
  });

  it('loads rooms, shows messages, and sends a STOMP message', async () => {
    const user = userEvent.setup();
    render(
      <AuthProvider>
        <ChatPage />
      </AuthProvider>
    );

    expect(await screen.findByText('Hello Alex!')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Load older messages/i })).toBeInTheDocument();

    const input = screen.getByPlaceholderText(/Message General Lounge/i);
    await user.type(input, 'Hey Priya!');
    await user.click(screen.getByRole('button', { name: /Send message/i }));

    await waitFor(() => {
      expect(mockSendMessage).toHaveBeenCalledWith(10, 'Hey Priya!', expect.any(String));
    });
  });
});
