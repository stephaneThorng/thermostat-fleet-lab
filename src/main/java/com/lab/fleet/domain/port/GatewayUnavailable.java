package com.lab.fleet.domain.port;

/** The gateway failed too often lately and is not called until it recovers (circuit breaker open). */
public final class GatewayUnavailable extends RuntimeException {

    public GatewayUnavailable(Throwable cause) {
        super("the thermostat gateway is unavailable", cause);
    }
}
