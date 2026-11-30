import {
  ChevronUp,
  LogOut,
  Menu,
  MessageSquare,
  Search,
  Send,
  UserPlus,
  Users,
  Wifi,
  WifiOff,
  X,
} from 'lucide-react';
import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent } from 'react';
import { AddMemberModal } from '../components/AddMemberModal';
import { GroupModal } from '../components/GroupModal';
import { useAuth } from '../context/AuthContext';
import { useChatSocket } from '../hooks/useChatSocket';
import { extractErrorMessage, roomApi, userApi } from '../services/api';
import type { ChatMessage, ChatRoom, PresenceEvent, TypingEvent, User } from '../types/chat';

export function ChatPage() {
  const { user, token, logout } = useAuth();

  const [rooms, setRooms] = useState<ChatRoom[]>([]);
  const [directoryUsers, setDirectoryUsers] = useState<User[]>([]);
  const [onlineUserIds, setOnlineUserIds] = useState<Set<number>>(new Set());
  const [activeRoomId, setActiveRoomId] = useState<number | null>(null);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [page, setPage] = useState(0);
  const [hasNextPage, setHasNextPage] = useState(false);
  const [loadingRooms, setLoadingRooms] = useState(true);
  const [loadingMessages, setLoadingMessages] = useState(false);
  const [loadingOlder, setLoadingOlder] = useState(false);
  const [errorBanner, setErrorBanner] = useState<string | null>(null);

  const [searchQuery, setSearchQuery] = useState('');
  const [searchResults, setSearchResults] = useState<User[]>([]);
  const [draft, setDraft] = useState('');
  const [typingUsers, setTypingUsers] = useState<Record<number, string>>({});
  const [showGroupModal, setShowGroupModal] = useState(false);
  const [showAddMemberModal, setShowAddMemberModal] = useState(false);
  const [mobileSidebarOpen, setMobileSidebarOpen] = useState(true);

  const bottomRef = useRef<HTMLDivElement | null>(null);
  const typingTimeoutRef = useRef<number | null>(null);
  const activeRoomIdRef = useRef<number | null>(null);
  activeRoomIdRef.current = activeRoomId;

  const activeRoom = useMemo(
    () => rooms.find((r) => r.id === activeRoomId) ?? null,
    [rooms, activeRoomId]
  );

  const roomIds = useMemo(() => rooms.map((r) => r.id), [rooms]);

  const loadInitialData = useCallback(async () => {
    setLoadingRooms(true);
    setErrorBanner(null);
    try {
      const [fetchedRooms, fetchedUsers, onlineIds] = await Promise.all([
        roomApi.list(),
        userApi.search(''),
        userApi.getOnlineUserIds(),
      ]);
      setRooms(fetchedRooms);
      setDirectoryUsers(fetchedUsers);
      setOnlineUserIds(new Set(onlineIds));
      if (fetchedRooms.length > 0 && activeRoomIdRef.current === null) {
        setActiveRoomId(fetchedRooms[0].id);
      }
    } catch (err) {
      setErrorBanner(extractErrorMessage(err, 'Failed to load chat rooms'));
    } finally {
      setLoadingRooms(false);
    }
  }, []);

  useEffect(() => {
    loadInitialData();
  }, [loadInitialData]);

  // Search users live when query changes
  useEffect(() => {
    if (!searchQuery.trim()) {
      setSearchResults([]);
      return;
    }
    const timer = window.setTimeout(async () => {
      try {
        const res = await userApi.search(searchQuery.trim());
        setSearchResults(res);
      } catch {
        setSearchResults([]);
      }
    }, 200);
    return () => window.clearTimeout(timer);
  }, [searchQuery]);

  // Load initial message page when active room changes
  const fetchRoomMessages = useCallback(async (roomId: number) => {
    setLoadingMessages(true);
    setTypingUsers({});
    try {
      const data = await roomApi.getMessages(roomId, 0, 30);
      // Backend returns newest-first for pagination; reverse to render chronologically
      setMessages([...data.content].reverse());
      setPage(0);
      setHasNextPage(data.hasNext);
      await roomApi.markRead(roomId);
      setRooms((prev) => prev.map((r) => (r.id === roomId ? { ...r, unreadCount: 0 } : r)));
    } catch (err) {
      setErrorBanner(extractErrorMessage(err, 'Failed to load messages'));
    } finally {
      setLoadingMessages(false);
      window.setTimeout(() => bottomRef.current?.scrollIntoView({ behavior: 'auto' }), 50);
    }
  }, []);

  useEffect(() => {
    if (activeRoomId !== null) {
      fetchRoomMessages(activeRoomId);
    } else {
      setMessages([]);
    }
  }, [activeRoomId, fetchRoomMessages]);

  const handleLoadOlder = async () => {
    if (!activeRoomId || !hasNextPage || loadingOlder) return;
    setLoadingOlder(true);
    try {
      const nextPage = page + 1;
      const data = await roomApi.getMessages(activeRoomId, nextPage, 30);
      const olderChronological = [...data.content].reverse();
      setMessages((prev) => {
        const seenIds = new Set(prev.map((m) => m.id));
        const uniqueOlder = olderChronological.filter((m) => !seenIds.has(m.id));
        return [...uniqueOlder, ...prev];
      });
      setPage(nextPage);
      setHasNextPage(data.hasNext);
    } finally {
      setLoadingOlder(false);
    }
  };

  const handleIncomingMessage = useCallback(
    (incoming: ChatMessage) => {
      const viewingRoom = activeRoomIdRef.current === incoming.roomId;

      if (viewingRoom) {
        setMessages((prev) => {
          const exists = prev.some(
            (m) =>
              m.id === incoming.id ||
              (incoming.clientMessageId && m.clientMessageId === incoming.clientMessageId)
          );
          if (exists) return prev;
          return [...prev, incoming];
        });
        window.setTimeout(() => bottomRef.current?.scrollIntoView({ behavior: 'smooth' }), 30);
        if (incoming.senderId !== user?.id) {
          roomApi.markRead(incoming.roomId).catch(() => {});
        }
      }

      setRooms((prev) => {
        const updated = prev.map((room) => {
          if (room.id !== incoming.roomId) return room;
          const shouldIncrement = !viewingRoom && incoming.senderId !== user?.id;
          return {
            ...room,
            lastMessage: incoming,
            unreadCount: shouldIncrement ? room.unreadCount + 1 : 0,
          };
        });
        return updated.sort((a, b) => {
          const tA = new Date(a.lastMessage?.createdAt ?? a.createdAt).getTime();
          const tB = new Date(b.lastMessage?.createdAt ?? b.createdAt).getTime();
          return tB - tA;
        });
      });
    },
    [user?.id]
  );

  const handlePresenceEvent = useCallback((event: PresenceEvent) => {
    setOnlineUserIds((prev) => {
      const next = new Set(prev);
      if (event.online) {
        next.add(event.userId);
      } else {
        next.delete(event.userId);
      }
      return next;
    });
  }, []);

  const handleTypingEvent = useCallback(
    (event: TypingEvent) => {
      if (event.userId === user?.id || event.roomId !== activeRoomIdRef.current) return;
      setTypingUsers((prev) => {
        const next = { ...prev };
        if (event.typing) {
          next[event.userId] = event.displayName;
        } else {
          delete next[event.userId];
        }
        return next;
      });
    },
    [user?.id]
  );

  const handleReconnected = useCallback(() => {
    loadInitialData();
    if (activeRoomIdRef.current !== null) {
      fetchRoomMessages(activeRoomIdRef.current);
    }
  }, [loadInitialData, fetchRoomMessages]);

  const { connectionState, sendMessage, sendTyping } = useChatSocket({
    token,
    roomIds,
    activeRoomId,
    onMessage: handleIncomingMessage,
    onPresence: handlePresenceEvent,
    onTyping: handleTypingEvent,
    onReconnected: handleReconnected,
  });

  // Sync presence snapshot after STOMP connects so we never miss our own SessionConnectedEvent
  useEffect(() => {
    if (connectionState !== 'connected' || !user?.id) return;
    userApi
      .getOnlineUserIds()
      .then((ids) => {
        const next = new Set(ids);
        next.add(user.id);
        setOnlineUserIds(next);
      })
      .catch(() => {});
  }, [connectionState, user?.id]);

  const handleSelectRoom = (roomId: number) => {
    setActiveRoomId(roomId);
    setMobileSidebarOpen(false);
  };

  const handleStartDirectChat = async (targetUserId: number) => {
    try {
      const room = await roomApi.openDirect(targetUserId);
      setRooms((prev) => (prev.some((r) => r.id === room.id) ? prev : [room, ...prev]));
      setSearchQuery('');
      setSearchResults([]);
      handleSelectRoom(room.id);
    } catch (err) {
      setErrorBanner(extractErrorMessage(err, 'Could not open direct chat'));
    }
  };

  const handleCreateGroup = async (name: string, memberIds: number[]) => {
    const room = await roomApi.createGroup(name, memberIds);
    setRooms((prev) => [room, ...prev]);
    handleSelectRoom(room.id);
  };

  const handleAddMember = async (userId: number) => {
    if (!activeRoom) return;
    const updated = await roomApi.addMember(activeRoom.id, userId);
    setRooms((prev) => prev.map((r) => (r.id === updated.id ? updated : r)));
  };

  const handleDraftChange = (value: string) => {
    setDraft(value);
    if (!activeRoomId) return;
    sendTyping(activeRoomId, value.trim().length > 0);
    if (typingTimeoutRef.current) {
      window.clearTimeout(typingTimeoutRef.current);
    }
    typingTimeoutRef.current = window.setTimeout(() => {
      if (activeRoomId) sendTyping(activeRoomId, false);
    }, 1800);
  };

  const handleSend = (e: FormEvent) => {
    e.preventDefault();
    if (!activeRoomId || !draft.trim()) return;
    const clientMessageId = crypto.randomUUID();
    const sent = sendMessage(activeRoomId, draft.trim(), clientMessageId);
    if (sent) {
      setDraft('');
      sendTyping(activeRoomId, false);
    } else {
      setErrorBanner('Still reconnecting to live server. Please try again in a moment.');
    }
  };

  const isDirectPartnerOnline = (room: ChatRoom): boolean => {
    if (room.type !== 'DIRECT') return false;
    const partner = room.members.find((m) => m.userId !== user?.id);
    return partner ? onlineUserIds.has(partner.userId) : false;
  };

  const typingText = useMemo(() => {
    const names = Object.values(typingUsers);
    if (names.length === 0) return null;
    if (names.length === 1) return `${names[0]} is typing...`;
    return `${names.join(', ')} are typing...`;
  }, [typingUsers]);

  const addableCandidates = useMemo(() => {
    if (!activeRoom) return [];
    const existingIds = new Set(activeRoom.members.map((m) => m.userId));
    return directoryUsers.filter((u) => !existingIds.has(u.id));
  }, [activeRoom, directoryUsers]);

  return (
    <div className="flex h-screen overflow-hidden bg-slate-950 text-slate-100">
      {/* Sidebar */}
      <aside
        className={`${
          mobileSidebarOpen ? 'flex' : 'hidden'
        } w-full flex-col border-r border-slate-800 bg-slate-900 md:flex md:w-80 lg:w-96`}
      >
        {/* User Profile & Connection Header */}
        <div className="flex items-center justify-between border-b border-slate-800 p-4">
          <div className="flex items-center gap-3">
            <div className="relative flex h-10 w-10 items-center justify-center rounded-full bg-indigo-600 font-semibold text-white">
              {user?.displayName?.charAt(0).toUpperCase()}
              <span className="absolute bottom-0 right-0 h-3 w-3 rounded-full border-2 border-slate-900 bg-emerald-400" />
            </div>
            <div>
              <p className="text-sm font-semibold text-white">{user?.displayName}</p>
              <div className="flex items-center gap-1.5 text-xs">
                {connectionState === 'connected' ? (
                  <span className="flex items-center gap-1 text-emerald-400">
                    <Wifi className="h-3 w-3" /> Live
                  </span>
                ) : (
                  <span className="flex items-center gap-1 text-amber-400">
                    <WifiOff className="h-3 w-3" /> Reconnecting...
                  </span>
                )}
                <span className="text-slate-500">• @{user?.username}</span>
              </div>
            </div>
          </div>
          <button
            type="button"
            onClick={logout}
            title="Sign out"
            className="rounded-lg p-2 text-slate-400 transition hover:bg-slate-800 hover:text-white"
          >
            <LogOut className="h-4 w-4" />
          </button>
        </div>

        {/* Search Users & New Group */}
        <div className="space-y-2 border-b border-slate-800 p-3">
          <div className="relative">
            <Search className="absolute left-3 top-2.5 h-4 w-4 text-slate-500" />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search users to chat..."
              className="w-full rounded-lg border border-slate-700 bg-slate-950 py-2 pl-9 pr-8 text-sm text-white placeholder-slate-500 focus:border-indigo-500 focus:outline-none"
            />
            {searchQuery && (
              <button
                type="button"
                onClick={() => setSearchQuery('')}
                className="absolute right-2.5 top-2.5 text-slate-400 hover:text-white"
              >
                <X className="h-4 w-4" />
              </button>
            )}
          </div>

          <button
            type="button"
            onClick={() => setShowGroupModal(true)}
            className="flex w-full items-center justify-center gap-2 rounded-lg border border-slate-700 bg-slate-800/70 py-2 text-xs font-medium text-slate-200 transition hover:bg-slate-800"
          >
            <Users className="h-3.5 w-3.5 text-indigo-400" />
            New Group Chat
          </button>
        </div>

        {/* Search Results Dropdown or Room List */}
        <div className="flex-1 overflow-y-auto p-2">
          {searchQuery.trim() ? (
            <div className="space-y-1">
              <p className="px-2 py-1 text-xs font-semibold uppercase tracking-wide text-slate-400">
                People
              </p>
              {searchResults.length === 0 ? (
                <p className="px-2 py-3 text-xs text-slate-500">No matching users found.</p>
              ) : (
                searchResults.map((u) => {
                  const online = onlineUserIds.has(u.id);
                  return (
                    <button
                      key={u.id}
                      type="button"
                      onClick={() => handleStartDirectChat(u.id)}
                      className="flex w-full items-center justify-between rounded-xl px-3 py-2.5 text-left transition hover:bg-slate-800"
                    >
                      <div className="flex items-center gap-3">
                        <div className="relative flex h-9 w-9 items-center justify-center rounded-full bg-slate-800 text-sm font-semibold text-indigo-300">
                          {u.displayName.charAt(0).toUpperCase()}
                          <span
                            className={`absolute bottom-0 right-0 h-2.5 w-2.5 rounded-full border-2 border-slate-900 ${
                              online ? 'bg-emerald-400' : 'bg-slate-600'
                            }`}
                          />
                        </div>
                        <div>
                          <p className="text-sm font-medium text-white">{u.displayName}</p>
                          <p className="text-xs text-slate-400">@{u.username}</p>
                        </div>
                      </div>
                      <span className="text-xs text-indigo-400">Chat</span>
                    </button>
                  );
                })
              )}
            </div>
          ) : loadingRooms ? (
            <div className="space-y-2 p-2">
              {[1, 2, 3].map((n) => (
                <div key={n} className="h-14 animate-pulse rounded-xl bg-slate-800/60" />
              ))}
            </div>
          ) : rooms.length === 0 ? (
            <div className="p-6 text-center text-sm text-slate-400">
              Search a user above or create a group to start chatting!
            </div>
          ) : (
            <div className="space-y-1">
              {rooms.map((room) => {
                const active = room.id === activeRoomId;
                const partnerOnline = isDirectPartnerOnline(room);
                return (
                  <button
                    key={room.id}
                    type="button"
                    onClick={() => handleSelectRoom(room.id)}
                    className={`flex w-full items-center justify-between rounded-xl px-3 py-2.5 text-left transition ${
                      active ? 'bg-indigo-600/20 ring-1 ring-indigo-500/40' : 'hover:bg-slate-800/70'
                    }`}
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <div className="relative flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-slate-800 text-sm font-semibold text-slate-200">
                        {room.type === 'GROUP' ? (
                          <Users className="h-4 w-4 text-indigo-400" />
                        ) : (
                          room.name.charAt(0).toUpperCase()
                        )}
                        {room.type === 'DIRECT' && (
                          <span
                            aria-label={partnerOnline ? 'Online' : 'Offline'}
                            className={`absolute bottom-0 right-0 h-2.5 w-2.5 rounded-full border-2 border-slate-900 ${
                              partnerOnline ? 'bg-emerald-400' : 'bg-slate-600'
                            }`}
                          />
                        )}
                      </div>
                      <div className="min-w-0">
                        <p className="truncate text-sm font-semibold text-white">{room.name}</p>
                        <p className="truncate text-xs text-slate-400">
                          {room.lastMessage
                            ? `${room.lastMessage.senderDisplayName}: ${room.lastMessage.content}`
                            : 'No messages yet'}
                        </p>
                      </div>
                    </div>

                    {room.unreadCount > 0 && (
                      <span className="ml-2 shrink-0 rounded-full bg-indigo-500 px-2 py-0.5 text-xs font-bold text-white">
                        {room.unreadCount}
                      </span>
                    )}
                  </button>
                );
              })}
            </div>
          )}
        </div>
      </aside>

      {/* Main Chat Panel */}
      <main className={`${mobileSidebarOpen ? 'hidden md:flex' : 'flex'} flex-1 flex-col bg-slate-950`}>
        {errorBanner && (
          <div className="flex items-center justify-between bg-rose-950/80 px-4 py-2 text-xs text-rose-200">
            <span>{errorBanner}</span>
            <button type="button" onClick={() => setErrorBanner(null)}>
              <X className="h-4 w-4" />
            </button>
          </div>
        )}

        {activeRoom ? (
          <>
            {/* Room Header */}
            <header className="flex items-center justify-between border-b border-slate-800 bg-slate-900/60 px-4 py-3">
              <div className="flex items-center gap-3">
                <button
                  type="button"
                  onClick={() => setMobileSidebarOpen(true)}
                  className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-800 hover:text-white md:hidden"
                >
                  <Menu className="h-5 w-5" />
                </button>
                <div>
                  <h2 className="text-base font-semibold text-white">{activeRoom.name}</h2>
                  <p className="text-xs text-slate-400">
                    {activeRoom.type === 'GROUP'
                      ? `${activeRoom.members.length} members (${activeRoom.members
                          .filter((m) => onlineUserIds.has(m.userId))
                          .length} online)`
                      : isDirectPartnerOnline(activeRoom)
                      ? 'Online'
                      : 'Offline'}
                  </p>
                </div>
              </div>

              {activeRoom.type === 'GROUP' && (
                <button
                  type="button"
                  onClick={() => setShowAddMemberModal(true)}
                  className="flex items-center gap-1.5 rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs font-medium text-slate-200 hover:bg-slate-700"
                >
                  <UserPlus className="h-3.5 w-3.5" />
                  Add Member
                </button>
              )}
            </header>

            {/* Message Feed */}
            <div className="flex-1 overflow-y-auto px-4 py-4">
              {hasNextPage && (
                <div className="mb-4 flex justify-center">
                  <button
                    type="button"
                    onClick={handleLoadOlder}
                    disabled={loadingOlder}
                    className="flex items-center gap-1 rounded-full border border-slate-700 bg-slate-900 px-4 py-1.5 text-xs font-medium text-slate-300 hover:bg-slate-800 disabled:opacity-50"
                  >
                    <ChevronUp className="h-3.5 w-3.5" />
                    {loadingOlder ? 'Loading...' : 'Load older messages'}
                  </button>
                </div>
              )}

              {loadingMessages ? (
                <div className="flex h-full items-center justify-center text-sm text-slate-400">
                  Loading messages...
                </div>
              ) : messages.length === 0 ? (
                <div className="flex h-full flex-col items-center justify-center text-center text-slate-500">
                  <MessageSquare className="mb-2 h-10 w-10 text-slate-700" />
                  <p className="text-sm">No messages yet. Say hello!</p>
                </div>
              ) : (
                <div className="space-y-3">
                  {messages.map((msg) => {
                    const isMine = msg.senderId === user?.id;
                    return (
                      <div key={msg.id} className={`flex ${isMine ? 'justify-end' : 'justify-start'}`}>
                        <div
                          className={`max-w-[78%] rounded-2xl px-4 py-2.5 text-sm shadow ${
                            isMine
                              ? 'rounded-br-sm bg-indigo-600 text-white'
                              : 'rounded-bl-sm border border-slate-800 bg-slate-900 text-slate-100'
                          }`}
                        >
                          {!isMine && (
                            <p className="mb-0.5 text-xs font-semibold text-indigo-300">
                              {msg.senderDisplayName}
                            </p>
                          )}
                          <p className="whitespace-pre-wrap break-words">{msg.content}</p>
                          <p
                            className={`mt-1 text-right text-[10px] ${
                              isMine ? 'text-indigo-200' : 'text-slate-500'
                            }`}
                          >
                            {new Date(msg.createdAt).toLocaleTimeString([], {
                              hour: '2-digit',
                              minute: '2-digit',
                            })}
                          </p>
                        </div>
                      </div>
                    );
                  })}
                  <div ref={bottomRef} />
                </div>
              )}
            </div>

            {/* Typing Indicator */}
            <div className="h-6 px-5 text-xs italic text-indigo-300">
              {typingText ?? ''}
            </div>

            {/* Composer */}
            <form
              onSubmit={handleSend}
              className="flex items-center gap-2 border-t border-slate-800 bg-slate-900/60 p-3"
            >
              <input
                type="text"
                value={draft}
                onChange={(e) => handleDraftChange(e.target.value)}
                placeholder={`Message ${activeRoom.name}...`}
                className="flex-1 rounded-xl border border-slate-700 bg-slate-950 px-4 py-2.5 text-sm text-white placeholder-slate-500 focus:border-indigo-500 focus:outline-none"
              />
              <button
                type="submit"
                disabled={!draft.trim()}
                aria-label="Send message"
                className="flex items-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-medium text-white transition hover:bg-indigo-500 disabled:opacity-40"
              >
                <Send className="h-4 w-4" />
                <span className="hidden sm:inline">Send</span>
              </button>
            </form>
          </>
        ) : (
          <div className="flex flex-1 flex-col items-center justify-center p-6 text-center text-slate-400">
            <MessageSquare className="mb-3 h-12 w-12 text-slate-700" />
            <p className="text-base font-medium text-slate-200">Select a conversation</p>
            <p className="mt-1 text-sm text-slate-500">
              Pick a room on the left or search for a user to start chatting.
            </p>
            <button
              type="button"
              onClick={() => setMobileSidebarOpen(true)}
              className="mt-4 rounded-lg bg-indigo-600 px-4 py-2 text-sm text-white md:hidden"
            >
              Open Conversations
            </button>
          </div>
        )}
      </main>

      {showGroupModal && (
        <GroupModal
          users={directoryUsers.map((u) => ({ ...u, online: onlineUserIds.has(u.id) }))}
          onClose={() => setShowGroupModal(false)}
          onCreate={handleCreateGroup}
        />
      )}

      {showAddMemberModal && activeRoom && (
        <AddMemberModal
          candidates={addableCandidates}
          onClose={() => setShowAddMemberModal(false)}
          onAdd={handleAddMember}
        />
      )}
    </div>
  );
}
