package org.birdbro.lumen.core.station;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;

import org.junit.jupiter.api.Test;

import org.birdbro.common.core.R;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.core.KernelIntegrationTestBase;
import org.birdbro.lumen.core.station.dto.RegistrationCreateRequest;
import org.birdbro.lumen.core.station.service.RegistrationOrderService;
import org.birdbro.lumen.core.station.service.StationRoomService;
import org.birdbro.lumen.feign.patient.PatientApi;
import org.birdbro.lumen.feign.system.RoomDetailDto;
import org.birdbro.lumen.feign.system.RoomSummaryDto;
import org.birdbro.lumen.feign.system.SystemRoomApi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The unbound-station fail-closed proof (workstation-station-kernel-sev task 1.1;
 * specs station-kernel "Department Registration Descriptor" - Missing binding refuses
 * instead of guessing). The {@code StationRegistrationDescriptor} mock answers a NULL
 * department id - the unbound deployment:
 *
 * <ol>
 *   <li>the room directory answers EMPTY and never calls the room service (no
 *       implicit department is ever substituted);</li>
 *   <li>order creation is refused 检查室不存在或未启用 with NOTHING persisted - the
 *       patient registry port is never reached (the refusal precedes the port).</li>
 * </ol>
 *
 * <p>The context carries NO {@code StationRegistrationExtPort} implementation - the
 * no-extension host rides the same flow (the omit-the-seam scenario), so a refusal
 * here is the descriptor's alone.</p>
 *
 * <p>RED evidence (task 1.1): the station services arrive with the task-2.x move -
 * until then the test sources do not compile, the designed failing-first signal.</p>
 *
 * @author birdbro
 */
class StationDescriptorFailClosedTests extends KernelIntegrationTestBase {

    @Autowired
    private StationRoomService stationRoomService;
    @Autowired
    private RegistrationOrderService registrationOrderService;

    @Test
    void unboundDescriptorAnswersEmptyRoomDirectoryWithoutCallingIt() {
        List<RoomSummaryDto> rooms = stationRoomService.listStationRooms();
        assertTrue(rooms.isEmpty(), "an unbound station answers an empty room directory");
        verifyNoInteractions(systemRoomApi);
        verifyNoInteractions(systemDepartmentApi);
    }

    @Test
    void unboundDescriptorRefusesOrderCreationWithoutGuessing() {
        RoomDetailDto foreignRoom = RoomDetailDto.builder()
                .id(1).did(5).enable(1).build();
        when(systemRoomApi.getInternalRoom(1)).thenReturn(R.ofSuccess(foreignRoom));

        RegistrationCreateRequest request = new RegistrationCreateRequest();
        request.setRoomId(1);

        BusinessException refused = assertThrows(BusinessException.class,
                () -> registrationOrderService.create(request));
        assertTrue(refused.getMsg().contains("检查室不存在或未启用"),
                "the refusal surfaces the house message detail");

        // nothing was resolved or persisted anywhere - the patient registry port is
        // never reached on a refused create
        verifyNoInteractions(patientApi);
    }
}
