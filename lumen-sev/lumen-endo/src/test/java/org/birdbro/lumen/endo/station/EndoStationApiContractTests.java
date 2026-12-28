package org.birdbro.lumen.endo.station;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.birdbro.lumen.endo.EndoApiTestBase;
import org.birdbro.lumen.feign.patient.PatientLookupResult;
import org.birdbro.lumen.feign.system.RoomSummaryDto;
import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.station.dto.RegistrationCreateResult;
import org.birdbro.lumen.core.station.dto.RegistrationOrderView;
import org.birdbro.lumen.core.station.dto.SlotConfigView;
import org.birdbro.lumen.core.station.dto.SlotOptionsView;
import org.birdbro.lumen.core.station.service.RegistrationOrderService;
import org.birdbro.lumen.core.station.service.SlotConfigService;
import org.birdbro.lumen.core.station.service.StationRoomService;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Host-seam parity: ENDO paths and permissions delegate to kernel services, while a
 * permission-less authenticated caller is denied before touching any service.
 *
 * @author birdbro
 */
@SpringBootTest
@AutoConfigureMockMvc
class EndoStationApiContractTests extends EndoApiTestBase {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private RegistrationOrderService registrationOrderService;

    @MockBean
    private SlotConfigService slotConfigService;

    @MockBean
    private StationRoomService stationRoomService;

    @Test
    void resolveMirrorsTheLookupEnvelope() throws Exception {
        String token = mintToken("endo:order:create");
        when(registrationOrderService.resolveLookup(ArgumentMatchers.any()))
                .thenReturn(PatientLookupResult.builder()
                        .result(PatientLookupResult.RESULT_NONE).build());
        mockMvc.perform(auth(post("/api/v1/endo/patients/resolve"), token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("200"))
                .andExpect(jsonPath("$.data.result").value("NONE"));
    }

    @Test
    void createDelegatesToTheKernelAndReturnsTheIssuedOrder() throws Exception {
        String token = mintToken("endo:order:create");
        when(registrationOrderService.create(ArgumentMatchers.any()))
                .thenReturn(RegistrationCreateResult.builder().orderId(1)
                        .accessionNo("ENDO-1").status(ExamOrderStatus.REGISTERED).build());
        mockMvc.perform(auth(post("/api/v1/endo/orders"), token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("200"))
                .andExpect(jsonPath("$.data.accessionNo").value("ENDO-1"));
    }

    @Test
    void pageAndStatusCountsDelegateWithTheSharedSemantics() throws Exception {
        String token = mintToken("endo:order:list");
        Page<RegistrationOrderView> page = new Page<>(1, 20);
        page.setRecords(List.of(new RegistrationOrderView()));
        page.setTotal(1);
        when(registrationOrderService.page(ArgumentMatchers.any())).thenReturn(page);
        Map<String, Long> counts = new HashMap<>();
        counts.put("REGISTERED", 2L);
        when(registrationOrderService.statusCounts(ArgumentMatchers.any())).thenReturn(counts);
        mockMvc.perform(auth(get("/api/v1/endo/orders"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));
        mockMvc.perform(auth(get("/api/v1/endo/orders/status-counts"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.REGISTERED").value(2));
    }

    @Test
    void slotOptionsReportUnconfiguredFailClosed() throws Exception {
        String token = mintToken("endo:order:create");
        when(registrationOrderService.slotOptions("2026-12-28", "ENDO"))
                .thenReturn(SlotOptionsView.builder().configured(false)
                        .slots(Collections.emptyList()).build());
        mockMvc.perform(auth(get("/api/v1/endo/orders/slot-options"), token)
                        .param("date", "2026-12-28").param("modality", "ENDO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.configured").value(false))
                .andExpect(jsonPath("$.data.slots").isEmpty());
    }

    @Test
    void amendDelegatesAndReturnsTheRefreshedView() throws Exception {
        String token = mintToken("endo:order:update");
        when(registrationOrderService.amendOrder(ArgumentMatchers.eq(7), ArgumentMatchers.any()))
                .thenReturn(new RegistrationOrderView());
        mockMvc.perform(auth(put("/api/v1/endo/orders/7"), token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("200"));
    }

    @Test
    void cancelDelegatesToTheKernelStateMachine() throws Exception {
        String token = mintToken("endo:order:cancel");
        when(registrationOrderService.cancel(7, "patient cancel"))
                .thenReturn(ExamOrderStatus.CANCELLED);
        mockMvc.perform(auth(post("/api/v1/endo/orders/7/cancel"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"patient cancel\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("CANCELLED"));
    }

    @Test
    void slotConfigCrudDelegatesToTheKernel() throws Exception {
        String token = mintToken("setting:slot:list", "setting:slot:create",
                "setting:slot:update", "setting:slot:delete");
        SlotConfigView view = SlotConfigView.builder().id(1).modality("ENDO")
                .granularityMinutes(30).slotCapacity(4).build();
        when(slotConfigService.list()).thenReturn(List.of(view));
        when(slotConfigService.create(ArgumentMatchers.any())).thenReturn(view);
        when(slotConfigService.update(ArgumentMatchers.eq(1), ArgumentMatchers.any()))
                .thenReturn(view);
        mockMvc.perform(auth(get("/api/v1/endo/slot-configs"), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(1));
        mockMvc.perform(auth(post("/api/v1/endo/slot-configs"), token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.modality").value("ENDO"));
        mockMvc.perform(auth(put("/api/v1/endo/slot-configs/1"), token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(1));
        mockMvc.perform(auth(delete("/api/v1/endo/slot-configs/1"), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value("204"));
        verify(slotConfigService).delete(1);
    }

    @Test
    void roomsServeTheBoundDepartmentThroughTheKernel() throws Exception {
        String token = mintToken("endo:order:create");
        when(stationRoomService.listStationRooms()).thenReturn(List.of(
                RoomSummaryDto.builder().id(832).name("内镜-1").build()));
        mockMvc.perform(auth(get("/api/v1/endo/rooms"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(832))
                .andExpect(jsonPath("$.data[0].name").value("内镜-1"));
    }

    @Test
    void everyEndpointDeniesAPermissionlessCaller() throws Exception {
        String token = mintToken();
        assertDenied(auth(post("/api/v1/endo/patients/resolve"), token)
                .contentType(MediaType.APPLICATION_JSON).content("{}"));
        assertDenied(auth(post("/api/v1/endo/orders"), token)
                .contentType(MediaType.APPLICATION_JSON).content("{}"));
        assertDenied(auth(get("/api/v1/endo/orders"), token));
        assertDenied(auth(get("/api/v1/endo/orders/status-counts"), token));
        assertDenied(auth(get("/api/v1/endo/orders/slot-options"), token)
                .param("date", "2026-12-28").param("modality", "ENDO"));
        assertDenied(auth(put("/api/v1/endo/orders/7"), token)
                .contentType(MediaType.APPLICATION_JSON).content("{}"));
        assertDenied(auth(post("/api/v1/endo/orders/7/cancel"), token)
                .contentType(MediaType.APPLICATION_JSON).content("{}"));
        assertDenied(auth(get("/api/v1/endo/slot-configs"), token));
        assertDenied(auth(post("/api/v1/endo/slot-configs"), token)
                .contentType(MediaType.APPLICATION_JSON).content("{}"));
        assertDenied(auth(put("/api/v1/endo/slot-configs/1"), token)
                .contentType(MediaType.APPLICATION_JSON).content("{}"));
        assertDenied(auth(delete("/api/v1/endo/slot-configs/1"), token));
        assertDenied(auth(get("/api/v1/endo/rooms"), token));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder auth(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            String token) {
        return request.header("Authorization", "Bearer " + token);
    }

    private void assertDenied(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request)
            throws Exception {
        mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("A0301"));
    }
}
