package com.smartbridge.websocket;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.BinaryWebSocketHandler;

@Component
public class RelayWebSocketHandler extends BinaryWebSocketHandler {

    private static final Logger log =
            LoggerFactory.getLogger(RelayWebSocketHandler.class);

    private final ConcurrentHashMap<Long, SessionPair> sessions =
            new ConcurrentHashMap<>();

    private static class SessionPair {
        WebSocketSession host;
        WebSocketSession receiver;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Long requestId = getRequestId(session);
        String side = (String) session.getAttributes().get("side");

        if (requestId == null || side == null) {
            closeQuietly(session, CloseStatus.POLICY_VIOLATION);
            return;
        }

        AtomicBoolean duplicate = new AtomicBoolean(false);

        SessionPair pair = sessions.compute(requestId, (id, current) -> {
            if (current == null) {
                current = new SessionPair();
            }

            synchronized (current) {
                if ("HOST".equals(side)) {
                    if (current.host != null && current.host.isOpen()) {
                        duplicate.set(true);
                    } else {
                        current.host = session;
                    }
                } else if ("RECEIVER".equals(side)) {
                    if (current.receiver != null && current.receiver.isOpen()) {
                        duplicate.set(true);
                    } else {
                        current.receiver = session;
                    }
                } else {
                    duplicate.set(true);
                }
            }

            return current;
        });

        if (duplicate.get()) {
            log.warn("Duplicate WebSocket rejected: requestId={}, side={}",
                    requestId, side);
            closeQuietly(session, CloseStatus.POLICY_VIOLATION);
            return;
        }

        synchronized (pair) {
            log.info("WebSocket connected: requestId={}, side={}",
                    requestId, side);

            if (pair.host != null && pair.receiver != null) {
                log.info("Host and Receiver paired: requestId={}", requestId);
            }
        }
    }

    @Override
    protected void handleBinaryMessage(
            WebSocketSession session,
            BinaryMessage message) {

        Long requestId = getRequestId(session);

        if (requestId == null) {
            closeQuietly(session, CloseStatus.POLICY_VIOLATION);
            return;
        }

        SessionPair pair = sessions.get(requestId);

        if (pair == null) {
            log.warn("No session pair: requestId={}", requestId);
            return;
        }

        synchronized (pair) {
            WebSocketSession peer;

            if (session == pair.host) {
                peer = pair.receiver;
            } else if (session == pair.receiver) {
                peer = pair.host;
            } else {
                return;
            }

            if (peer == null || !peer.isOpen()) {
                log.warn("Peer not connected: requestId={}", requestId);
                return;
            }

            try {
                BinaryMessage forwarded =
                        new BinaryMessage(message.getPayload().asReadOnlyBuffer());

                peer.sendMessage(forwarded);

                log.info("Binary data forwarded: requestId={}, bytes={}",
                        requestId, message.getPayloadLength());

            } catch (IOException | IllegalStateException e) {
                log.error("Relay send failed: requestId={}", requestId, e);
                closePair(requestId, pair);
            }
        }
    }

    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {

        Long requestId = getRequestId(session);

        if (requestId == null) {
            return;
        }

        SessionPair pair = sessions.get(requestId);

        if (pair == null) {
            return;
        }

        WebSocketSession peer = null;
        boolean registeredSession = false;

        synchronized (pair) {
            if (session == pair.host) {
                pair.host = null;
                peer = pair.receiver;
                registeredSession = true;
            } else if (session == pair.receiver) {
                pair.receiver = null;
                peer = pair.host;
                registeredSession = true;
            }

            if (!registeredSession) {
                return;
            }

            sessions.remove(requestId, pair);
        }

        log.info("WebSocket disconnected: requestId={}, status={}",
                requestId, status);

        if (peer != null && peer.isOpen()) {
            closeQuietly(peer, CloseStatus.GOING_AWAY);
        }
    }

    private void closePair(Long requestId, SessionPair pair) {
        sessions.remove(requestId, pair);

        synchronized (pair) {
            closeQuietly(pair.host, CloseStatus.SERVER_ERROR);
            closeQuietly(pair.receiver, CloseStatus.SERVER_ERROR);

            pair.host = null;
            pair.receiver = null;
        }
    }

    private Long getRequestId(WebSocketSession session) {
        Object value = session.getAttributes().get("requestId");

        if (value instanceof Number) {
            return ((Number) value).longValue();
        }

        if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }

        return null;
    }

    private void closeQuietly(WebSocketSession session, CloseStatus status) {
        if (session == null || !session.isOpen()) {
            return;
        }

        try {
            session.close(status);
        } catch (IOException e) {
            log.warn("WebSocket close failed", e);
        }
    }
}
