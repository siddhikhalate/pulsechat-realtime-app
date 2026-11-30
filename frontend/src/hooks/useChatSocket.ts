import { Client, type StompSubscription } from '@stomp/stompjs';
import { useCallback, useEffect, useRef, useState } from 'react';
import { getWsBaseUrl } from '../services/api';
import type { ChatMessage, ConnectionState, PresenceEvent, TypingEvent } from '../types/chat';

interface UseChatSocketOptions {
  token: string | null;
  roomIds: number[];
  activeRoomId: number | null;
  onMessage: (msg: ChatMessage) => void;
  onPresence: (event: PresenceEvent) => void;
  onTyping: (event: TypingEvent) => void;
  onReconnected?: () => void;
}

export function useChatSocket({
  token,
  roomIds,
  activeRoomId,
  onMessage,
  onPresence,
  onTyping,
  onReconnected,
}: UseChatSocketOptions) {
  const [connectionState, setConnectionState] = useState<ConnectionState>('disconnected');
  const clientRef = useRef<Client | null>(null);
  const roomSubsRef = useRef<Map<number, StompSubscription>>(new Map());
  const typingSubRef = useRef<StompSubscription | null>(null);
  const hasConnectedOnceRef = useRef(false);

  const callbacksRef = useRef({ onMessage, onPresence, onTyping, onReconnected });
  callbacksRef.current = { onMessage, onPresence, onTyping, onReconnected };

  const roomIdsRef = useRef(roomIds);
  roomIdsRef.current = roomIds;

  const activeRoomIdRef = useRef(activeRoomId);
  activeRoomIdRef.current = activeRoomId;

  const syncRoomSubscriptions = useCallback((client: Client, ids: number[]) => {
    if (!client.connected) return;
    const wanted = new Set(ids);

    // Unsubscribe from rooms no longer in list
    for (const [roomId, sub] of roomSubsRef.current.entries()) {
      if (!wanted.has(roomId)) {
        sub.unsubscribe();
        roomSubsRef.current.delete(roomId);
      }
    }

    // Subscribe to newly added rooms
    for (const roomId of ids) {
      if (!roomSubsRef.current.has(roomId)) {
        const sub = client.subscribe(`/topic/rooms.${roomId}`, (frame) => {
          const msg = JSON.parse(frame.body) as ChatMessage;
          callbacksRef.current.onMessage(msg);
        });
        roomSubsRef.current.set(roomId, sub);
      }
    }
  }, []);

  const syncTypingSubscription = useCallback((client: Client, roomId: number | null) => {
    typingSubRef.current?.unsubscribe();
    typingSubRef.current = null;
    if (!client.connected || roomId === null) return;

    typingSubRef.current = client.subscribe(`/topic/rooms.${roomId}.typing`, (frame) => {
      const event = JSON.parse(frame.body) as TypingEvent;
      callbacksRef.current.onTyping(event);
    });
  }, []);

  useEffect(() => {
    if (!token) {
      setConnectionState('disconnected');
      return;
    }

    setConnectionState('reconnecting');
    hasConnectedOnceRef.current = false;

    const client = new Client({
      brokerURL: getWsBaseUrl(),
      connectHeaders: {
        Authorization: `Bearer ${token}`,
      },
      reconnectDelay: 3000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      onConnect: () => {
        setConnectionState('connected');
        client.subscribe('/topic/presence', (frame) => {
          const event = JSON.parse(frame.body) as PresenceEvent;
          callbacksRef.current.onPresence(event);
        });

        roomSubsRef.current.clear();
        syncRoomSubscriptions(client, roomIdsRef.current);
        syncTypingSubscription(client, activeRoomIdRef.current);

        if (hasConnectedOnceRef.current) {
          callbacksRef.current.onReconnected?.();
        }
        hasConnectedOnceRef.current = true;
      },
      onWebSocketClose: () => {
        setConnectionState('reconnecting');
      },
      onStompError: () => {
        setConnectionState('reconnecting');
      },
    });

    client.activate();
    clientRef.current = client;

    // Periodic Redis presence TTL heartbeat every 25 seconds
    const heartbeatTimer = window.setInterval(() => {
      if (client.connected) {
        client.publish({ destination: '/app/presence.ping', body: '{}' });
      }
    }, 25000);

    return () => {
      window.clearInterval(heartbeatTimer);
      roomSubsRef.current.clear();
      typingSubRef.current = null;
      client.deactivate();
      clientRef.current = null;
      setConnectionState('disconnected');
    };
  }, [token, syncRoomSubscriptions, syncTypingSubscription]);

  useEffect(() => {
    if (clientRef.current) {
      syncRoomSubscriptions(clientRef.current, roomIds);
    }
  }, [roomIds, syncRoomSubscriptions]);

  useEffect(() => {
    if (clientRef.current) {
      syncTypingSubscription(clientRef.current, activeRoomId);
    }
  }, [activeRoomId, syncTypingSubscription]);

  const sendMessage = useCallback((roomId: number, content: string, clientMessageId: string): boolean => {
    const client = clientRef.current;
    if (!client || !client.connected) return false;
    client.publish({
      destination: '/app/chat.send',
      body: JSON.stringify({ roomId, content, clientMessageId }),
    });
    return true;
  }, []);

  const sendTyping = useCallback((roomId: number, typing: boolean) => {
    const client = clientRef.current;
    if (!client || !client.connected) return;
    client.publish({
      destination: '/app/chat.typing',
      body: JSON.stringify({ roomId, typing }),
    });
  }, []);

  return { connectionState, sendMessage, sendTyping };
}
