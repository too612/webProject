package com.main.app.erp.humen.organization;

import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import com.main.app.erp.humen.organization.dto.OrganizationDto;
import com.main.app.erp.humen.organization.dto.OrganizationRequest;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrganizationServiceTest {

    private OrganizationMapper mapper;
    private OrganizationService service;
    private final TenantScope scope = new TenantScope(101, 2);
    private final String ip = "127.0.0.1";

    @BeforeEach
    void setUp() {
        mapper = mock(OrganizationMapper.class);
        var domains = mock(TenantDomainService.class);
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(mapper.lockScope(scope)).thenReturn(scope.branchId());
        service = new OrganizationService(mapper, domains);
    }

    @Test
    void createReorgClonesLatestConfirmedSnapshotAtReorgDate() {
        OrganizationRequest.ReorgCreate request = new OrganizationRequest.ReorgCreate();
        request.setReorgDt("2027-01-01");
        request.setReorgTitle("2027 조직개편");
        when(mapper.selectActiveReorgKey(scope, "2027-01-01")).thenReturn("source");
        when(mapper.insertReorg(scope, request, "editor", ip)).thenReturn("target");
        when(mapper.selectReorg(scope, "target")).thenReturn(reorg("target", "N", "Y"));
        when(mapper.selectDepartmentList(scope, "target")).thenReturn(List.of());
        when(mapper.selectDepartmentHistory(scope, "target")).thenReturn(List.of());

        service.createReorg(request, "editor", ip);

        verify(mapper).cloneDepartments(scope, "source", "target", "editor", ip);
    }

    @Test
    void activeReorgUsesRequestedBaseDate() {
        when(mapper.selectActiveReorgKey(scope, "2026-10-10")).thenReturn(null);

        service.getActiveReorg("2026-10-10");

        verify(mapper).selectActiveReorgKey(scope, "2026-10-10");
    }

    @Test
    void confirmOnlyConfirmsTargetSnapshot() {
        OrganizationDto.ReorgDetail detail = reorg("draft", "N", "Y");
        detail.setDepartments(List.of(department("root", null, 1)));
        when(mapper.selectReorg(scope, "draft")).thenReturn(detail);
        when(mapper.selectDepartmentList(scope, "draft")).thenReturn(detail.getDepartments());
        when(mapper.selectDepartmentHistory(scope, "draft")).thenReturn(List.of());
        when(mapper.confirmReorg(scope, "draft", "editor", ip)).thenReturn(1);

        service.confirmReorg("draft", "editor", ip);

        verify(mapper).confirmReorg(scope, "draft", "editor", ip);
    }

    @Test
    void movingDepartmentUpdatesAllDescendantLevels() {
        OrganizationDto.Department root = department("root", null, 1);
        OrganizationDto.Department target = department("target", "root", 2);
        OrganizationDto.Department moving = department("moving", "root", 2);
        OrganizationDto.Department child = department("child", "moving", 3);
        root.setSortOrder(1);
        target.setSortOrder(1);
        moving.setSortOrder(2);
        child.setSortOrder(1);
        stubDraft(List.of(root, target, moving, child));
        when(mapper.updateDepartmentPlacement(scope, "draft", "moving", "target", 3, 1, "editor", ip))
                .thenReturn(1);

        service.changeParent("draft", "moving", "target", "editor", ip);

        verify(mapper).updateDescendantLevels(scope, "draft", "moving", 1, "editor", ip);
        verify(mapper).insertDepartmentHistory(
                scope, "draft", "moving", "moving", "D-moving", 2, "D-moving", 3,
                "MOVE", "상위 부서와 표시 순서를 변경했습니다.", "editor", ip);
    }

    @Test
    void movingDepartmentWithinSameParentReordersSiblings() {
        OrganizationDto.Department root = department("root", null, 1);
        OrganizationDto.Department first = department("first", "root", 2);
        OrganizationDto.Department moving = department("moving", "root", 2);
        OrganizationDto.Department last = department("last", "root", 2);
        root.setSortOrder(1);
        first.setSortOrder(1);
        moving.setSortOrder(2);
        last.setSortOrder(3);
        stubDraft(List.of(root, first, moving, last));
        when(mapper.updateDepartmentPlacement(scope, "draft", "moving", "root", 2, 1, "editor", ip))
                .thenReturn(1);
        when(mapper.updateDepartmentSortOrder(scope, "draft", "first", 2, "editor", ip)).thenReturn(1);

        OrganizationRequest.DepartmentPlacement request = new OrganizationRequest.DepartmentPlacement();
        request.setParentDeptKey("root");
        request.setTargetIndex(0);
        service.moveDepartment("draft", "moving", request, "editor", ip);

        verify(mapper).updateDepartmentPlacement(scope, "draft", "moving", "root", 2, 1, "editor", ip);
        verify(mapper).updateDepartmentSortOrder(scope, "draft", "first", 2, "editor", ip);
        verify(mapper).insertDepartmentHistory(
                scope, "draft", "moving", "moving", "D-moving", 2, "D-moving", 2,
                "MOVE", "동일 레벨 내 순서를 변경했습니다. (2 → 1)", "editor", ip);
    }

    @Test
    void movingDepartmentToRootUsesRequestedSiblingIndex() {
        OrganizationDto.Department root = department("root", null, 1);
        OrganizationDto.Department moving = department("moving", "root", 2);
        root.setSortOrder(1);
        moving.setSortOrder(1);
        stubDraft(List.of(root, moving));
        when(mapper.updateDepartmentPlacement(scope, "draft", "moving", null, 1, 1, "editor", ip))
                .thenReturn(1);
        when(mapper.updateDepartmentSortOrder(scope, "draft", "root", 2, "editor", ip)).thenReturn(1);

        OrganizationRequest.DepartmentPlacement request = new OrganizationRequest.DepartmentPlacement();
        request.setParentDeptKey(null);
        request.setTargetIndex(0);
        service.moveDepartment("draft", "moving", request, "editor", ip);

        verify(mapper).updateDepartmentPlacement(scope, "draft", "moving", null, 1, 1, "editor", ip);
        verify(mapper).updateDepartmentSortOrder(scope, "draft", "root", 2, "editor", ip);
        verify(mapper).updateDescendantLevels(scope, "draft", "moving", -1, "editor", ip);
    }

    @Test
    void movingDepartmentBelowItsDescendantIsRejected() {
        OrganizationDto.Department root = department("root", null, 1);
        OrganizationDto.Department moving = department("moving", "root", 2);
        OrganizationDto.Department child = department("child", "moving", 3);
        stubDraft(List.of(root, moving, child));

        assertThatThrownBy(() -> service.changeParent("draft", "moving", "child", "editor", ip))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("하위 부서");

        verify(mapper, never()).updateDepartmentPlacement(
                any(), anyString(), anyString(), any(), anyInt(), anyInt(), anyString(), anyString());
    }

    @Test
    void controllerUsesVerifiedUserAndCurrentRequestIp() {
        var users = mock(com.main.app.common.auth.UserService.class);
        var target = mock(OrganizationService.class);
        var request = new org.springframework.mock.web.MockHttpServletRequest();
        request.setRemoteAddr(ip);
        when(users.requireCurrentUser(request)).thenReturn(
                new com.main.app.common.auth.dto.UserDto.CurrentUser(1L, "editor", "name",
                        null, null, "A", null, null, null, null, null));
        new OrganizationController(target, users).confirm("draft", request);
        verify(users).requireCurrentUser(request);
        verify(target).confirmReorg("draft", "editor", ip);
    }

    @Test
    void inactiveScopeCannotBeChanged() {
        when(mapper.lockScope(scope)).thenReturn(null);
        assertThatThrownBy(() -> service.confirmReorg("draft", "editor", ip))
                .isInstanceOf(IllegalStateException.class);
        verify(mapper, never()).selectReorg(any(), anyString());
    }

    @Test
    void realDatabaseKeepsOrganizationOperationsWithinEachBranch() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        org.junit.jupiter.api.Assumptions.assumeTrue(url != null && !url.isBlank(),
                "Requires a disposable PostgreSQL test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        var admin = new org.springframework.jdbc.core.JdbcTemplate(
                new org.springframework.jdbc.datasource.DriverManagerDataSource(url, user, password));
        String schema = "org_test_" + java.util.UUID.randomUUID().toString().replace("-", "");
        admin.execute("CREATE SCHEMA " + schema);
        try {
            admin.execute("GRANT USAGE ON SCHEMA " + schema + " TO \"DEV\"");
            var dataSource = new org.springframework.jdbc.datasource.DriverManagerDataSource(
                    url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema + ",public", user, password);
            var jdbc = new org.springframework.jdbc.core.JdbcTemplate(dataSource);
            for (String table : List.of("com_corp", "hrm_person", "hrm_org_reorg", "hrm_org_dept", "hrm_org_dept_hist")) {
                jdbc.execute(java.nio.file.Files.readString(java.nio.file.Path.of("docs", "table", table + ".sql"))
                        .replace("public.", schema + "."));
            }
            String reorg = "a".repeat(80);
            String root = "b".repeat(80);
            String child = "c".repeat(80);
            String otherReorg = "d".repeat(80);
            for (TenantScope item : List.of(new TenantScope(101, 1), new TenantScope(101, 2), new TenantScope(102, 1))) {
                long tenant = item.tenantId();
                long branch = item.branchId();
                String label = tenant + "-" + branch;
                jdbc.update("INSERT INTO com_corp (tenant_id,branch_id,corp_name,business_registration_number,chief_name,created_by) VALUES (?,?,'test',?,'test','seed')", tenant, branch, "business-" + label);
                jdbc.update("INSERT INTO hrm_person (tenant_id,branch_id,person_key,employee_no,name_ko,dept_cd,created_by) VALUES (?,?,?,'E1',?,'D000001','seed')", tenant, branch, "e".repeat(80), "person-" + label);
                jdbc.update("INSERT INTO hrm_org_reorg (tenant_id,branch_id,reorg_key,reorg_dt,conf_yn,created_by) VALUES (?,?,?,'2020-01-01','Y','seed')", tenant, branch, reorg);
                jdbc.update("INSERT INTO hrm_org_dept (tenant_id,branch_id,reorg_key,dept_key,dept_cd,dept_nm,dept_sys_cd,change_type_cd,chef_emp_no,created_by) VALUES (?,?,?,?,'D000001',?,'D000001','NEW','E1','seed')", tenant, branch, reorg, root, "root-" + label);
                jdbc.update("INSERT INTO hrm_org_dept (tenant_id,branch_id,reorg_key,dept_key,dept_cd,dept_nm,dept_sys_cd,change_type_cd,parent_dept_key,dept_level,created_by) VALUES (?,?,?,?,'D000002','child','D000002','NEW',?,2,'seed')", tenant, branch, reorg, child, root);
            }
            jdbc.update("INSERT INTO hrm_org_reorg (tenant_id,branch_id,reorg_key,reorg_dt,created_by) VALUES (101,2,?,'2021-01-01','seed')", otherReorg);
            jdbc.update("INSERT INTO hrm_org_reorg (tenant_id,branch_id,reorg_key,reorg_dt,created_by,is_deleted,deleted_by,deleted_at) VALUES (101,1,?,'2019-01-01','seed',true,'seed',now())", "f".repeat(80));
            jdbc.update("INSERT INTO hrm_org_dept (tenant_id,branch_id,reorg_key,dept_key,dept_cd,dept_nm,dept_sys_cd,change_type_cd,created_by,is_deleted,deleted_by,deleted_at) VALUES (101,1,?,?,'D000000','deleted','D000000','NEW','seed',true,'seed',now())", reorg, "1".repeat(80));

            var config = new org.apache.ibatis.session.Configuration();
            config.setMapUnderscoreToCamelCase(true);
            var factory = new org.mybatis.spring.SqlSessionFactoryBean();
            factory.setDataSource(dataSource);
            factory.setConfiguration(config);
            factory.setMapperLocations(new org.springframework.core.io.ClassPathResource(
                    "mapper/erp/humen/organization/OrganizationMapper.xml"));
            var realMapper = new org.mybatis.spring.SqlSessionTemplate(factory.getObject()).getMapper(OrganizationMapper.class);
            var domains = mock(TenantDomainService.class);
            var a = new TenantScope(101, 1);
            var b = new TenantScope(101, 2);
            when(domains.requireCurrentScope()).thenReturn(a);
            var realService = new OrganizationService(realMapper, domains);
            var tx = new org.springframework.transaction.support.TransactionTemplate(
                    new org.springframework.jdbc.datasource.DataSourceTransactionManager(dataSource));

            var list = tx.execute(status -> realService.getReorgList(0, 10, null));
            assertThat(list.getTotalElements()).isEqualTo(1);
            assertThat(list.getContent().getFirst().getDepartmentCount()).isEqualTo(2);
            var original = tx.execute(status -> realService.getReorg(reorg));
            assertThat(original.getDepartments()).extracting(OrganizationDto.Department::getDeptNm).containsExactly("root-101-1", "child");
            assertThat(original.getDepartments().getFirst().getChefName()).isEqualTo("person-101-1");
            assertThat(original.getDepartments().getFirst().getMemberCount()).isEqualTo(1);
            assertThatThrownBy(() -> tx.execute(status -> realService.getReorg(otherReorg)))
                    .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
            assertThatThrownBy(() -> tx.executeWithoutResult(
                    status -> realService.confirmReorg(otherReorg, "editor", ip)))
                    .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
            var deletedDate = new OrganizationRequest.ReorgCreate();
            deletedDate.setReorgDt("2019-01-01");
            assertThatThrownBy(() -> tx.execute(status -> realService.createReorg(deletedDate, "editor", ip)))
                    .isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
            var repeated = new OrganizationRequest.ReorgCreate();
            repeated.setReorgDt("2028-01-01");
            tx.executeWithoutResult(status -> {
                realService.createReorg(repeated, "editor", ip);
                assertThatThrownBy(() -> realService.createReorg(repeated, "editor", ip))
                        .isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
                status.setRollbackOnly();
            });

            var create = new OrganizationRequest.ReorgCreate();
            create.setReorgDt("2027-01-01");
            create.setReorgTitle("new");
            var draft = tx.execute(status -> realService.createReorg(create, "editor", ip));
            assertThat(draft.getDepartments()).hasSize(2);
            String clonedRoot = draft.getDepartments().getFirst().getDeptKey();
            String clonedChild = draft.getDepartments().getLast().getDeptKey();
            assertThat(draft.getDepartments().getLast().getParentDeptKey()).isEqualTo(clonedRoot);
            assertThat(jdbc.queryForObject("SELECT created_by FROM hrm_org_reorg WHERE tenant_id=101 AND branch_id=1 AND reorg_key=?", String.class, draft.getReorgKey())).isEqualTo("editor");
            assertThat(jdbc.queryForObject("SELECT host(created_ip) FROM hrm_org_reorg WHERE tenant_id=101 AND branch_id=1 AND reorg_key=?", String.class, draft.getReorgKey())).isEqualTo(ip);

            var add = new OrganizationRequest.DepartmentCreate();
            add.setDeptNm("new-root");
            tx.executeWithoutResult(status -> realService.addDepartment(draft.getReorgKey(), add, "editor", ip));
            var updated = tx.execute(status -> realService.getReorg(draft.getReorgKey()));
            var newRoot = updated.getDepartments().stream().filter(item -> "new-root".equals(item.getDeptNm())).findFirst().orElseThrow();
            assertThat(newRoot.getDeptCd()).isEqualTo("D000003");
            var edit = new OrganizationRequest.DepartmentUpdate();
            edit.setDeptNm("renamed");
            tx.executeWithoutResult(status -> realService.updateDepartment(draft.getReorgKey(), newRoot.getDeptKey(), edit, "editor", ip));
            assertThat(jdbc.queryForObject("SELECT host(updated_ip) FROM hrm_org_dept WHERE tenant_id=101 AND branch_id=1 AND dept_key=?", String.class, newRoot.getDeptKey())).isEqualTo(ip);
            tx.executeWithoutResult(status -> realService.changeParent(draft.getReorgKey(), clonedRoot, newRoot.getDeptKey(), "editor", ip));
            var moved = tx.execute(status -> realService.getReorg(draft.getReorgKey()));
            assertThat(moved.getDepartments().stream().filter(item -> item.getDeptKey().equals(clonedChild)).findFirst().orElseThrow().getDeptLevel()).isEqualTo(3);
            assertThat(moved.getHistories()).hasSize(3);
            assertThat(jdbc.queryForObject("SELECT updated_by FROM hrm_org_dept WHERE tenant_id=101 AND branch_id=1 AND dept_key=?", String.class, clonedChild)).isEqualTo("editor");
            assertThat(jdbc.queryForObject("SELECT dept_level FROM hrm_org_dept WHERE tenant_id=101 AND branch_id=2 AND dept_key=?", Integer.class, child)).isEqualTo(2);
            assertThat(jdbc.queryForObject("SELECT dept_level FROM hrm_org_dept WHERE tenant_id=102 AND branch_id=1 AND dept_key=?", Integer.class, child)).isEqualTo(2);

            tx.executeWithoutResult(status -> {
                realService.removeDepartment(draft.getReorgKey(), clonedChild, "editor", ip);
                status.setRollbackOnly();
            });
            assertThat(tx.execute(status -> realService.getReorg(draft.getReorgKey())).getDepartments()).hasSize(3);
            tx.executeWithoutResult(status -> realService.confirmReorg(draft.getReorgKey(), "editor", ip));
            assertThat(tx.execute(status -> realService.getReorg(draft.getReorgKey())).getConfYn()).isEqualTo("Y");
            assertThat(realMapper.selectReorg(b, reorg).getReorgTitle()).isNull();

            var executor = java.util.concurrent.Executors.newFixedThreadPool(2);
            try (var connection = dataSource.getConnection()) {
                connection.setAutoCommit(false);
                try {
                    try (var statement = connection.prepareStatement(
                            "SELECT branch_id FROM com_corp WHERE tenant_id=? AND branch_id=? FOR UPDATE")) {
                        statement.setLong(1, a.tenantId());
                        statement.setLong(2, a.branchId());
                        try (var result = statement.executeQuery()) { assertThat(result.next()).isTrue(); }
                    }
                    var started = new java.util.concurrent.CountDownLatch(1);
                    var same = executor.submit(() -> tx.execute(status -> {
                        started.countDown();
                        return realMapper.lockScope(a);
                    }));
                    assertThat(started.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
                    var different = executor.submit(() -> tx.execute(status -> realMapper.lockScope(b)));
                    assertThat(different.get(5, java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(b.branchId());
                    assertThatThrownBy(() -> same.get(300, java.util.concurrent.TimeUnit.MILLISECONDS))
                            .isInstanceOf(java.util.concurrent.TimeoutException.class);
                    connection.commit();
                    assertThat(same.get(5, java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(a.branchId());
                } finally {
                    connection.rollback();
                }
            } finally {
                executor.shutdownNow();
            }
        } finally {
            admin.execute("DROP SCHEMA " + schema + " CASCADE");
        }
    }

    private void stubDraft(List<OrganizationDto.Department> departments) {
        OrganizationDto.ReorgDetail detail = reorg("draft", "N", "Y");
        detail.setDepartments(new ArrayList<>(departments));
        when(mapper.selectReorg(scope, "draft")).thenReturn(detail);
        when(mapper.selectDepartmentList(scope, "draft")).thenReturn(detail.getDepartments());
        when(mapper.selectDepartmentHistory(scope, "draft")).thenReturn(List.of());
    }

    private OrganizationDto.ReorgDetail reorg(String key, String confYn, String useYn) {
        OrganizationDto.ReorgDetail detail = new OrganizationDto.ReorgDetail();
        detail.setReorgKey(key);
        detail.setConfYn(confYn);
        detail.setUseYn(useYn);
        detail.setDepartments(new ArrayList<>());
        detail.setHistories(new ArrayList<>());
        return detail;
    }

    private OrganizationDto.Department department(String key, String parentKey, int level) {
        OrganizationDto.Department department = new OrganizationDto.Department();
        department.setDeptKey(key);
        department.setDeptCd("D-" + key);
        department.setParentDeptKey(parentKey);
        department.setDeptLevel(level);
        return department;
    }
}
