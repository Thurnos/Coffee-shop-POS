package com.brewpos.service;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Pushes events to every connected screen (cashier, barista display, kitchen display)
 * using Server-Sent Events. Browsers reconnect automatically if the Wi-Fi drops.
 */
@Component
public class EventBroadcaster {
    private final List<SseEmitter> clients = new CopyOnWriteArrayList<>();

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(0L);             // no server-side timeout
        clients.add(emitter);
        emitter.onCompletion(() -> clients.remove(emitter));
        emitter.onTimeout(() -> clients.remove(emitter));
        emitter.onError(e -> clients.remove(emitter));
        try {
            emitter.send(SseEmitter.event().name("hello").data("connected"));
        } catch (IOException e) {
            clients.remove(emitter);
        }
        return emitter;
    }

    /** Sends the event after the surrounding transaction commits, so screens never see unsaved data. */
    public void publishAfterCommit(String eventName, Object payload) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { publish(eventName, payload); }
            });
        } else {
            publish(eventName, payload);
        }
    }

    private void publish(String eventName, Object payload) {
        for (SseEmitter c : clients) {
            try {
                c.send(SseEmitter.event().name(eventName).data(payload));
            } catch (Exception e) {
                clients.remove(c);
            }
        }
    }
}
