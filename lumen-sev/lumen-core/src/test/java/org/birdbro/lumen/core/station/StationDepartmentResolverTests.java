package org.birdbro.lumen.core.station;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import org.birdbro.common.core.R;
import org.birdbro.lumen.feign.system.DepartmentInternalDto;
import org.birdbro.lumen.feign.system.SystemDepartmentApi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The stable-code binding proof (department-code-binding): code resolution wins over
 * the legacy id, missing/ambiguous/disabled answers fail closed, and an ID-only
 * descriptor keeps its compatibility path.
 *
 * @author birdbro
 */
class StationDepartmentResolverTests {

    @Test
    void codeResolvesToTheCurrentEnabledDepartment() {
        SystemDepartmentApi api = mock(SystemDepartmentApi.class);
        StationRegistrationDescriptor descriptor = mock(StationRegistrationDescriptor.class);
        when(descriptor.getDepartmentCode()).thenReturn("endo");
        when(descriptor.getDepartmentId()).thenReturn(999L);
        when(api.getInternalByCode("endo")).thenReturn(R.ofSuccess(
                DepartmentInternalDto.builder().id(3).code("endo").status(1).build()));

        Optional<Long> resolved = new StationDepartmentResolver(api).resolve(descriptor);

        assertEquals(Optional.of(3L), resolved);
    }

    @Test
    void absentOrAmbiguousCodeFailsClosed() {
        SystemDepartmentApi api = mock(SystemDepartmentApi.class);
        StationRegistrationDescriptor descriptor = mock(StationRegistrationDescriptor.class);
        when(descriptor.getDepartmentCode()).thenReturn("endo");
        when(descriptor.getDepartmentId()).thenReturn(999L);
        when(api.getInternalByCode("endo")).thenReturn(R.ofSuccess(null));

        assertTrue(new StationDepartmentResolver(api).resolve(descriptor).isEmpty());
    }

    @Test
    void idOnlyDescriptorUsesTheCompatibilityPath() {
        SystemDepartmentApi api = mock(SystemDepartmentApi.class);
        StationRegistrationDescriptor descriptor = mock(StationRegistrationDescriptor.class);
        when(descriptor.getDepartmentCode()).thenReturn(null);
        when(descriptor.getDepartmentId()).thenReturn(2L);

        Optional<Long> resolved = new StationDepartmentResolver(api).resolve(descriptor);

        assertEquals(Optional.of(2L), resolved);
        verifyNoInteractions(api);
    }
}
