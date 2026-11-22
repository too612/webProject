package com.main.app.official.about.history;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.main.app.common.attachment.AttachmentService;
import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.history.dto.HistoryEventDto;
import com.main.app.official.about.history.dto.HistoryRequest;
import com.main.app.official.about.history.dto.HistoryYearDto;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HistoryIdentifierTest {
    @Test
    void responsePreservesIdentifiersAndRequestAcceptsFullWidthValues() throws Exception {
        var mapper = mock(ScopedHistoryMapper.class);
        var scope = new TenantScope(101, 2);
        var year = new HistoryYearDto();
        year.setHistoryId(Long.MAX_VALUE);
        year.setYearLabel("2020");
        var event = new HistoryEventDto();
        event.setHistoryId(Long.MAX_VALUE);
        event.setEventId(Long.MAX_VALUE - 1);
        event.setEventDate("01.01");
        event.setDescription("Event");
        event.setImages("[]");
        when(mapper.selectYears(scope)).thenReturn(List.of(year));
        when(mapper.selectEvents(scope)).thenReturn(List.of(event));

        var response = new HistoryService(mapper, mock(AttachmentService.class), new ObjectMapper()).getHistory(scope);
        assertThat(response.getTimeline().getFirst().getHistoryId()).isEqualTo("9223372036854775807");
        assertThat(response.getTimeline().getFirst().getEvents().getFirst().getEventId())
                .isEqualTo("9223372036854775806");

        var request = new ObjectMapper().readValue("""
                {"timeline":[{"historyId":"9223372036854775807","year":"2020",
                  "events":[{"eventId":"9223372036854775806","date":"01.01","description":"Event"}]}]}
                """, HistoryRequest.class);
        assertThat(request.getTimeline().getFirst().getHistoryId()).isEqualTo(Long.MAX_VALUE);
        assertThat(request.getTimeline().getFirst().getEvents().getFirst().getEventId()).isEqualTo(Long.MAX_VALUE - 1);
    }
}
