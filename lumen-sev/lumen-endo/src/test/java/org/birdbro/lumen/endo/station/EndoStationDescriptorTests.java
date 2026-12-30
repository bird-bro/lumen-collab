package org.birdbro.lumen.endo.station;

import java.util.List;

import org.junit.jupiter.api.Test;

import org.birdbro.common.core.R;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.feign.system.RoomDetailDto;
import org.birdbro.lumen.feign.system.RoomSummaryDto;
import org.birdbro.lumen.feign.system.SystemRoomApi;
import org.birdbro.lumen.core.station.dto.RegistrationCreateRequest;
import org.birdbro.lumen.core.station.service.impl.RegistrationOrderServiceImpl;
import org.birdbro.lumen.endo.station.config.EndoStationProperties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The descriptor identity and kernel fail-closed posture: an absent department id is
 * never substituted by the host and blocks both room reads and creation.
 *
 * @author birdbro
 */
class EndoStationDescriptorTests {

    @Test
    void descriptorDeclaresEndoIdentityAndOptionalDepartment() {
        EndoStationProperties properties = new EndoStationProperties();
        assertNull(properties.getDepartmentId());
        properties.setDepartmentId(307L);
        assertEquals(307L, properties.getDepartmentId());
        assertEquals("endo", properties.getStationCode());
        assertEquals("ENDO", properties.getModality());
    }

    @Test
    void unboundDepartmentAnswersAnEmptyRoomDirectory() {
        EndoStationProperties properties = new EndoStationProperties();
        SystemRoomApi systemRoomApi = mock(SystemRoomApi.class);
        List<RoomSummaryDto> rooms =
                new org.birdbro.lumen.core.station.service.impl.StationRoomServiceImpl(
                        properties, systemRoomApi, null).listStationRooms();
        assertTrue(rooms.isEmpty());
        verifyNoInteractions(systemRoomApi);
    }

    @Test
    void unboundDepartmentRefusesCreationBeforeAnyRemoteIdentityCall() {
        EndoStationProperties properties = new EndoStationProperties();
        SystemRoomApi systemRoomApi = mock(SystemRoomApi.class);
        when(systemRoomApi.getInternalRoom(832)).thenReturn(R.ofSuccess(
                RoomDetailDto.builder().id(832).did(307).enable(1).name("ENDO room").build()));
        RegistrationCreateRequest request = new RegistrationCreateRequest();
        request.setRoomId(832);
        assertThrows(BusinessException.class,
                () -> new RegistrationOrderServiceImpl(null, null, null, null, null,
                        null, null, null, systemRoomApi, properties, null,
                        null, null, null, null, null)
                        .create(request),
                "creation is refused while the department binding is absent");
    }

    private static void assertTrue(boolean value) {
        org.junit.jupiter.api.Assertions.assertTrue(value);
    }
}
