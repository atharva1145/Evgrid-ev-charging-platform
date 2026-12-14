package com.evgrid.common.events;

public final class KafkaTopics {
    private KafkaTopics() {}

    public static final String STATION_EVENTS = "evgrid.station.events";
    public static final String BOOKING_EVENTS = "evgrid.booking.events";
    public static final String SESSION_TELEMETRY = "evgrid.session.telemetry";
    public static final String SESSION_EVENTS = "evgrid.session.events";
    public static final String PAYMENT_EVENTS = "evgrid.payment.events";
    public static final String NOTIFICATIONS = "evgrid.notifications";
}
