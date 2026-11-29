package com.main.app.erp.humen.personnelmove;

import com.main.app.common.scheduler.SchedulerPolicyService;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import com.main.app.erp.humen.manager.ManagerMapper;
import com.main.app.erp.humen.manager.dto.ManagerDto;
import com.main.app.erp.humen.manager.dto.ManagerRequest;
import com.main.app.erp.humen.myprofile.MyProfileMapper;
import com.main.app.erp.humen.myprofile.dto.MyProfileDto;
import com.main.app.official.about.people.PeopleMapper;
import com.main.app.official.news.mission.MissionMapper;
import com.main.app.official.training.outreach.OutreachMapper;
import com.main.app.erp.humen.personnelmove.dto.PersonnelMoveDto.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import java.util.function.Supplier;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 명시적으로 지정한 폐기 가능한 PostgreSQL에서 실제 DDL과 업무 Mapper를 검증한다.
 */
class PersonnelMoveDatabaseTest {
    private static final TenantScope TENANT = new TenantScope(101, 1);
    private static final String PERSON = "a".repeat(80);
    private static final String LEGACY_MAIN = "b".repeat(80);
    private static final String LEGACY_CONCURRENT = "c".repeat(80);
    private static final Audit AUDIT = new Audit("assignment-db-test", "127.0.0.1");
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 9);
    private String schema;
    private JdbcTemplate admin;
    private JdbcTemplate jdbc;
    private TransactionTemplate transaction;
    private PersonnelMoveMapper mapper;
    private SqlSessionTemplate sessions;
    private PersonnelMoveService service;
    private AssignmentApplyService apply;
    private SchedulerPolicyService policy;

    @BeforeEach
    void setUp() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        org.junit.jupiter.api.Assumptions.assumeTrue(url != null && !url.isBlank(),
                "Requires a disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        admin = new JdbcTemplate(new DriverManagerDataSource(url, user, password));
        schema = "assignment_test_" + UUID.randomUUID().toString().replace("-", "");
        admin.execute("CREATE SCHEMA " + schema);
        admin.execute("GRANT USAGE ON SCHEMA " + schema + " TO \"DEV\"");
        var dataSource = new DriverManagerDataSource(url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema + ",public", user, password);
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute(Files.readString(Path.of("docs", "table_prerequisites.sql")).replace("public.", schema + "."));
        for (String table : new String[] { "com_corp", "com_code", "hrm_person", "hrm_org_reorg",
                "hrm_org_dept", "sys_country", "hrm_person_concurrent", "hrm_person_assignment",
                "hrm_person_career", "hrm_person_education", "sys_user" }) {
            jdbc.execute(Files.readString(Path.of("docs", "table", table + ".sql"))
                    .replace("public.", schema + "."));
        }
        seed(TENANT);

        Configuration configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(dataSource);
        factory.setConfiguration(configuration);
        factory.setMapperLocations(java.util.stream.Stream.of(
                "erp/humen/personnelmove/PersonnelMoveMapper.xml", "erp/humen/manager/ManagerMapper.xml",
                "erp/humen/myprofile/MyProfileMapper.xml", "official/about/people/PeopleMapper.xml",
                "official/news/mission/MissionMapper.xml", "official/training/outreach/OutreachMapper.xml")
                .map(resource -> new org.springframework.core.io.ClassPathResource("mapper/" + resource))
                .toArray(org.springframework.core.io.Resource[]::new));
        sessions = new SqlSessionTemplate(factory.getObject());
        mapper = sessions.getMapper(PersonnelMoveMapper.class);
        transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        policy = mock(SchedulerPolicyService.class);
        when(policy.isEnabled(AssignmentApplyService.JOB_CODE)).thenReturn(true);
        apply = new AssignmentApplyService(mapper, policy,
                Clock.fixed(Instant.parse("2026-10-09T03:00:00Z"), ZoneId.of("Asia/Seoul")));
        TenantDomainService domains = mock(TenantDomainService.class);
        when(domains.requireCurrentScope()).thenReturn(TENANT);
        service = new PersonnelMoveService(mapper, apply, domains);
    }

    @AfterEach
    void tearDown() {
        if (admin != null && schema != null) admin.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
    }

    @Test
    void preparedAssignmentsPreserveIdentityAndApplyIdempotently() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM hrm_person_assignment", Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM hrm_person_concurrent", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT concurrent_employee_no FROM hrm_person_concurrent", String.class)).isEqualTo("EMP001_1");
        assertThat(jdbc.queryForObject("SELECT next_concurrent_number FROM hrm_person", Long.class)).isEqualTo(2L);
        assertThat(mapper.selectAssignment(TENANT, LEGACY_MAIN, TODAY).getGradeCode()).isEqualTo("102-010");
        assertThat(mapper.selectAssignment(TENANT, LEGACY_CONCURRENT, TODAY).getConcurrentKey()).isEqualTo(LEGACY_CONCURRENT);
        assertThat(tx(() -> apply.synchronizePerson(TENANT, PERSON))).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT dept_cd FROM hrm_person", String.class)).isEqualTo("D001");
        assertThat(jdbc.queryForObject("SELECT department_code FROM hrm_person_concurrent", String.class)).isEqualTo("D002");
        assertThat(tx(() -> apply.synchronizePerson(TENANT, PERSON))).isZero();
        ConcurrentRequest request = new ConcurrentRequest();
        request.setPersonKey(PERSON);
        Person next = tx(() -> service.setCreateConcurrent(request, AUDIT));
        assertThat(next.getEmployeeNo()).isEqualTo("EMP001_2");
        jdbc.update("UPDATE hrm_person_concurrent SET is_deleted=true,deleted_by='test',deleted_at=NOW() WHERE concurrent_key=?", next.getConcurrentKey());
        assertThat(tx(() -> service.setCreateConcurrent(request, AUDIT)).getEmployeeNo()).isEqualTo("EMP001_3");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM hrm_person", Integer.class)).isEqualTo(1);
    }

    @Test
    void immediateFuturePauseVersionAndHistoryPoliciesUseActualMapper() {
        tx(() -> apply.synchronizePerson(TENANT, PERSON));
        Assignment today = tx(() -> service.setCreate(row(TODAY, 1, "D002", "105-060"), AUDIT));
        assertThat(today.isCurrentEffective()).isTrue();
        assertThat(today.isApplied()).isTrue();
        assertThat(jdbc.queryForObject("SELECT service_status_code FROM hrm_person", String.class)).isEqualTo("101-020");
        assertThat(jdbc.queryForObject("SELECT retire_date FROM hrm_person", LocalDate.class)).isEqualTo(TODAY);
        Assignment future = tx(() -> service.setCreate(row(TODAY.plusDays(1), 1, "D001", "105-010"), AUDIT));
        assertThat(future.isPending()).isTrue();
        assertThat(future.isApplied()).isFalse();
        assertThat(jdbc.queryForObject("SELECT dept_cd FROM hrm_person", String.class)).isEqualTo("D002");
        assertThatThrownBy(() -> tx(() -> service.setCreate(row(TODAY, 1, "D001", "105-010"), AUDIT)))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("중복");
        Assignment legacy = service.getInfo(LEGACY_MAIN);
        legacy.setDeptCd("D002");
        assertThatThrownBy(() -> tx(() -> service.setUpdate(LEGACY_MAIN, legacy, AUDIT)))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("사유");
        legacy.setHistoricalEdit(true);
        legacy.setHistoricalReason("과거 오기 정정");
        tx(() -> service.setUpdate(LEGACY_MAIN, legacy, AUDIT));
        assertThat(jdbc.queryForObject("SELECT applied_assignment_key FROM hrm_person", String.class)).isEqualTo(today.getAssignmentKey());
        assertThat(tx(() -> apply.synchronizePerson(TENANT, PERSON))).isZero();
        legacy.setVersion(1L);
        legacy.setAssignmentDate(TODAY);
        legacy.setAssignmentOrder(2);
        assertThatThrownBy(() -> tx(() -> service.setUpdate(LEGACY_MAIN, legacy, AUDIT)))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("새 발령");
        when(policy.isEnabled(AssignmentApplyService.JOB_CODE)).thenReturn(false);
        when(policy.isBusinessPaused(SchedulerPolicyService.BUSINESS_HRM_ASSIGNMENT)).thenReturn(true);
        Assignment replacement = row(TODAY, 2, "D001", "105-010");
        replacement.setPositionCode(null);
        replacement.setEmploymentTypeCode(null);
        replacement.setJobTitleCode(null);
        Assignment pending = tx(() -> service.setCreate(replacement, AUDIT));
        assertThat(pending.isSyncPaused()).isTrue();
        assertThat(pending.isPending()).isTrue();
        assertThat(jdbc.queryForObject("SELECT service_status_code FROM hrm_person", String.class)).isEqualTo("101-020");
        assertThat(tx(() -> apply.synchronizePerson(TENANT, PERSON))).isZero();
        when(policy.isEnabled(AssignmentApplyService.JOB_CODE)).thenReturn(true);
        when(policy.isBusinessPaused(SchedulerPolicyService.BUSINESS_HRM_ASSIGNMENT)).thenReturn(false);
        assertThat(tx(() -> apply.synchronizePerson(TENANT, PERSON))).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT retire_date FROM hrm_person", LocalDate.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT position_code FROM hrm_person", String.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT employment_type_code FROM hrm_person", String.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT job_title_code FROM hrm_person", String.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT service_status_code FROM hrm_person", String.class)).isEqualTo("101-010");
        pending.setDeptCd("D002");
        Assignment revised = tx(() -> service.setUpdate(pending.getAssignmentKey(), pending, AUDIT));
        assertThat(revised.getVersion()).isEqualTo(1L);
        assertThatThrownBy(() -> tx(() -> service.setUpdate(pending.getAssignmentKey(), pending, AUDIT)))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("다른 사용자");
        tx(() -> { service.delRemove(revised.getAssignmentKey(), revised.getVersion(), false, null, AUDIT); return null; });
        assertThat(jdbc.queryForObject("SELECT applied_assignment_key FROM hrm_person", String.class)).isEqualTo(today.getAssignmentKey());
        assertThat(jdbc.queryForObject("SELECT is_deleted FROM hrm_person_assignment WHERE assignment_key=?", Boolean.class,
                revised.getAssignmentKey())).isTrue();
        tx(() -> { service.delRemove(today.getAssignmentKey(), today.getVersion(), false, null, AUDIT); return null; });
        assertThatThrownBy(() -> tx(() -> {
            service.delRemove(LEGACY_MAIN, 1, true, "삭제", AUDIT); return null;
        })).isInstanceOf(ResponseStatusException.class).hasMessageContaining("유일한 도래");
    }

    @Test
    void concurrentChangesAndSoftDeletionDoNotMutateOriginalMaster() {
        tx(() -> apply.synchronizePerson(TENANT, PERSON));
        Assignment row = row(TODAY, 1, "D002", "105-060");
        row.setScope("concurrent");
        row.setConcurrentKey(LEGACY_CONCURRENT);
        Assignment saved = tx(() -> service.setCreate(row, AUDIT));
        assertThat(saved.getEmployeeNo()).isEqualTo("EMP001_1");
        assertThat(jdbc.queryForObject("SELECT service_status_code FROM hrm_person", String.class)).isEqualTo("101-010");
        assertThat(jdbc.queryForObject("SELECT service_status_code FROM hrm_person_concurrent", String.class)).isEqualTo("101-020");
        tx(() -> { service.delRemove(saved.getAssignmentKey(), saved.getVersion(), false, null, AUDIT); return null; });
        assertThat(jdbc.queryForObject("SELECT service_status_code FROM hrm_person_concurrent", String.class)).isEqualTo("101-010");
        ListQuery query = new ListQuery();
        query.setScope("concurrent");
        query.setSize(1);
        assertThat(service.getPersonnelMoveList(query).getTotalElements()).isEqualTo(1);
        assertThat(service.getPersonnelMoveList(query).getContent().getFirst().getPersonKey()).isEqualTo(PERSON);
        row.setConcurrentKey("d".repeat(80));
        assertThatThrownBy(() -> tx(() -> service.setCreate(row, AUDIT))).isInstanceOf(ResponseStatusException.class);
        Assignment invalid = row(TODAY, 2, "DOES-NOT-EXIST", "105-010");
        assertThatThrownBy(() -> tx(() -> service.setCreate(invalid, AUDIT)))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("부서코드");
        assertThat(mapper.selectCodeOptions(TENANT, "102")).hasSize(3);
    }

    @Test
    void oldHistoryAndFutureMutationsDoNotCatchUpUnappliedDueAssignment() {
        when(policy.isBusinessPaused(SchedulerPolicyService.BUSINESS_HRM_ASSIGNMENT)).thenReturn(true);
        Assignment due = tx(() -> service.setCreate(row(TODAY, 1, "D002", "105-060"), AUDIT));
        assertThat(due.isPending()).isTrue();
        assertThat(jdbc.queryForObject("SELECT applied_assignment_key FROM hrm_person", String.class)).isNull();
        when(policy.isBusinessPaused(SchedulerPolicyService.BUSINESS_HRM_ASSIGNMENT)).thenReturn(false);
        Assignment old = service.getInfo(LEGACY_MAIN);
        old.setHistoricalEdit(true);
        old.setHistoricalReason("기록 내용 수정");
        old.setAssignmentContent("이력 수정만");
        tx(() -> service.setUpdate(LEGACY_MAIN, old, AUDIT));
        Assignment future = tx(() -> service.setCreate(row(TODAY.plusDays(3), 1, "D001", "105-010"), AUDIT));
        future.setDeptCd("D002");
        Assignment futureRevised = tx(() -> service.setUpdate(future.getAssignmentKey(), future, AUDIT));
        tx(() -> { service.delRemove(futureRevised.getAssignmentKey(), futureRevised.getVersion(), false, null, AUDIT); return null; });
        assertThat(jdbc.queryForObject("SELECT applied_assignment_key FROM hrm_person", String.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT dept_cd FROM hrm_person", String.class)).isEqualTo("D001");
        assertThat(tx(() -> apply.synchronizePerson(TENANT, PERSON))).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT applied_assignment_key FROM hrm_person", String.class)).isEqualTo(due.getAssignmentKey());
        assertThat(jdbc.queryForObject("SELECT dept_cd FROM hrm_person", String.class)).isEqualTo("D002");
    }

    @Test
    void dateRangeFiltersAreInclusiveAndInvalidRangesRejected() {
        tx(() -> service.setCreate(row(TODAY, 1, "D002", "105-010"), AUDIT));
        ListQuery query = new ListQuery();
        query.setAssignmentDateFrom(TODAY);
        query.setAssignmentDateTo(TODAY);
        assertThat(service.getPersonnelMoveList(query).getTotalElements()).isEqualTo(1);
        assertThat(service.getPersonnelMoveList(query).getContent()).allSatisfy(row -> assertThat(row.getAssignmentDate()).isEqualTo(TODAY));
        query.setAssignmentDateFrom(TODAY.plusDays(1));
        assertThatThrownBy(() -> service.getPersonnelMoveList(query)).isInstanceOf(ResponseStatusException.class);
        query.setAssignmentDateFrom(LocalDate.of(0, 1, 1));
        assertThatThrownBy(() -> service.getPersonnelMoveList(query)).isInstanceOf(ResponseStatusException.class);
        query.setAssignmentDateFrom(null);
        query.setSort("untrusted SQL");
        assertThatThrownBy(() -> service.getPersonnelMoveList(query)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void leaseLostBeforeCommitRollsBackOnePersonTransaction() {
        java.util.concurrent.atomic.AtomicBoolean lost = new java.util.concurrent.atomic.AtomicBoolean();
        assertThatThrownBy(() -> tx(() -> {
            int count = apply.synchronizePerson(TENANT, PERSON, () -> {
                if (lost.get()) throw new IllegalStateException("lease lost");
            });
            lost.set(true);
            return count;
        })).isInstanceOf(IllegalStateException.class).hasMessageContaining("lease lost");
        assertThat(jdbc.queryForObject("SELECT applied_assignment_key FROM hrm_person", String.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT applied_assignment_key FROM hrm_person_concurrent", String.class)).isNull();
    }

    @Test
    void identicalIdentifiersRemainIsolatedAcrossBranchesAndTenants() {
        var otherBranch = new TenantScope(101, 2);
        var otherTenant = new TenantScope(102, 1);
        seed(otherBranch);
        seed(otherTenant);
        assertThat(mapper.selectSyncTargets()).hasSize(3);
        assertThat(mapper.selectEmployees(TENANT, null, 0, 10)).hasSize(1);
        assertThat(mapper.countEmployees(TENANT, null)).isEqualTo(1);
        assertThat(service.getPersonnelMoveList(new ListQuery()).getTotalElements()).isEqualTo(1);
        assertThat(tx(() -> apply.synchronizePerson(TENANT, PERSON))).isEqualTo(2);
        assertThat(mapper.lockPerson(otherBranch, PERSON).getAppliedAssignmentKey()).isNull();
        assertThat(mapper.lockPerson(otherTenant, PERSON).getAppliedAssignmentKey()).isNull();
        Assignment otherAssignment = row(TODAY, 3, "D001", "105-010");
        otherAssignment.setAssignmentKey("9".repeat(80));
        otherAssignment.setEmployeeNo("EMP001");
        otherAssignment.setDepartmentKey("d".repeat(80));
        assertThat(mapper.insertAssignment(otherBranch, otherAssignment, AUDIT)).isEqualTo(1);
        assertThatThrownBy(() -> service.getInfo(otherAssignment.getAssignmentKey()))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> tx(() -> {
            service.delRemove(otherAssignment.getAssignmentKey(), 0, true, "Wrong branch", AUDIT);
            return null;
        })).isInstanceOf(ResponseStatusException.class);
        assertThat(mapper.selectAssignment(otherBranch, otherAssignment.getAssignmentKey(), TODAY)).isNotNull();
        jdbc.update("""
                INSERT INTO hrm_person(tenant_id,branch_id,person_key,employee_no,name_ko,created_by)
                VALUES(101,2,repeat('9',80),'OTHER','Other','seed')
                """);
        Assignment crossBranch = row(TODAY, 1, "D001", "105-010");
        crossBranch.setPersonKey("9".repeat(80));
        assertThatThrownBy(() -> tx(() -> service.setCreate(crossBranch, AUDIT)))
                .isInstanceOf(ResponseStatusException.class);
        assertThat(mapper.lockPerson(TENANT, "9".repeat(80))).isNull();
    }

    @Test
    void departmentKeyIsResolvedFromTheConfirmedOrganizationOnAssignmentDate() {
        jdbc.update("""
                INSERT INTO hrm_org_reorg(tenant_id,branch_id,reorg_key,reorg_dt,conf_yn,created_by)
                VALUES(101,1,repeat('1',80),?,'Y','seed')
                """, java.sql.Date.valueOf(TODAY.plusDays(1)));
        jdbc.update("""
                INSERT INTO hrm_org_dept(tenant_id,branch_id,dept_key,reorg_key,dept_cd,dept_nm,change_type_cd,dept_sys_cd,created_by)
                VALUES(101,1,repeat('2',80),repeat('1',80),'D001','Next D001','NEW','D001','seed')
                """);
        assertThat(mapper.selectDepartmentKeys(TENANT, "D001", TODAY)).containsExactly("d".repeat(80));
        Assignment input = row(TODAY.plusDays(1), 2, "D001", "105-010");
        input.setDepartmentKey("9".repeat(80));
        Assignment future = tx(() -> service.setCreate(input, AUDIT));
        assertThat(future.getDepartmentKey()).isEqualTo("2".repeat(80));
        assertThat(mapper.selectAssignment(TENANT, LEGACY_MAIN, TODAY).getDepartmentKey()).isEqualTo("d".repeat(80));
        var manager = sessions.getMapper(ManagerMapper.class);
        assertThat(manager.selectAssignmentList(TENANT, PERSON)).extracting(ManagerDto.Assignment::getDeptName)
                .containsExactly("Next D001", "D001");
    }

    @Test
    void relatedReadersAndPersonnelWritesUseNewTablesWithoutChangingResponseFields() {
        seed(new TenantScope(101, 2));
        seed(new TenantScope(102, 1));
        jdbc.execute("""
                INSERT INTO com_code(tenant_id,branch_id,code,code_name,parent_code,created_by)
                SELECT tenant_id,branch_id,c.code,c.code,c.parent_code,'seed' FROM com_corp
                CROSS JOIN (VALUES ('110','000'),('110-010','110'),('102-060','102'),('105-030','105')) c(code,parent_code);
                UPDATE hrm_person SET service_status_code='101-010',grade_code='102-060';
                INSERT INTO hrm_person_career(tenant_id,branch_id,career_key,person_key,hire_date,organization_name,employment_type_code,created_by)
                SELECT tenant_id,branch_id,repeat('4',80),repeat('a',80),'2010-01-01',
                    'Career-'||tenant_id||'-'||branch_id,'104-010','seed' FROM com_corp;
                INSERT INTO hrm_person_education(tenant_id,branch_id,education_key,person_key,school_type_code,school_name,is_final_education,created_by)
                SELECT tenant_id,branch_id,repeat('5',80),repeat('a',80),'110-010',
                    'School-'||tenant_id||'-'||branch_id,true,'seed' FROM com_corp;
                INSERT INTO sys_user(tenant_id,branch_id,user_id,password_hash,user_name,email,created_by,created_at)
                SELECT tenant_id,branch_id,'profile','test-hash',corp_name,'profile@example.test','seed',NOW() FROM com_corp;
                INSERT INTO sys_country(tenant_id,branch_id,country_code,country_name_ko,country_name_en,flag_emoji,created_by)
                SELECT tenant_id,branch_id,'KR','Korea','Korea','KR','seed' FROM com_corp;
                INSERT INTO hrm_person_assignment(tenant_id,branch_id,assignment_key,person_key,employee_no_snapshot,
                    department_key,assignment_date,assignment_order,assignment_type_code,grade_code,dispatch_country_code,assignment_content,created_by)
                SELECT tenant_id,branch_id,repeat('8',80),repeat('a',80),'EMP001',repeat('d',80),
                    CURRENT_DATE-1,1,'105-030','102-060','KR','Dispatch-'||tenant_id||'-'||branch_id,'seed' FROM com_corp;
                """);
        var manager = sessions.getMapper(ManagerMapper.class);
        var profile = sessions.getMapper(MyProfileMapper.class);
        var people = sessions.getMapper(PeopleMapper.class);
        var mission = sessions.getMapper(MissionMapper.class);
        var outreach = sessions.getMapper(OutreachMapper.class);
        var condition = new ManagerDto.SearchCondition();
        condition.setLimit(50);
        for (TenantScope tenant : new TenantScope[] { TENANT, new TenantScope(101, 2), new TenantScope(102, 1) }) {
            String suffix = tenant.tenantId() + "-" + tenant.branchId();
            assertThat(manager.selectPersonList(tenant, condition)).hasSize(1);
            assertThat(manager.countPersonList(tenant, condition)).isEqualTo(1);
            assertThat(manager.selectPersonDetail(tenant, "EMP001").getEmployeeNo()).isEqualTo("EMP001");
            assertThat(manager.selectCareerList(tenant, PERSON)).extracting(ManagerDto.Career::getCompanyName)
                    .containsExactly("Career-" + suffix);
            assertThat(profile.selectCareers(tenant, PERSON)).extracting(MyProfileDto.Career::getCompanyName)
                    .containsExactly("Career-" + suffix);
            assertThat(profile.selectEducations(tenant, PERSON)).extracting(MyProfileDto.Education::getSchoolName)
                    .containsExactly("School-" + suffix);
            assertThat(profile.selectAssignments(tenant, PERSON)).hasSize(2);
            assertThat(profile.selectProfileByUserId(tenant, "profile").getEmployeeLinked()).isFalse();
            assertThat(profile.selectPersonKeyByUserId(tenant, "profile")).isNull();
            assertThat(people.selectPeopleMembers(tenant)).hasSize(1);
            var detailQuery = new com.main.app.official.about.people.dto.PeopleDto.DetailQuery(tenant, "EMP001");
            assertThat(people.selectPeopleCareers(detailQuery).getFirst().getCompanyName()).isEqualTo("Career-" + suffix);
            assertThat(people.selectPeopleEducations(detailQuery).getFirst().getSchoolName()).isEqualTo("School-" + suffix);
            assertThat(mission.getInfo(tenant)).hasSize(1);
            assertThat(mission.getInfo(tenant).getFirst().getAssignmentContent()).isEqualTo("Dispatch-" + suffix);
            assertThat(outreach.getInfo(tenant).getFirst().getAssignmentContent()).isEqualTo("Dispatch-" + suffix);
            assertThat(mapper.countryExists(tenant, "KR")).isTrue();
        }
        jdbc.update("UPDATE sys_country SET is_active=false WHERE tenant_id=101 AND branch_id=1");
        assertThat(mapper.countryExists(TENANT, "KR")).isFalse();
        assertThat(outreach.getInfo(TENANT)).isEmpty();
        assertThat(mission.getInfo(new TenantScope(101, 2))).hasSize(1);
        assertThat(manager.selectCodeOptions(TENANT, "102")).hasSize(4);
        assertThat(manager.selectDepartmentOptions(TENANT)).hasSize(2);
        var request = new ManagerRequest();
        request.setEmployeeNo("NEW");
        request.setNameKo("New");
        assertThat(manager.insertPerson(TENANT, request, "test")).isEqualTo(1);
        assertThat(manager.countByEmployeeNo(TENANT, "NEW")).isEqualTo(1);
        assertThat(manager.countByEmployeeNo(new TenantScope(101, 2), "NEW")).isZero();
        var update = new ManagerDto.BasicInfoUpdate();
        update.setNameKo("Updated");
        var audit = new ManagerDto.Audit("test", "127.0.0.1");
        assertThat(tx(() -> manager.updateBasicInfo(TENANT, PERSON, update, audit))).isEqualTo(1);
        assertThat(manager.selectEmployeeNoForUpdate(TENANT, PERSON)).isEqualTo("EMP001");
        assertThat(manager.updateProfilePhoto(TENANT, PERSON, "/data/profile/test.png", audit)).isEqualTo(1);
        assertThat(manager.selectPersonDetail(new TenantScope(101, 2), "EMP001").getNameKo()).isEqualTo("Test");
        var contact = new MyProfileDto.ContactUpdate();
        contact.setEmail("updated@example.test");
        assertThat(profile.updateOwnContactInfo(TENANT, "profile", contact)).isEqualTo(1);
        assertThat(profile.selectProfileByUserId(new TenantScope(101, 2), "profile").getEmail())
                .isEqualTo("profile@example.test");
    }

    private Assignment row(LocalDate date, int order, String dept, String type) {
        Assignment row = new Assignment();
        row.setPersonKey(PERSON);
        row.setAssignmentDate(date);
        row.setAssignmentOrder(order);
        row.setAssignmentTypeCode(type);
        row.setDeptCd(dept);
        row.setGradeCode("102-020");
        row.setPositionCode("103-010");
        row.setEmploymentTypeCode("104-010");
        row.setJobTitleCode("106-010");
        return row;
    }
    private <T> T tx(Supplier<T> operation) { return transaction.execute(status -> operation.get()); }
    private void seed(TenantScope tenant) {
        jdbc.update("""
                INSERT INTO com_corp(tenant_id,branch_id,corp_name,business_registration_number,chief_name,created_by)
                VALUES (?,?,'Test',?,'Test','seed')
                """, tenant.tenantId(), tenant.branchId(), "test-" + tenant.tenantId() + "-" + tenant.branchId());
        jdbc.update("""
                INSERT INTO com_code(tenant_id,branch_id,code,code_name,parent_code,created_by)
                SELECT ?,?,code,code,parent_code,'seed' FROM (VALUES
                    ('000','000'),('101','000'),('102','000'),('103','000'),('104','000'),('105','000'),('106','000'),
                    ('101-010','101'),('101-020','101'),('102-010','102'),('102-020','102'),('102-050','102'),
                    ('103-010','103'),('104-010','104'),('106-010','106'),('105-010','105'),('105-060','105')
                ) c(code,parent_code)
                """, tenant.tenantId(), tenant.branchId());
        jdbc.update("""
                INSERT INTO hrm_org_reorg(tenant_id,branch_id,reorg_key,reorg_dt,conf_yn,created_by)
                VALUES (?,?,repeat('f',80),'2020-01-01','Y','seed')
                """, tenant.tenantId(), tenant.branchId());
        jdbc.update("""
                INSERT INTO hrm_org_dept(tenant_id,branch_id,dept_key,reorg_key,dept_cd,dept_nm,change_type_cd,dept_sys_cd,created_by)
                SELECT ?,?,repeat(key,80),repeat('f',80),code,code,'NEW',code,'seed'
                FROM (VALUES ('d','D001'),('e','D002')) d(key,code)
                """, tenant.tenantId(), tenant.branchId());
        jdbc.update("""
                INSERT INTO hrm_person(tenant_id,branch_id,person_key,employee_no,name_ko,dept_cd,grade_code,next_concurrent_number,created_by)
                VALUES (?,?,?,'EMP001','Test','D001','102-010',2,'seed')
                """, tenant.tenantId(), tenant.branchId(), PERSON);
        jdbc.update("""
                INSERT INTO hrm_person_concurrent(tenant_id,branch_id,concurrent_key,person_key,concurrent_employee_no,concurrent_number,created_by)
                VALUES (?,?,?,?,'EMP001_1',1,'seed')
                """, tenant.tenantId(), tenant.branchId(), LEGACY_CONCURRENT, PERSON);
        jdbc.update("""
                INSERT INTO hrm_person_assignment(tenant_id,branch_id,assignment_key,person_key,employee_no_snapshot,concurrent_key,
                    department_key,assignment_date,assignment_order,assignment_type_code,grade_code,created_by)
                VALUES (?,?,?,?,'EMP001',NULL,repeat('d',80),?,1,'105-010','102-010','seed'),
                       (?,?,?,?,'EMP001_1',?,repeat('e',80),?,1,'105-010','102-010','seed')
                """, tenant.tenantId(), tenant.branchId(), LEGACY_MAIN, PERSON, java.sql.Date.valueOf(TODAY.minusDays(10)),
                tenant.tenantId(), tenant.branchId(), LEGACY_CONCURRENT, PERSON, LEGACY_CONCURRENT,
                java.sql.Date.valueOf(TODAY.minusDays(5)));
    }
}
