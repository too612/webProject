package com.main.app.common.popup.employee;

import com.main.app.common.popup.employee.dto.EmployeePopupDto;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmployeePopupServiceTest {
    private EmployeePopupMapper mapper;
    private EmployeePopupService service;
    private final TenantScope scope = new TenantScope(101, 2);

    @BeforeEach
    void setUp() {
        mapper = mock(EmployeePopupMapper.class);
        var domains = mock(TenantDomainService.class);
        when(domains.requireCurrentScope()).thenReturn(scope);
        service = new EmployeePopupService(mapper, domains);
    }

    @Test
    void contextUsesCurrentConfirmedSnapshotAndSeparateCommonCodeGroups() {
        var reorganization = snapshot();
        when(mapper.selectReorganization(scope, "")).thenReturn(reorganization);
        when(mapper.selectDepartments(scope, "current")).thenReturn(List.of());
        when(mapper.selectCodes(eq(scope), anyString())).thenReturn(List.of());
        var result = service.getContext();
        assertThat(result.reorganization()).isSameAs(reorganization);
        verify(mapper).selectDepartments(scope, "current");
        verify(mapper).selectCodes(scope, "102");
        verify(mapper).selectCodes(scope, "103");
        verify(mapper).selectCodes(scope, "101");
    }

    @Test
    void nameResolutionKeepsFullCountEvenWhenOnlyTwoRowsAreRequested() {
        var query = new EmployeePopupDto.Query();
        query.setNameKo(" 김 "); query.setServiceStatusCode("101-010"); query.setSize(2);
        when(mapper.selectReorganization(scope, "")).thenReturn(snapshot());
        when(mapper.countEmployees(scope, query)).thenReturn(70L);
        when(mapper.selectEmployees(scope, query)).thenReturn(List.of(new EmployeePopupDto.Employee(), new EmployeePopupDto.Employee()));
        var result = service.getInfo(query);
        assertThat(result.totalElements()).isEqualTo(70);
        assertThat(result.content()).hasSize(2);
        assertThat(query.getReorgKey()).isEqualTo("current");
        assertThat(query.getNameKo()).isEqualTo("김");
        assertThat(query.getServiceStatusCode()).isEqualTo("101-010");
    }

    @Test
    void selectedSnapshotDepartmentAndSortingAreForwardedWithLongOffset() {
        var query = new EmployeePopupDto.Query();
        query.setReorgKey(" current "); query.setDeptCd(" D1 "); query.setDeptName(" 팀 ");
        query.setEmployeeNo(" E "); query.setGradeCode("102-010"); query.setPositionCode("103-010");
        query.setSortField("gradeName"); query.setSortDirection("desc"); query.setPage(Integer.MAX_VALUE);
        when(mapper.selectReorganization(scope, "current")).thenReturn(snapshot());
        when(mapper.selectEmployees(scope, query)).thenReturn(List.of());
        service.getInfo(query);
        assertThat(query.getDeptCd()).isEqualTo("D1");
        assertThat(query.getDeptName()).isEqualTo("팀");
        assertThat(query.getEmployeeNo()).isEqualTo("E");
        assertThat(query.getOffset()).isEqualTo(107374182350L);
        verify(mapper).countEmployees(scope, query);
        verify(mapper).selectEmployees(scope, query);
    }

    @Test
    void missingOrUnavailableSnapshotIsAnExplicitError() {
        assertThatThrownBy(service::getContext).isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
        var query = new EmployeePopupDto.Query();
        query.setReorgKey("draft");
        assertThatThrownBy(() -> service.getInfo(query)).isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
        verify(mapper, never()).selectEmployees(any(), any());
    }

    @Test
    void invalidSearchLengthsPagingAndSortAreRejectedBeforeQuerying() {
        var query = new EmployeePopupDto.Query();
        query.setNameKo("x".repeat(101));
        assertInvalid(query);
        query = new EmployeePopupDto.Query(); query.setEmployeeNo("x".repeat(31)); assertInvalid(query);
        query = new EmployeePopupDto.Query(); query.setDeptName("x".repeat(201)); assertInvalid(query);
        query = new EmployeePopupDto.Query(); query.setSize(101); assertInvalid(query);
        query = new EmployeePopupDto.Query(); query.setSize(0); assertInvalid(query);
        query = new EmployeePopupDto.Query(); query.setPage(-1); assertInvalid(query);
        query = new EmployeePopupDto.Query(); query.setSortField("unknown"); assertInvalid(query);
        query = new EmployeePopupDto.Query(); query.setSortDirection("DESC"); assertInvalid(query);
        verifyNoInteractions(mapper);
    }

    private void assertInvalid(EmployeePopupDto.Query query) {
        assertThatThrownBy(() -> service.getInfo(query)).isInstanceOf(ResponseStatusException.class).hasMessageContaining("400");
    }

    private EmployeePopupDto.Reorganization snapshot() {
        var result = new EmployeePopupDto.Reorganization();
        result.setReorgKey("current"); result.setReorgDt(LocalDate.parse("2026-01-01"));
        return result;
    }
}
