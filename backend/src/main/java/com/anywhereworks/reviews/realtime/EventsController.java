package com.anywhereworks.reviews.realtime;

import com.anywhereworks.reviews.auth.AuthInterceptor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
public class EventsController {

    private final SseHub hub;

    public EventsController(SseHub hub) {
        this.hub = hub;
    }

    /** Browser EventSource cannot set headers, so this endpoint accepts ?token=... (see AuthInterceptor). */
    @GetMapping(path = "/api/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(@RequestAttribute(AuthInterceptor.ACCOUNT_ID_ATTR) Long accountId) {
        return hub.subscribe(accountId);
    }
}
