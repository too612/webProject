package com.main.app.official.about.people;

import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.people.dto.PeopleDto.CareerRow;
import com.main.app.official.about.people.dto.PeopleDto.DetailQuery;
import com.main.app.official.about.people.dto.PeopleDto.EducationRow;
import com.main.app.official.about.people.dto.PeopleDto.MemberRow;
import com.main.app.official.about.people.dto.PeopleRequest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PeopleMapper {

    /** 현재 사업장의 표시 대상 인사를 조회한다. */
    List<MemberRow> selectPeopleMembers(TenantScope scope);

    /** 현재 사업장 인사의 학력을 조회한다. */
    List<EducationRow> selectPeopleEducations(DetailQuery query);

    /** 현재 사업장 인사의 경력을 조회한다. */
    List<CareerRow> selectPeopleCareers(DetailQuery query);

    /** 기존 자리표시자: 실제 저장 계약은 아직 정해지지 않았다. */
    int insertPeople(PeopleRequest request);

    /** 기존 자리표시자: 실제 수정 계약은 아직 정해지지 않았다. */
    int updatePeople(@Param("id") Long id, @Param("request") PeopleRequest request);

    /** 기존 자리표시자: 실제 삭제 계약은 아직 정해지지 않았다. */
    int deletePeople(@Param("id") Long id);
}