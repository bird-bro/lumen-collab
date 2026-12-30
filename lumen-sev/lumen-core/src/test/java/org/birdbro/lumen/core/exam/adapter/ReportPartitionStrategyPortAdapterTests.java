package org.birdbro.lumen.core.exam.adapter;

import java.util.Collections;
import java.util.Map;

import org.birdbro.common.core.R;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.feign.system.SettingPartitionStrategyApi;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The strategy port adapter proof (report-partition-sev task 3.1; spec
 * exam-workflow-kernel "Report Partition Strategy Source"): absence from the map IS
 * the split default, a verbatim MERGE_ALL key resolves to merge, anything else reads
 * as split, and a data-less envelope fails CLOSED (B0001) - a guessed partition is
 * forbidden.
 *
 * @author birdbro
 */
class ReportPartitionStrategyPortAdapterTests {

    private final SettingPartitionStrategyApi api = mock(SettingPartitionStrategyApi.class);
    private final ReportPartitionStrategyPortAdapter adapter =
            new ReportPartitionStrategyPortAdapter(api);

    @Test
    void absentModalityResolvesToSplitDefault() {
        when(api.strategyMap()).thenReturn(R.ofSuccess(Collections.emptyMap()));
        assertEquals("SPLIT_ALL", adapter.resolveStrategy("US"),
                "a modality with no row resolves to the split default");
        assertEquals("SPLIT_ALL", adapter.resolveStrategy(null),
                "a blank scope resolves to the split default");
    }

    @Test
    void verbatimMergeKeyResolvesToMergeAndAnythingElseSplits() {
        when(api.strategyMap()).thenReturn(R.ofSuccess(Map.of("US", "MERGE_ALL", "CT", "GARBAGE")));
        assertEquals("MERGE_ALL", adapter.resolveStrategy("US"),
                "the configured merge row resolves verbatim");
        assertEquals("SPLIT_ALL", adapter.resolveStrategy("CT"),
                "a non-MERGE token reads as split (the adapter never trusts a third value)");
    }

    @Test
    void dataLessEnvelopeFailsClosed() {
        when(api.strategyMap()).thenReturn(R.ofSuccess(null));
        assertThrows(BusinessException.class, () -> adapter.resolveStrategy("US"),
                "a data-less envelope refuses (fail-closed, never a guessed partition)");
        when(api.strategyMap()).thenReturn(null);
        assertThrows(BusinessException.class, () -> adapter.resolveStrategy("US"),
                "a null envelope refuses the same way");
    }
}
