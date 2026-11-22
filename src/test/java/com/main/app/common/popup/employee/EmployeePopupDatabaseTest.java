package com.main.app.common.popup.employee;

import com.main.app.common.popup.employee.dto.EmployeePopupDto;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import java.nio.file.Path;
import org.junit.jupiter.api.Assumptions;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmployeePopupDatabaseTest {
    private EmployeePopupService service;
    private EmployeePopupMapper mapper;
    private JdbcTemplate jdbc;
    private TransactionTemplate transaction;
    private TenantScope scope;

    @BeforeEach
    void setUp() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        String tenant = System.getenv("TENANT_TEST_SCOPE_TENANT_ID");
        String branch = System.getenv("TENANT_TEST_SCOPE_BRANCH_ID");
        Assumptions.assumeTrue(url != null && !url.isBlank() && tenant != null && branch != null,
                "Requires a disposable seeded database and an explicit test scope");
        scope = new TenantScope(Long.parseLong(tenant), Long.parseLong(branch));
        var dataSource = new DriverManagerDataSource(url, System.getenv("TENANT_TEST_DB_USER"),
                System.getenv("TENANT_TEST_DB_PASSWORD"));
        jdbc = new JdbcTemplate(dataSource);
        transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        transaction.setReadOnly(true);
        var configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(dataSource); factory.setConfiguration(configuration);
        factory.setMapperLocations(new FileSystemResource(Path.of("src", "main", "resources", "mapper",
                "common", "popup", "employee", "EmployeePopupMapper.xml")));
        mapper = new SqlSessionTemplate(factory.getObject()).getMapper(EmployeePopupMapper.class);
        var domains = mock(TenantDomainService.class);
        when(domains.requireCurrentScope()).thenReturn(scope);
        service = new EmployeePopupService(mapper, domains);
    }

    @Test
    void currentSnapshotExcludesDraftInactiveAndFutureAndTreeMatchesDatabase() {
        transaction.executeWithoutResult(status -> {
            var expected = jdbc.queryForList("""
                    SELECT reorg_key FROM hrm_org_reorg
                    WHERE tenant_id = ? AND branch_id = ? AND NOT is_deleted
                      AND conf_yn = 'Y' AND use_yn = 'Y' AND reorg_dt <= CURRENT_DATE
                    ORDER BY reorg_dt DESC, reg_dtm DESC, reorg_key LIMIT 1
                    """, String.class, scope.tenantId(), scope.branchId());
            assertThat(expected).isNotEmpty();
            var context = service.getContext();
            assertThat(context.reorganization().getReorgKey()).isEqualTo(expected.getFirst());
            assertThat(context.departments()).hasSize(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM hrm_org_dept WHERE tenant_id = ? AND branch_id = ? AND reorg_key = ? AND use_yn = 'Y' AND NOT is_deleted",
                    Integer.class, scope.tenantId(), scope.branchId(), expected.getFirst()));
            assertThat(context.grades()).hasSize(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM com_code WHERE tenant_id = ? AND branch_id = ? AND parent_code = '102' AND use_yn = 'Y' AND NOT is_deleted", Integer.class, scope.tenantId(), scope.branchId()));
            assertThat(context.positions()).hasSize(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM com_code WHERE tenant_id = ? AND branch_id = ? AND parent_code = '103' AND use_yn = 'Y' AND NOT is_deleted", Integer.class, scope.tenantId(), scope.branchId()));
            assertThat(context.serviceStatuses()).hasSize(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM com_code WHERE tenant_id = ? AND branch_id = ? AND parent_code = '101' AND use_yn = 'Y' AND NOT is_deleted", Integer.class, scope.tenantId(), scope.branchId()));
            var unavailable = jdbc.queryForList("""
                    SELECT reorg_key FROM hrm_org_reorg
                    WHERE tenant_id = ? AND branch_id = ?
                      AND (is_deleted OR conf_yn != 'Y' OR use_yn != 'Y' OR reorg_dt > CURRENT_DATE)
                    """, String.class, scope.tenantId(), scope.branchId());
            unavailable.forEach(key -> assertThat(mapper.selectReorganization(scope, key)).isNull());
        });
    }

    @Test
    void pagingFiltersAndAllowedSortsUseFullDatabaseCountsWithoutWrites() {
        transaction.executeWithoutResult(status -> {
            var first = service.getInfo(new EmployeePopupDto.Query());
            assertThat(first.totalElements()).isEqualTo(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM hrm_person WHERE tenant_id = ? AND branch_id = ? AND NOT is_deleted",
                    Long.class, scope.tenantId(), scope.branchId()));
            assertThat(first.content()).extracting(EmployeePopupDto.Employee::getEmployeeNo).isSorted();
            var secondQuery = new EmployeePopupDto.Query(); secondQuery.setPage(1);
            var second = service.getInfo(secondQuery);
            assertThat(second.totalElements()).isEqualTo(first.totalElements());
            assertThat(second.content()).extracting(EmployeePopupDto.Employee::getPersonKey)
                    .doesNotContainAnyElementsOf(first.content().stream().map(EmployeePopupDto.Employee::getPersonKey).toList());
            for (String sort : java.util.List.of("nameKo", "deptName", "gradeName", "positionName", "serviceStatusName", "employeeNo")) {
                var query = new EmployeePopupDto.Query(); query.setSortField(sort); query.setSortDirection("desc");
                assertThat(service.getInfo(query).totalElements()).isEqualTo(first.totalElements());
            }
            var active = new EmployeePopupDto.Query(); active.setServiceStatusCode("101-010"); active.setSize(2);
            assertThat(service.getInfo(active).totalElements()).isEqualTo(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM hrm_person WHERE tenant_id = ? AND branch_id = ? AND NOT is_deleted AND service_status_code = '101-010'",
                    Long.class, scope.tenantId(), scope.branchId()));
            for (var department : service.getContext().departments()) {
                var query = new EmployeePopupDto.Query(); query.setDeptCd(department.getDeptCd());
                var result = service.getInfo(query);
                assertThat(result.totalElements()).isEqualTo(jdbc.queryForObject(
                        "SELECT COUNT(*) FROM hrm_person WHERE tenant_id = ? AND branch_id = ? AND NOT is_deleted AND dept_cd = ?",
                        Long.class, scope.tenantId(), scope.branchId(), department.getDeptCd()));
                assertThat(result.content()).allMatch(item -> department.getDeptCd().equals(item.getDeptCd()));
            }
            if (!first.content().isEmpty()) {
                var row = first.content().getFirst();
                var query = new EmployeePopupDto.Query();
                query.setPersonKey(row.getPersonKey()); query.setNameKo(row.getNameKo()); query.setEmployeeNo(row.getEmployeeNo());
                query.setGradeCode(row.getGradeCode()); query.setPositionCode(row.getPositionCode());
                query.setServiceStatusCode(row.getServiceStatusCode()); query.setDeptName(row.getDeptName());
                assertThat(service.getInfo(query).content()).extracting(EmployeePopupDto.Employee::getPersonKey)
                        .containsExactly(row.getPersonKey());
            }
            var literal = new EmployeePopupDto.Query(); literal.setNameKo("%_");
            assertThat(service.getInfo(literal).totalElements()).isEqualTo(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM hrm_person WHERE tenant_id = ? AND branch_id = ? AND NOT is_deleted AND STRPOS(name_ko, '%_') > 0",
                    Long.class, scope.tenantId(), scope.branchId()));
        });
    }

}
