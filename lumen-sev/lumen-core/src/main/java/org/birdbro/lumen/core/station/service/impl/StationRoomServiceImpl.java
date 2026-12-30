package org.birdbro.lumen.core.station.service.impl;

import java.util.Collections;
import java.util.List;

import org.birdbro.lumen.feign.system.RoomSummaryDto;
import org.birdbro.lumen.core.station.StationDepartmentResolver;
import org.birdbro.lumen.core.station.StationRegistrationDescriptor;
import org.birdbro.lumen.feign.system.SystemRoomApi;
import org.birdbro.lumen.core.station.service.StationRoomService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * {@link StationRoomService} implementation (us-order-exam-room-sev task 3.2, moved
 * into the shared station kernel by workstation-station-kernel-sev): the
 * adapter call rides the Sentinel split fallback (list → empty, the recorded
 * degradation); this layer only scopes by the station binding and null-guards the
 * envelope - the fail-closed posture lives at BOTH ends (empty list here, the create
 * refusal in the registration path).
 *
 * @author birdbro
 */
@Service
public class StationRoomServiceImpl implements StationRoomService {

    private static final Logger log = LoggerFactory.getLogger(StationRoomServiceImpl.class);

    private final StationRegistrationDescriptor descriptor;
    private final SystemRoomApi systemRoomApi;

    /** Field injection preserves the additive constructor contract for existing tests. */
    @Autowired
    private StationDepartmentResolver departmentResolver;

    @Autowired
    public StationRoomServiceImpl(StationRegistrationDescriptor descriptor,
            SystemRoomApi systemRoomApi) {
        this.descriptor = descriptor;
        this.systemRoomApi = systemRoomApi;
    }

    @Override
    public List<RoomSummaryDto> listStationRooms() {
        Long depId = resolveDepartmentId();
        if (depId == null) {
            // the unbound station: no department = no rooms (fail closed, the config
            // error is loud in the log - the desk sees the empty Select + message)
            log.error("the station department descriptor is NOT bound - the room directory "
                    + "answers empty and order creation will be refused");
            return Collections.emptyList();
        }
        List<RoomSummaryDto> rooms = systemRoomApi.listInternal(depId.intValue()).getData();
        return rooms == null ? Collections.emptyList() : rooms;
    }

    /** Code-first resolution; a null resolver preserves the old ID-only unit-contract. */
    private Long resolveDepartmentId() {
        if (departmentResolver != null) {
            return departmentResolver.resolve(descriptor).orElse(null);
        }
        return descriptor.getDepartmentId();
    }
}
