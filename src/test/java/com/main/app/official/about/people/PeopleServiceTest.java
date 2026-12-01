package com.main.app.official.about.people;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.people.dto.PeopleDto.CareerRow;
import com.main.app.official.about.people.dto.PeopleDto.DetailQuery;
import com.main.app.official.about.people.dto.PeopleDto.EducationRow;
import com.main.app.official.about.people.dto.PeopleDto.MemberRow;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PeopleServiceTest {
    @Test
    void keepsPastorAndLeaderDetailsScopedAndFormatsDbDatesForResponse() {
        var mapper = mock(PeopleMapper.class);
        var domains = mock(TenantDomainService.class);
        var scope = new TenantScope(101, 2);
        when(domains.requireCurrentScope()).thenReturn(scope);
        var pastor = new MemberRow();
        pastor.setEmployeeNo("PASTOR");
        pastor.setNameKo("Pastor");
        pastor.setGradeName("담임목사");
        var leader = new MemberRow();
        leader.setEmployeeNo("LEADER");
        leader.setNameKo("Leader");
        leader.setGradeName("성도");
        leader.setPositionName("시무장로");
        when(mapper.selectPeopleMembers(scope)).thenReturn(new ArrayList<>(List.of(leader, pastor)));
        var education = new EducationRow();
        education.setSchoolName("School");
        education.setAdmissionDate(LocalDate.of(2000, 3, 1));
        education.setFinalEducation(true);
        var career = new CareerRow();
        career.setCompanyName("Company");
        career.setHireDate(LocalDate.of(2010, 1, 2));
        for (String employee : List.of("PASTOR", "LEADER")) {
            var query = new DetailQuery(scope, employee);
            when(mapper.selectPeopleEducations(query)).thenReturn(List.of(education));
            when(mapper.selectPeopleCareers(query)).thenReturn(List.of(career));
        }

        var result = new PeopleService(mapper, domains).getPeople();

        assertThat(result.getPastor().getName()).isEqualTo("Pastor");
        assertThat(result.getPastor().getEducations().getFirst().getAdmissionDate()).isEqualTo("2000.03.01");
        assertThat(result.getPastor().getCareers().getFirst().getHireDate()).isEqualTo("2010.01.02");
        assertThat(result.getLeaders().getFirst().getName()).isEqualTo("Leader");
        assertThat(result.getLeaders().getFirst().getRole()).isEqualTo("시무장로");
        assertThat(result.getLeaders().getFirst().getEducations().getFirst().getAdmissionDate()).isEqualTo("2000.03.01");
        assertThat(result.getLeaders().getFirst().getCareers().getFirst().getHireDate()).isEqualTo("2010.01.02");
        verify(domains).requireCurrentScope();
        for (String employee : List.of("PASTOR", "LEADER")) {
            verify(mapper).selectPeopleEducations(new DetailQuery(scope, employee));
            verify(mapper).selectPeopleCareers(new DetailQuery(scope, employee));
        }
        var json = new ObjectMapper().valueToTree(result);
        assertThat(json.get("pastor").get("educations").get(0).get("admissionDate").asString()).isEqualTo("2000.03.01");
        assertThat(json.get("leaders").get(0).get("careers").get(0).get("hireDate").asString()).isEqualTo("2010.01.02");
        assertThat(json.has("memberRow")).isFalse();
    }
}
