package com.hiresphere.outbox;


public interface OutboxEventHandler {

    boolean supports(String eventType);

    void handle(OutboxEvent event) throws Exception;
}
