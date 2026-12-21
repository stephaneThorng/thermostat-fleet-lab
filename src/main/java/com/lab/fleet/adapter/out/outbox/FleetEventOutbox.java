package com.lab.fleet.adapter.out.outbox;

import com.lab.fleet.domain.event.DeviceActivated;
import com.lab.fleet.domain.event.DeviceStatusChanged;
import com.lab.fleet.domain.event.FleetEvent;
import com.lab.fleet.domain.event.SetpointChanged;
import com.lab.fleet.domain.port.EventOutboxPort;
import com.lab.shared.outbox.Outbox;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes each event of the Fleet context into the outbox table. The JSON is a published contract: it comes from a
 * dedicated record, never from the domain event as is (ARCH-004). Not named JpaEventOutbox like Installation's: both
 * would get the bean name "jpaEventOutbox", and Spring refuses two beans with one name.
 */
@Component
class FleetEventOutbox implements EventOutboxPort {

    static final String AGGREGATE_TYPE = "Device";

    private final Outbox outbox;
    private final JsonMapper jsonMapper;

    FleetEventOutbox(Outbox outbox, JsonMapper jsonMapper) {
        this.outbox = outbox;
        this.jsonMapper = jsonMapper;
        outbox.declareEventTypes(
                DeviceActivatedPayload.EVENT_TYPE,
                SetpointChangedPayload.EVENT_TYPE,
                DeviceStatusChangedPayload.EVENT_TYPE);
    }

    /** MANDATORY: without the use case transaction, the device and its event could diverge. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(FleetEvent event) {
        switch (event) {
            case DeviceActivated activated ->
                outbox.append(
                        AGGREGATE_TYPE,
                        activated.deviceId().value(),
                        DeviceActivatedPayload.EVENT_TYPE,
                        jsonMapper.writeValueAsString(DeviceActivatedPayload.of(activated)),
                        activated.activatedAt());
            case SetpointChanged changed ->
                outbox.append(
                        AGGREGATE_TYPE,
                        changed.deviceId().value(),
                        SetpointChangedPayload.EVENT_TYPE,
                        jsonMapper.writeValueAsString(SetpointChangedPayload.of(changed)),
                        changed.changedAt());
            case DeviceStatusChanged changed ->
                outbox.append(
                        AGGREGATE_TYPE,
                        changed.deviceId().value(),
                        DeviceStatusChangedPayload.EVENT_TYPE,
                        jsonMapper.writeValueAsString(DeviceStatusChangedPayload.of(changed)),
                        changed.changedAt());
        }
    }
}
