package com.main.app.official.about.history;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.history.dto.HistoryEventDto;
import com.main.app.official.about.history.dto.HistoryDto.DeleteEventCommand;
import com.main.app.official.about.history.dto.HistoryDto.DeleteYearCommand;
import com.main.app.official.about.history.dto.HistoryDto.SaveEventCommand;
import com.main.app.official.about.history.dto.HistoryDto.SaveYearCommand;
import com.main.app.official.about.history.dto.HistoryYearDto;

/** 요청 사업장 범위의 연혁 연도와 사건을 조회·변경한다. */
@Mapper
public interface HistoryMapper {

    /**
     * 공개 화면에 표시할 연도를 조회한다.
     * @param scope 요청에서 확인한 기관·사업장 범위
     */
    List<HistoryYearDto> selectYears(TenantScope scope);

    /**
     * 공개 화면에 표시할 연도에 속한 사건을 조회한다.
     * @param scope 요청에서 확인한 기관·사업장 범위
     */
    List<HistoryEventDto> selectEvents(TenantScope scope);

    /**
     * 삭제되지 않은 연도를 사용 여부와 관계없이 조회한다.
     * @param scope 요청에서 확인한 기관·사업장 범위
     */
    List<HistoryYearDto> selectStoredYears(TenantScope scope);

    /**
     * 삭제되지 않은 사건을 사용 여부와 관계없이 조회한다.
     * @param scope 요청에서 확인한 기관·사업장 범위
     */
    List<HistoryEventDto> selectStoredEvents(TenantScope scope);

    /**
     * 해당 사업장 행을 잠가 연혁 변경의 동시 실행을 직렬화한다.
     * @param scope 요청에서 확인한 기관·사업장 범위
     */
    Long lockScope(TenantScope scope);

    /**
     * 신규 연도를 등록하고 생성된 키를 입력 연도에 설정한다.
     * @param command 검증된 요청 컨텍스트와 저장할 연도
     */
    int insertYear(SaveYearCommand command);

    /**
     * 기존 연도의 표시값과 정렬 순서를 수정한다.
     * @param command 검증된 요청 컨텍스트와 수정할 연도
     */
    int updateYear(SaveYearCommand command);

    /**
     * 기존 사업장 연도에 사건을 등록하고 생성된 키를 입력 사건에 설정한다.
     * @param command 검증된 요청 컨텍스트와 저장할 사건
     */
    int insertEvent(SaveEventCommand command);

    /**
     * 기존 사업장 연도에 속한 사건의 내용을 수정한다.
     * @param command 검증된 요청 컨텍스트와 수정할 사건
     */
    int updateEvent(SaveEventCommand command);

    /**
     * 사건 한 건을 소프트 삭제한다.
     * @param command 검증된 요청 컨텍스트와 삭제할 사건 ID
     */
    int deleteEvent(DeleteEventCommand command);

    /**
     * 특정 연도에 속한 미삭제 사건을 모두 소프트 삭제한다.
     * @param command 검증된 요청 컨텍스트와 대상 연도 ID
     */
    int deleteEventsForYear(DeleteYearCommand command);

    /**
     * 미삭제 사건이 남아 있지 않은 연도를 소프트 삭제한다.
     * @param command 검증된 요청 컨텍스트와 삭제할 연도 ID
     */
    int deleteYear(DeleteYearCommand command);
}
