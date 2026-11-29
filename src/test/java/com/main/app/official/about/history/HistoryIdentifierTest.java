package com.main.app.official.about.history;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.main.app.common.attachment.AttachmentService;
import com.main.app.common.attachment.dto.AttachmentDto;
import com.main.app.common.context.RequestContext;
import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.history.dto.HistoryDto.DeleteEventCommand;
import com.main.app.official.about.history.dto.HistoryDto.DeleteYearCommand;
import com.main.app.official.about.history.dto.HistoryDto.SaveEventCommand;
import com.main.app.official.about.history.dto.HistoryDto.SaveYearCommand;
import com.main.app.official.about.history.dto.HistoryDto.EventRow;
import com.main.app.official.about.history.dto.HistoryRequest;
import com.main.app.official.about.history.dto.HistoryDto.YearRow;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class HistoryIdentifierTest {
    @ParameterizedTest
    @ValueSource(strings = {
            """
            {"timeline":[{"year":"2010","events":[]}]}
            """,
            """
            {"timeline":[{"historyId":42,"year":"2020","events":[]},
                         {"historyId":42,"year":"2021","events":[]}]}
            """,
            """
            {"timeline":[{"year":"2021","events":[{"eventId":99,"date":"01.01","description":"Wrong parent"}]}]}
            """,
            """
            {"timeline":[{"historyId":42,"year":"2020",
              "events":[{"eventId":99,"date":"01.01","description":"First"},
                        {"eventId":99,"date":"01.02","description":"Duplicate"}]}]}
            """,
            """
            {"timeline":[{"historyId":42,"year":"2020",
              "events":[{"eventId":100,"date":"01.01","description":"Hidden"}]}]}
            """
    })
    void rejectsInvalidStoredReferencesBeforeAnyMutation(String body) {
        var mapper = mock(HistoryMapper.class);
        var attachments = mock(AttachmentService.class);
        var scope = new TenantScope(101, 2);
        var year = new YearRow();
        year.setHistoryId(42L);
        year.setYearNo(2020);
        year.setUseYn("Y");
        var hiddenYear = new YearRow();
        hiddenYear.setHistoryId(77L);
        hiddenYear.setYearNo(2010);
        hiddenYear.setUseYn("N");
        var event = new EventRow();
        event.setEventId(99L);
        event.setHistoryId(42L);
        event.setUseYn("Y");
        var hiddenEvent = new EventRow();
        hiddenEvent.setEventId(100L);
        hiddenEvent.setHistoryId(42L);
        hiddenEvent.setUseYn("N");
        when(mapper.lockScope(scope)).thenReturn(2L);
        when(mapper.selectStoredYears(scope)).thenReturn(List.of(year, hiddenYear));
        when(mapper.selectStoredEvents(scope)).thenReturn(List.of(event, hiddenEvent));
        var json = new ObjectMapper();
        var request = json.readValue(body, HistoryRequest.class);

        assertThatThrownBy(() -> new HistoryService(mapper, attachments, json)
                .setUpdate(new RequestContext(scope, "operator", "192.0.2.1", null), request))
                .isInstanceOf(IllegalArgumentException.class);

        verify(mapper).lockScope(scope);
        verify(mapper).selectStoredYears(scope);
        verify(mapper).selectStoredEvents(scope);
        verifyNoMoreInteractions(mapper);
        verifyNoInteractions(attachments);
    }

    @Test
    void synchronizesInOrderAndPreservesHiddenRowsAndSharedImages() {
        var mapper = mock(HistoryMapper.class);
        var attachments = mock(AttachmentService.class);
        var scope = new TenantScope(101, 2);
        var context = new RequestContext(scope, "operator", "192.0.2.1", null);
        var retainedYear = new YearRow();
        retainedYear.setHistoryId(42L);
        retainedYear.setYearNo(2020);
        retainedYear.setUseYn("Y");
        var removedYear = new YearRow();
        removedYear.setHistoryId(43L);
        removedYear.setYearNo(2021);
        removedYear.setUseYn("Y");
        var hiddenYear = new YearRow();
        hiddenYear.setHistoryId(77L);
        hiddenYear.setYearNo(2010);
        hiddenYear.setUseYn("N");
        var retainedEvent = new EventRow();
        retainedEvent.setHistoryId(42L);
        retainedEvent.setEventId(99L);
        retainedEvent.setUseYn("Y");
        var removedEvent = new EventRow();
        removedEvent.setHistoryId(43L);
        removedEvent.setEventId(100L);
        removedEvent.setUseYn("N");
        removedEvent.setImages("[\"123\"]");
        var hiddenEvent = new EventRow();
        hiddenEvent.setHistoryId(77L);
        hiddenEvent.setEventId(101L);
        hiddenEvent.setUseYn("N");
        hiddenEvent.setImages("[\"123\"]");
        when(mapper.lockScope(scope)).thenReturn(2L);
        when(mapper.selectStoredYears(scope)).thenReturn(List.of(retainedYear, removedYear, hiddenYear));
        when(mapper.selectStoredEvents(scope))
                .thenReturn(List.of(retainedEvent, removedEvent, hiddenEvent))
                .thenReturn(List.of(retainedEvent, hiddenEvent));
        when(mapper.deleteEvent(any())).thenReturn(1);
        when(mapper.deleteYear(any())).thenReturn(1);
        when(mapper.updateYear(any())).thenReturn(1);
        when(mapper.updateEvent(any())).thenReturn(1);
        var json = new ObjectMapper();
        var request = json.readValue("""
                {"timeline":[{"historyId":42,"year":"2020",
                  "events":[{"eventId":99,"date":"01.01","description":"Edited"}]}]}
                """, HistoryRequest.class);

        new HistoryService(mapper, attachments, json).setUpdate(context, request);

        var order = inOrder(mapper);
        order.verify(mapper).lockScope(scope);
        order.verify(mapper).selectStoredYears(scope);
        order.verify(mapper).selectStoredEvents(scope);
        order.verify(mapper).deleteEvent(new DeleteEventCommand(context, 100L));
        order.verify(mapper).deleteYear(new DeleteYearCommand(context, 43L));
        order.verify(mapper).updateYear(new SaveYearCommand(context, 42L, "2020", 2020, 1));
        order.verify(mapper).updateEvent(new SaveEventCommand(context, 99L, 42L, "01.01", "Edited", "[]", 1));
        order.verify(mapper).selectStoredEvents(scope);
        verifyNoMoreInteractions(mapper);
        verify(attachments, never()).softDeleteFile(anyLong());
        assertThat(request.getTimeline().getFirst().getHistoryId()).isEqualTo(42L);
        assertThat(request.getTimeline().getFirst().getEvents().getFirst().getEventId()).isEqualTo(99L);
    }

    @Test
    void deletesOwnedImageWithOneLookupAndSkipsAbsentImages() {
        var mapper = mock(HistoryMapper.class);
        var attachments = mock(AttachmentService.class);
        var scope = new TenantScope(101, 2);
        when(mapper.lockScope(scope)).thenReturn(2L);
        var event = new EventRow();
        event.setImages("[\"123\",\"124\",\"125\"]");
        when(mapper.selectStoredEvents(scope)).thenReturn(List.of(event));
        var owned = new AttachmentDto();
        owned.setFileId(123L);
        owned.setTenantId(101L);
        owned.setBranchId(2L);
        owned.setPgmId("history");
        var deleted = new AttachmentDto();
        deleted.setFileId(125L);
        deleted.setIsDeleted(true);
        when(attachments.getFile(123L)).thenReturn(owned);
        when(attachments.getFile(125L)).thenReturn(deleted);
        when(attachments.softDeleteFile(123L)).thenReturn(true);

        new HistoryService(mapper, attachments, new ObjectMapper())
                .delRemove(new RequestContext(scope, "operator", "192.0.2.1", null));

        verify(attachments).getFile(123L);
        verify(attachments).getFile(124L);
        verify(attachments).getFile(125L);
        verify(attachments).softDeleteFile(123L);
        verify(attachments, never()).softDeleteFile(124L);
        verify(attachments, never()).softDeleteFile(125L);
    }

    @Test
    void rejectsForeignImageBeforeDeletion() {
        var mapper = mock(HistoryMapper.class);
        var attachments = mock(AttachmentService.class);
        var scope = new TenantScope(101, 2);
        when(mapper.lockScope(scope)).thenReturn(2L);
        var event = new EventRow();
        event.setImages("[\"123\"]");
        when(mapper.selectStoredEvents(scope)).thenReturn(List.of(event));
        var foreign = new AttachmentDto();
        foreign.setFileId(123L);
        foreign.setTenantId(101L);
        foreign.setBranchId(3L);
        foreign.setPgmId("history");
        when(attachments.getFile(123L)).thenReturn(foreign);

        assertThatThrownBy(() -> new HistoryService(mapper, attachments, new ObjectMapper())
                .delRemove(new RequestContext(scope, "operator", "192.0.2.1", null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("현재 사업장의 연혁 이미지가 아닙니다.");
        verify(attachments).getFile(123L);
        verify(attachments, never()).softDeleteFile(123L);
    }

    @Test
    void generatedYearKeyIsPassedToNewEventWithoutChangingRequest() throws Exception {
        var mapper = mock(HistoryMapper.class);
        var scope = new TenantScope(101, 2);
        when(mapper.lockScope(scope)).thenReturn(2L);
        doAnswer(invocation -> {
            SaveYearCommand command = invocation.getArgument(0);
            command.setHistoryId(42L);
            return 1;
        }).when(mapper).insertYear(any());
        when(mapper.insertEvent(any())).thenReturn(1);
        var request = new ObjectMapper().readValue("""
                {"timeline":[{"year":"2020","events":[{"date":"01.01","description":"Event"}]}]}
                """, HistoryRequest.class);

        new HistoryService(mapper, mock(AttachmentService.class), new ObjectMapper())
                .setCreate(new RequestContext(scope, "operator", "192.0.2.1", null), request);

        var event = org.mockito.ArgumentCaptor.forClass(SaveEventCommand.class);
        verify(mapper).insertEvent(event.capture());
        assertThat(event.getValue().getHistoryId()).isEqualTo(42L);
        assertThat(event.getValue().getDescription()).isEqualTo("Event");
        assertThat(request.getTimeline().getFirst().getHistoryId()).isNull();
    }

    @Test
    void responsePreservesIdentifiersAndRequestAcceptsFullWidthValues() throws Exception {
        var mapper = mock(HistoryMapper.class);
        var scope = new TenantScope(101, 2);
        var year = new YearRow();
        year.setHistoryId(Long.MAX_VALUE);
        year.setYearLabel("2020");
        var event = new EventRow();
        event.setHistoryId(Long.MAX_VALUE);
        event.setEventId(Long.MAX_VALUE - 1);
        event.setEventDate("01.01");
        event.setDescription("Event");
        event.setImages("[\"00123\",\"/legacy,a.png\"]");
        when(mapper.selectYears(scope)).thenReturn(List.of(year));
        when(mapper.selectEvents(scope)).thenReturn(List.of(event));

        var response = new HistoryService(mapper, mock(AttachmentService.class), new ObjectMapper()).getHistory(scope);
        assertThat(response.getTimeline().getFirst().getHistoryId()).isEqualTo("9223372036854775807");
        assertThat(response.getTimeline().getFirst().getEvents().getFirst().getEventId())
                .isEqualTo("9223372036854775806");
        assertThat(response.getTimeline().getFirst().getEvents().getFirst().getImages())
                .containsExactly("/api/common/files/00123/download", "/legacy,a.png");
        assertThat(response.getTimeline().getFirst().getEvents().getFirst().getImageIds()).containsExactly("123");

        var request = new ObjectMapper().readValue("""
                {"timeline":[{"historyId":"9223372036854775807","year":"2020",
                  "events":[{"eventId":"9223372036854775806","date":"01.01","description":"Event"}]}]}
                """, HistoryRequest.class);
        assertThat(request.getTimeline().getFirst().getHistoryId()).isEqualTo(Long.MAX_VALUE);
        assertThat(request.getTimeline().getFirst().getEvents().getFirst().getEventId()).isEqualTo(Long.MAX_VALUE - 1);
    }
}
