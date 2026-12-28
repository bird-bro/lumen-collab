package org.birdbro.lumen.endo.station.controller;

import java.util.List;

import io.swagger.annotations.ApiOperation;

import org.birdbro.lumen.feign.system.RoomSummaryDto;
import org.birdbro.lumen.core.station.service.StationRoomService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Room directory scoped by the ENDO department binding.
 *
 * @author birdbro
 */
@RestController
@RequestMapping("/api/v1/endo")
public class StationRoomController {

    private final StationRoomService stationRoomService;

    public StationRoomController(StationRoomService stationRoomService) {
        this.stationRoomService = stationRoomService;
    }

    @ApiOperation("站内检查室目录（本站科室启用房间，id 升序）")
    @PreAuthorize("hasAuthority('endo:order:create')")
    @GetMapping("/rooms")
    public List<RoomSummaryDto> rooms() {
        return stationRoomService.listStationRooms();
    }
}
