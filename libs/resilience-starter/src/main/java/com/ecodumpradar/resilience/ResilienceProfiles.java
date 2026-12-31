package com.ecodumpradar.resilience;

public final class ResilienceProfiles {

    public static final String SYNC_EXTERNAL_API = "syncExternalApi";
    public static final String SYNC_INTERNAL_RPC = "syncInternalRpc";
    public static final String ASYNC_BROKER_CONSUMER = "asyncBrokerConsumer";

    private ResilienceProfiles() {}
}
