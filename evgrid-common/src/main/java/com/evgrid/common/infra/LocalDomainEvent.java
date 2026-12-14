package com.evgrid.common.infra;

public record LocalDomainEvent(String topic, String key, Object payload) {}
