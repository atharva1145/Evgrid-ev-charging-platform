package com.evgrid.common.infra;

public interface EventPublisher {
    void publish(String topic, String key, Object payload);
}
