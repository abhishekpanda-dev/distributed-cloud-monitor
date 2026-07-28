import { Client, type IMessage, type StompSubscription } from "@stomp/stompjs";
import { WS_URL } from "./config";
import type { AlertEvent, HeartbeatEvent, StatusEvent } from "./types";

export interface RealtimeHandlers {
  heartbeat: (event: HeartbeatEvent) => void;
  alert: (event: AlertEvent) => void;
  status: (event: StatusEvent) => void;
  connection?: (connected: boolean) => void;
}

export function connectRealtime(token: string, handlers: RealtimeHandlers) {
  const subscriptions: StompSubscription[] = [];
  const parse = <T,>(handler: (event: T) => void) => (message: IMessage) => handler(JSON.parse(message.body));
  const client = new Client({
    brokerURL: WS_URL,
    connectHeaders: { Authorization: `Bearer ${token}` },
    reconnectDelay: 5000,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
    onConnect: () => {
      handlers.connection?.(true);
      subscriptions.push(
        client.subscribe("/topic/heartbeats", parse(handlers.heartbeat)),
        client.subscribe("/topic/alerts", parse(handlers.alert)),
        client.subscribe("/topic/server-status", parse(handlers.status))
      );
    },
    onWebSocketClose: () => handlers.connection?.(false),
    onStompError: () => handlers.connection?.(false)
  });
  client.activate();
  return () => {
    subscriptions.forEach((subscription) => subscription.unsubscribe());
    void client.deactivate();
  };
}
