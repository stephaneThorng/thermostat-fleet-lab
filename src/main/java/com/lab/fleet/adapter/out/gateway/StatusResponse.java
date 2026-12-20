package com.lab.fleet.adapter.out.gateway;

import org.jspecify.annotations.Nullable;

/** Body of {@code GET /devices/{serialNumber}/status}: what the gateway sends, checked before use. */
record StatusResponse(@Nullable String status) {}
