package com.main.app.official.about.history;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.main.app.common.attachment.AttachmentService;
import com.main.app.common.attachment.dto.AttachmentDto;
import com.main.app.common.context.RequestContext;
import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.history.dto.HistoryDto;
import com.main.app.official.about.history.dto.HistoryDto.DeleteEventCommand;
import com.main.app.official.about.history.dto.HistoryDto.DeleteYearCommand;
import com.main.app.official.about.history.dto.HistoryDto.EventRow;
import com.main.app.official.about.history.dto.HistoryDto.SaveEventCommand;
import com.main.app.official.about.history.dto.HistoryDto.SaveYearCommand;
import com.main.app.official.about.history.dto.HistoryDto.YearRow;
import com.main.app.official.about.history.dto.HistoryRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
@Slf4j
public class HistoryService {

    private final HistoryMapper historyMapper;
    private final AttachmentService attachmentService;
    private final ObjectMapper objectMapper;

    /**
     * 현재 사업장의 공개 연도와 사건을 조회하고 첨부 ID를 화면용 URL과 분리한다.
     * @param scope 요청에서 확인한 기관·사업장 범위
     * @return 공개 가능한 연혁 목록
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public HistoryDto getHistory(TenantScope scope) {
        HistoryDto dto = new HistoryDto();

        List<YearRow> years = historyMapper.selectYears(scope);
        if (years.isEmpty()) {
            dto.setTimeline(Collections.emptyList());
            return dto;
        }

        List<EventRow> events = historyMapper.selectEvents(scope);
        Map<Long, List<EventRow>> eventMap = new HashMap<>();
        if (events != null) {
            for (EventRow event : events) {
                eventMap.computeIfAbsent(event.getHistoryId(), k -> new ArrayList<>()).add(event);
            }
        }

        List<HistoryDto.TimelineItem> timeline = new ArrayList<>();
        for (YearRow year : years) {
            HistoryDto.TimelineItem item = new HistoryDto.TimelineItem();
            item.setHistoryId(year.getHistoryId() == null ? null : year.getHistoryId().toString());
            item.setYear(year.getYearLabel());
            List<HistoryDto.EventItem> eventItems = new ArrayList<>();
            List<EventRow> yearEvents =
                    eventMap.getOrDefault(year.getHistoryId(), Collections.emptyList());
            for (EventRow event : yearEvents) {
                eventItems.add(toEventItem(event));
            }
            item.setEvents(eventItems);
            timeline.add(item);
        }
        dto.setTimeline(timeline);
        return dto;
    }

    /**
     * 새 연혁을 등록한다.
     * @param context 요청에서 확인한 기관·사업장 범위와 감사정보
     * @param request 저장할 연혁 목록
     */
    @Transactional
    public void setCreate(RequestContext context, HistoryRequest request) {
        saveInternal(context, request);
    }

    /**
     * 기존 연혁을 요청 내용과 동기화한다.
     * @param context 요청에서 확인한 기관·사업장 범위와 감사정보
     * @param request 저장할 연혁 목록
     */
    @Transactional
    public void setUpdate(RequestContext context, HistoryRequest request) {
        saveInternal(context, request);
    }

    /**
     * 현재 사업장의 공개·비공개 연혁과 첨부를 모두 소프트 삭제한다.
     * @param context 요청에서 확인한 기관·사업장 범위와 감사정보
     */
    @Transactional
    public void delRemove(RequestContext context) {
        validateActorAndLockScope(context);
        TenantScope scope = context.scope();
        Set<String> images = collectImageIds(historyMapper.selectStoredEvents(scope));
        for (var year : historyMapper.selectStoredYears(scope)) {
            historyMapper.deleteEventsForYear(new DeleteYearCommand(context, year.getHistoryId()));
            requireChanged(historyMapper.deleteYear(new DeleteYearCommand(context, year.getHistoryId())));
        }
        deleteImages(scope, images);
    }

    /** 연도·사건의 범위, 식별자, 첨부 소유권을 확인한 뒤 차이를 저장한다. */
    private void saveInternal(RequestContext context, HistoryRequest request) {
        validateRequest(request);
        validateActorAndLockScope(context);
        TenantScope scope = context.scope();
        List<YearRow> years = historyMapper.selectStoredYears(scope);
        List<EventRow> events = historyMapper.selectStoredEvents(scope);
        validateStoredTimeline(request, years, events);

        Set<String> oldImageIds = collectImageIds(events);
        for (String fileId : collectRequestImageIds(request)) {
            requireHistoryFile(scope, attachmentService.getFile(Long.parseLong(fileId)));
        }
        synchronizeTimeline(context, request, years, events);
        cleanupImages(scope, request.getDeletedFileIds(), oldImageIds);
    }

    /** 비공개 행을 포함한 기존 데이터로 요청 식별자·중복·부모 관계를 검증한다. */
    private void validateStoredTimeline(HistoryRequest request, List<YearRow> years, List<EventRow> events) {
        Map<Long, YearRow> yearsById = new HashMap<>();
        Map<Long, EventRow> eventsById = new HashMap<>();
        Set<Integer> hiddenYearNumbers = new HashSet<>();
        for (var year : years) {
            yearsById.put(year.getHistoryId(), year);
            if (!"Y".equals(year.getUseYn())) {
                hiddenYearNumbers.add(year.getYearNo());
            }
        }
        for (var event : events) {
            eventsById.put(event.getEventId(), event);
        }
        Set<Long> submittedYearIds = new HashSet<>();
        Set<Long> submittedEventIds = new HashSet<>();
        for (var year : request.getTimeline()) {
            if (hiddenYearNumbers.contains(parseYear(year.getYear()))) {
                throw new IllegalArgumentException("비공개 연도와 중복됩니다. 기존 연도 정보를 확인해 주세요.");
            }
            if (year.getHistoryId() != null) {
                var existing = yearsById.get(year.getHistoryId());
                if (existing == null || !"Y".equals(existing.getUseYn())) {
                    throw new IllegalArgumentException("연혁 연도 식별자가 유효하지 않거나 중복되었습니다.");
                }
                if (!submittedYearIds.add(year.getHistoryId())) {
                    throw new IllegalArgumentException("연혁 연도 식별자가 유효하지 않거나 중복되었습니다.");
                }
            }
            for (var event : year.getEvents()) {
                if (event.getEventId() != null) {
                    var existing = eventsById.get(event.getEventId());
                    if (existing == null || !"Y".equals(existing.getUseYn())
                            || !Objects.equals(existing.getHistoryId(), year.getHistoryId())) {
                        throw new IllegalArgumentException("연혁 사건 식별자가 유효하지 않거나 다른 연도에 속합니다.");
                    }
                    if (!submittedEventIds.add(event.getEventId())) {
                        throw new IllegalArgumentException("연혁 사건 식별자가 유효하지 않거나 다른 연도에 속합니다.");
                    }
                }
            }
        }
    }

    /** 요청에서 빠진 행을 사건부터 삭제하고 요청 순서대로 연도·사건을 저장한다. */
    private void synchronizeTimeline(RequestContext context, HistoryRequest request,
            List<YearRow> years, List<EventRow> events) {
        Set<Long> visibleYearIds = new HashSet<>();
        for (var year : years) {
            if ("Y".equals(year.getUseYn())) {
                visibleYearIds.add(year.getHistoryId());
            }
        }
        Set<Long> retainedYearIds = new HashSet<>();
        Set<Long> retainedEventIds = new HashSet<>();
        for (var year : request.getTimeline()) {
            if (year.getHistoryId() != null) {
                retainedYearIds.add(year.getHistoryId());
            }
            for (var event : year.getEvents()) {
                if (event.getEventId() != null) {
                    retainedEventIds.add(event.getEventId());
                }
            }
        }
        // 연도 삭제 조건을 만족하도록 사건을 먼저 삭제한다.
        for (var event : events) {
            if (!visibleYearIds.contains(event.getHistoryId())) {
                continue;
            }
            boolean parentYearRemoved = !retainedYearIds.contains(event.getHistoryId());
            boolean visibleEventRemoved = "Y".equals(event.getUseYn())
                    && !retainedEventIds.contains(event.getEventId());
            if (parentYearRemoved || visibleEventRemoved) {
                requireChanged(historyMapper.deleteEvent(new DeleteEventCommand(context, event.getEventId())));
            }
        }
        for (var year : years) {
            if ("Y".equals(year.getUseYn()) && !retainedYearIds.contains(year.getHistoryId())) {
                requireChanged(historyMapper.deleteYear(new DeleteYearCommand(context, year.getHistoryId())));
            }
        }
        int yearOrder = 0;
        for (var yearItem : request.getTimeline()) {
            SaveYearCommand yearCommand = new SaveYearCommand(
                    context, yearItem.getHistoryId(), yearItem.getYear(),
                    parseYear(yearItem.getYear()), ++yearOrder);
            if (yearCommand.getHistoryId() == null) {
                requireChanged(historyMapper.insertYear(yearCommand));
                if (yearCommand.getHistoryId() == null) {
                    throw new IllegalStateException("연혁 연도 식별자를 생성하지 못했습니다.");
                }
            } else {
                requireChanged(historyMapper.updateYear(yearCommand));
            }
            int eventOrder = 0;
            for (var eventItem : yearItem.getEvents()) {
                SaveEventCommand eventCommand = new SaveEventCommand(
                        context, eventItem.getEventId(), yearCommand.getHistoryId(), eventItem.getDate(),
                        eventItem.getDescription(), objectMapper.writeValueAsString(
                                eventItem.getImages() == null ? List.of() : eventItem.getImages()), ++eventOrder);
                if (eventCommand.getEventId() == null) {
                    requireChanged(historyMapper.insertEvent(eventCommand));
                } else {
                    requireChanged(historyMapper.updateEvent(eventCommand));
                }
            }
        }
    }

    /** 저장 후 비공개 사건을 포함한 모든 잔여 참조를 확인해 미사용 첨부만 삭제한다. */
    private void cleanupImages(TenantScope scope, List<Long> deletedFileIds, Set<String> oldImageIds) {
        Set<String> remainingImageIds = collectImageIds(historyMapper.selectStoredEvents(scope));
        Set<String> imageIdsToDelete = new HashSet<>(oldImageIds);
        imageIdsToDelete.removeAll(remainingImageIds);
        if (deletedFileIds != null) {
            for (Long id : deletedFileIds) {
                if (id == null || remainingImageIds.contains(id.toString())) {
                    throw new IllegalArgumentException("사용 중이거나 잘못된 연혁 이미지는 삭제할 수 없습니다.");
                }
                requireHistoryFile(scope, attachmentService.getFile(id));
                imageIdsToDelete.add(id.toString());
            }
        }
        deleteImages(scope, imageIdsToDelete);
    }

    /** 작업자를 검증하고 사업장 행 잠금으로 동시에 수행되는 연혁 변경을 직렬화한다. */
    private void validateActorAndLockScope(RequestContext context) {
        String actor = context.actorId();
        if (actor == null || actor.isBlank() || actor.length() > 100) {
            throw new IllegalArgumentException("연혁 변경 작업자를 확인할 수 없습니다.");
        }
        if (historyMapper.lockScope(context.scope()) == null) {
            throw new IllegalStateException("활성 사업장 정보를 찾을 수 없습니다.");
        }
    }

    /** Mapper가 정확히 한 행을 변경했는지 확인한다. */
    private static void requireChanged(int rows) {
        if (rows != 1) {
            throw new IllegalStateException("연혁 정보가 변경되었습니다. 다시 조회해 주세요.");
        }
    }

    private void validateRequest(HistoryRequest request) {
        if (request == null || request.getTimeline() == null) {
            throw new IllegalArgumentException("연혁 목록을 입력해 주세요.");
        }
        Set<Integer> years = new HashSet<>();
        for (var year : request.getTimeline()) {
            if (year == null || year.getYear() == null || year.getYear().length() > 10) {
                throw new IllegalArgumentException("연도를 1900~3000 범위에서 중복 없이 입력해 주세요.");
            }
            Integer yearNumber = parseYear(year.getYear());
            if (yearNumber == null || !years.add(yearNumber) || year.getEvents() == null) {
                throw new IllegalArgumentException("연도를 1900~3000 범위에서 중복 없이 입력해 주세요.");
            }
            for (var event : year.getEvents()) {
                if (event == null || event.getDate() == null || event.getDate().length() > 10
                        || event.getDescription() == null || event.getDescription().isBlank()
                        || event.getDescription().length() > 500) {
                    throw new IllegalArgumentException("연혁 날짜와 설명을 올바르게 입력해 주세요.");
                }
                if (event.getImages() != null && event.getImages().stream().anyMatch(Objects::isNull)) {
                    throw new IllegalArgumentException("잘못된 연혁 이미지가 있습니다.");
                }
            }
        }
    }

    private Integer parseYear(String yearLabel) {
        String digits = yearLabel.replaceAll("[^0-9]", "");
        if (digits.length() != 4) {
            return null;
        }
        int year = Integer.parseInt(digits);
        return year >= 1900 && year <= 3000 ? year : null;
    }

    /** 저장된 JSON 이미지 값에서 첨부 파일 ID만 모은다. */
    private Set<String> collectImageIds(List<EventRow> events) {
        Set<String> ids = new HashSet<>();
        for (EventRow event : events) {
            ids.addAll(resolveImageIds(parseImages(event.getImages())));
        }
        return ids;
    }

    /** 요청에 포함된 첨부 ID를 모아 현재 사업장의 소유권 검증에 사용한다. */
    private Set<String> collectRequestImageIds(HistoryRequest request) {
        Set<String> ids = new HashSet<>();
        for (HistoryRequest.YearItem yearItem : request.getTimeline()) {
            for (HistoryRequest.EventItem eventItem : yearItem.getEvents()) {
                if (eventItem.getImages() != null) {
                    ids.addAll(resolveImageIds(eventItem.getImages()));
                }
            }
        }
        return ids;
    }

    /** 첨부가 현재 사업장의 연혁에 속하는 파일인지 확인한다. */
    private void requireHistoryFile(TenantScope scope, AttachmentDto file) {
        if (file == null || Boolean.TRUE.equals(file.getIsDeleted()) || !"history".equals(file.getPgmId())
                || !Objects.equals(file.getTenantId(), scope.tenantId())
                || !Objects.equals(file.getBranchId(), scope.branchId())) {
            throw new IllegalArgumentException("현재 사업장의 연혁 이미지가 아닙니다.");
        }
    }

    /** 연혁에서 더 이상 참조하지 않는 이미지를 소프트 삭제한다. */
    private void deleteImages(TenantScope scope, Set<String> imageIds) {
        for (String fileId : imageIds) {
            var file = attachmentService.getFile(Long.parseLong(fileId));
            if (file == null || Boolean.TRUE.equals(file.getIsDeleted())) {
                log.warn("History image already absent: tenantId={}, branchId={}, fileId={}",
                        scope.tenantId(), scope.branchId(), fileId);
                continue;
            }
            requireHistoryFile(scope, file);
            if (!attachmentService.softDeleteFile(file.getFileId())) {
                throw new IllegalStateException("연혁 이미지 삭제에 실패했습니다.");
            }
        }
    }

    private HistoryDto.EventItem toEventItem(EventRow event) {
        List<String> rawImages = parseImages(event.getImages());
        HistoryDto.EventItem item = new HistoryDto.EventItem();
        item.setEventId(event.getEventId() == null ? null : event.getEventId().toString());
        item.setDate(event.getEventDate());
        item.setDescription(event.getDescription());
        item.setImages(resolveImageUrls(rawImages));
        item.setImageIds(resolveImageIds(rawImages));
        return item;
    }

    /** JSONB 이미지 목록을 타입과 배열 구조를 확인해 문자열 목록으로 변환한다. */
    private List<String> parseImages(String imagesJson) {
        if (imagesJson == null || imagesJson.isBlank()) {
            return Collections.emptyList();
        }
        var json = objectMapper.readTree(imagesJson);
        if (!json.isArray()) {
            throw new IllegalStateException("연혁 이미지가 JSON 배열이 아닙니다.");
        }
        List<String> images = new ArrayList<>();
        for (var value : json) {
            if (!value.isString()) {
                throw new IllegalStateException("연혁 이미지에 문자열이 아닌 값이 있습니다.");
            }
            images.add(value.asString());
        }
        return images;
    }

    /** fileId(숫자) → 다운로드 URL, 그 외(레거시 경로)는 원본 유지 */
    private List<String> resolveImageUrls(List<String> rawImages) {
        List<String> urls = new ArrayList<>();
        for (String value : rawImages) {
            if (value == null || value.isBlank()) {
                continue;
            }
            if (value.matches("\\d+")) {
                urls.add("/api/common/files/" + value + "/download");
            } else {
                urls.add(value);
            }
        }
        return urls;
    }

    /** 숫자(fileId) 항목만 추출 (편집 화면에서 기존 첨부 표시용) */
    private List<String> resolveImageIds(List<String> rawImages) {
        List<String> ids = new ArrayList<>();
        for (String value : rawImages) {
            if (value != null && value.matches("\\d+")) {
                try {
                    long id = Long.parseLong(value);
                    if (id <= 0) {
                        throw new IllegalArgumentException("잘못된 연혁 이미지 식별자입니다.");
                    }
                    ids.add(Long.toString(id));
                } catch (NumberFormatException exception) {
                    throw new IllegalArgumentException("연혁 이미지 식별자가 범위를 초과했습니다.", exception);
                }
            }
        }
        return ids;
    }

}
