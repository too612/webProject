package com.main.app.common.popup.department;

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

class DepartmentPopupDatabaseTest {
    private DepartmentPopupService service;
    private JdbcTemplate jdbc;
    private TransactionTemplate transaction;
    private SqlSessionTemplate sessions;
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
                "common", "popup", "department", "DepartmentPopupMapper.xml")));
        sessions = new SqlSessionTemplate(factory.getObject());
        var mapper = sessions.getMapper(DepartmentPopupMapper.class);
        var domains = mock(TenantDomainService.class);
        when(domains.requireCurrentScope()).thenReturn(scope);
        service = new DepartmentPopupService(mapper, domains);
    }

    @Test
    void allDatesAndEverySnapshotMatchRealDataWithoutWrites() {
        transaction.executeWithoutResult(status -> {
            var dates = service.getReorganizations();
            assertThat(dates).hasSize(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM hrm_org_reorg WHERE tenant_id = ? AND branch_id = ? AND NOT is_deleted",
                    Integer.class, scope.tenantId(), scope.branchId()));
            assertThat(dates).extracting(item -> item.getReorgDt()).isSortedAccordingTo(java.util.Comparator.reverseOrder());
            for (var date : dates) {
                var result = service.getInfo(date.getReorgKey(), "", "", false);
                assertThat(result.matchCount()).isEqualTo(jdbc.queryForObject(
                        "SELECT COUNT(*) FROM hrm_org_dept WHERE tenant_id = ? AND branch_id = ? AND reorg_key = ? AND use_yn = 'Y' AND NOT is_deleted",
                        Long.class, scope.tenantId(), scope.branchId(), date.getReorgKey()));
                assertThat(result.departments()).allMatch(item -> item.isMatched());
                for (var item : result.departments()) {
                    var found = service.getInfo(date.getReorgKey(), item.getDeptCd(), "", true);
                    assertThat(found.matchCount()).isEqualTo(1);
                    assertThat(found.departments()).filteredOn(department -> department.isMatched())
                            .extracting(department -> department.getDeptCd()).containsExactly(item.getDeptCd());
                    if (item.getParentDeptKey() != null && result.departments().stream()
                            .anyMatch(parent -> parent.getDeptKey().equals(item.getParentDeptKey()))) {
                        assertThat(found.departments()).extracting(department -> department.getDeptKey())
                                .contains(item.getParentDeptKey());
                    }
                }
            }
            var latest = service.getInfo(null, "", "", false);
            if (!dates.isEmpty()) assertThat(latest.reorganization().getReorgKey()).isEqualTo(dates.getFirst().getReorgKey());
            assertThat(service.getInfo(null, "", "no-match-department-popup-82e178", false).matchCount()).isZero();
            assertThat(service.getInfo(null, "%_", "", false).matchCount()).isEqualTo(
                    latest.departments().stream().filter(item -> item.getDeptCd().contains("%_")).count());
        });
    }

}
