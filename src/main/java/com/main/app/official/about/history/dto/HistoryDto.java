package com.main.app.official.about.history.dto;

import com.main.app.common.context.MapperContext;
import com.main.app.common.context.RequestContext;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** History 조회 응답과 Mapper 변경 입력을 담는다. */
@Data
public class HistoryDto {
    private List<TimelineItem> timeline;

    /** 화면에 전달하는 연도별 연혁 항목이다. */
    @Data
    public static class TimelineItem {
        private String historyId;
        private String year;
        private List<EventItem> events;
    }

    /** 화면에 전달하는 연혁 사건이다. */
    @Data
    public static class EventItem {
        private String eventId;
        private String date;
        private String description;
        private List<String> images;
        private List<String> imageIds;
    }

    /** DB 조회용 연도 행이며 공개 응답과 식별자 타입이 다르다. */
    @Data
    public static class YearRow {
        private Long historyId;
        private String yearLabel;
        private Integer yearNo;
        private Integer sortOrder;
        private String useYn;
    }

    /** DB 조회용 사건 행이며 images는 JSONB를 변환한 JSON 배열 문자열이다. */
    @Data
    public static class EventRow {
        private Long eventId;
        private Long historyId;
        private String eventDate;
        private String description;
        private String images;
        private Integer sortOrder;
        private String useYn;
    }

    /**
     * Service가 검증한 요청 컨텍스트와 연도 필드를 결합한 Mapper 입력이다.
     * SQL에서 컨텍스트와 업무 필드를 모두 루트 속성으로 참조한다.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SaveYearCommand implements MapperContext {
        private RequestContext context;
        private Long historyId;
        private String yearLabel;
        private Integer yearNo;
        private Integer sortOrder;

        @Override
        public RequestContext context() {
            return context;
        }

        public long getCtxTenantId() { return ctxTenantId(); }

        public long getCtxBranchId() { return ctxBranchId(); }

        public String getCtxActorId() { return ctxActorId(); }

        public String getCtxClientIp() { return ctxClientIp(); }

        public String getCtxEmployeeNo() { return ctxEmployeeNo(); }
    }

    /**
     * Service가 검증한 요청 컨텍스트와 사건 필드를 결합한 Mapper 입력이다.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SaveEventCommand implements MapperContext {
        private RequestContext context;
        private Long eventId;
        private Long historyId;
        private String eventDate;
        private String description;
        private String images;
        private Integer sortOrder;

        @Override
        public RequestContext context() {
            return context;
        }

        public long getCtxTenantId() { return ctxTenantId(); }

        public long getCtxBranchId() { return ctxBranchId(); }

        public String getCtxActorId() { return ctxActorId(); }

        public String getCtxClientIp() { return ctxClientIp(); }

        public String getCtxEmployeeNo() { return ctxEmployeeNo(); }
    }

    /** 단일 사건의 소프트 삭제에 필요한 범위와 감사정보를 전달한다. */
    public record DeleteEventCommand(RequestContext context, long eventId) implements MapperContext {}

    /** 연도와 해당 연도에 속한 사건 변경에 필요한 범위와 감사정보를 전달한다. */
    public record DeleteYearCommand(RequestContext context, long historyId) implements MapperContext {}
}

