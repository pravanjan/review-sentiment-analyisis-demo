package com.anywhereworks.reviews.realtime;

import com.anywhereworks.reviews.analysis.Events;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Pushes per-account events to connected dashboards over Server-Sent Events. */
@Component
public class SseHub {

    private static final Logger log = LoggerFactory.getLogger(SseHub.class);
    private final Map<Long, Set<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long accountId) {
        SseEmitter emitter = new SseEmitter(0L); // no server-side timeout; heartbeat detects dead clients
        Set<SseEmitter> set = emitters.computeIfAbsent(accountId, k -> ConcurrentHashMap.newKeySet());
        set.add(emitter);
        Runnable remove = () -> set.remove(emitter);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(e -> remove.run());
        send(emitter, set, "connected", Map.of("accountId", accountId));
        return emitter;
    }

    @TransactionalEventListener
    public void onReviewCreated(Events.ReviewCreated e) {
        broadcast(e.accountId(), "review-created", e);
    }

    @EventListener
    public void onAnalysisCompleted(Events.AnalysisCompleted e) {
        broadcast(e.accountId(), "analysis-completed", e);
    }

    @EventListener
    public void onInsightsUpdated(Events.InsightsUpdated e) {
        broadcast(e.accountId(), "insights-updated", e);
    }

    @Scheduled(fixedRate = 20_000)
    public void heartbeat() {
        emitters.forEach((acc, set) -> set.forEach(em -> {
            try {
                em.send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException ex) {
                set.remove(em);
            }
        }));
    }

    private void broadcast(Long accountId, String name, Object data) {
        Set<SseEmitter> set = emitters.get(accountId);
        if (set == null) return;
        set.forEach(em -> send(em, set, name, data));
    }

    private void send(SseEmitter em, Set<SseEmitter> set, String name, Object data) {
        try {
            synchronized (em) { // SseEmitter is not safe for concurrent sends
                em.send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
            }
        } catch (IOException | IllegalStateException ex) {
            log.debug("Dropping SSE client: {}", ex.toString());
            set.remove(em);
        }
    }
}
