package com.main.app.official.about.history;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionTemplate;

import com.main.app.common.attachment.AttachmentService;
import com.main.app.common.attachment.dto.AttachmentDto;
import com.main.app.common.context.RequestContext;
import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.history.dto.HistoryRequest;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class HistoryServiceDatabaseTest {
    private static final TenantScope A = new TenantScope(101, 1);
    private static final TenantScope B = new TenantScope(101, 2);
    private final ObjectMapper json = new ObjectMapper();
    private final AttachmentService attachments = mock(AttachmentService.class);
    private UnpooledDataSource source;
    private String schema;
    private String url;
    private String user;
    private String password;
    private HistoryService service;
    private TransactionTemplate transaction;
    private HistoryMapper mapper;

    @BeforeEach
    void prepare() throws Exception {
        url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable tenant test database");
        user = System.getenv("TENANT_TEST_DB_USER");
        password = System.getenv("TENANT_TEST_DB_PASSWORD");
        schema = "history_test_" + UUID.randomUUID().toString().replace("-", "");
        try (var connection = DriverManager.getConnection(url, user, password);
                var sql = connection.createStatement()) {
            sql.execute("CREATE SCHEMA " + schema);
        }
        source = new UnpooledDataSource("org.postgresql.Driver",
                url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema, user, password);
        try (var connection = source.getConnection(); var sql = connection.createStatement()) {
            sql.execute(Files.readString(Path.of("docs", "table_prerequisites.sql")).replace("public.", schema + "."));
            for (String file : List.of("com_corp.sql", "org_history_year.sql", "org_history_event.sql")) {
                sql.execute(Files.readString(Path.of("docs", "table", file)).replace("public.", schema + "."));
            }
            sql.execute("""
                    INSERT INTO com_corp
                        (tenant_id, branch_id, corp_name, business_registration_number, chief_name, created_by)
                    VALUES (101, 1, 'A', '101-1', 'test', 'fixture'), (101, 2, 'B', '101-2', 'test', 'fixture');
                    INSERT INTO org_history_year
                        (tenant_id, branch_id, history_id, year_label, year_no, created_by)
                    VALUES (101, 1, 9007199254740993, '2020', 2020, 'original'),
                           (101, 2, 9007199254740993, '2020', 2020, 'original');
                    INSERT INTO org_history_event
                        (tenant_id, branch_id, event_id, history_id, event_date, description, images, created_by)
                    VALUES (101, 1, 9007199254740994, 9007199254740993, '01.01', 'A', '["/legacy,a.png"]', 'original'),
                           (101, 2, 9007199254740994, 9007199254740993, '01.01', 'B', '[]', 'original');
                    """);
        }
        var config = new Configuration(new Environment("history-service", new SpringManagedTransactionFactory(), source));
        config.setMapUnderscoreToCamelCase(true);
        String resource = "mapper/official/about/history/HistoryMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
        }
        mapper = new SqlSessionTemplate(new SqlSessionFactoryBuilder().build(config)).getMapper(HistoryMapper.class);
        var manager = new DataSourceTransactionManager(source);
        transaction = new TransactionTemplate(manager);
        var proxy = new ProxyFactory(new HistoryService(mapper, attachments, json));
        proxy.addAdvice(new TransactionInterceptor(manager, new AnnotationTransactionAttributeSource()));
        service = (HistoryService) proxy.getProxy();
    }

    @AfterEach
    void cleanup() throws Exception {
        if (schema != null) {
            try (var connection = DriverManager.getConnection(url, user, password);
                    var sql = connection.createStatement()) {
                sql.execute("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }

    private HistoryRequest request(String body) {
        return json.readValue(body, HistoryRequest.class);
    }

    private HistoryRequest existing(String description) {
        return request("""
                {"timeline":[{"historyId":"9007199254740993","year":"2020",
                  "events":[{"eventId":"9007199254740994","date":"01.02","description":"%s",
                             "images":["/legacy,a.png"]}]}]}
                """.formatted(description));
    }

    @Test
    void preservesIdsImagesAuditAndOtherBranchWithoutLegacyTables() throws Exception {
        service.setUpdate(new RequestContext(A, "operator", "127.0.0.1", null), existing("Edited"));
        var actual = service.getHistory(A).getTimeline().getFirst();
        assertThat(actual.getHistoryId()).isEqualTo("9007199254740993");
        assertThat(actual.getEvents().getFirst().getEventId()).isEqualTo("9007199254740994");
        assertThat(actual.getEvents().getFirst().getImages()).containsExactly("/legacy,a.png");
        assertThat(service.getHistory(B).getTimeline().getFirst().getEvents().getFirst().getDescription()).isEqualTo("B");
        try (var connection = source.getConnection(); var sql = connection.createStatement();
                var rows = sql.executeQuery("SELECT created_by, updated_by, updated_ip::text FROM org_history_event WHERE branch_id=1")) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getString(1)).isEqualTo("original");
            assertThat(rows.getString(2)).isEqualTo("operator");
            assertThat(rows.getString(3)).isEqualTo("127.0.0.1/32");
        }
    }

    @Test
    void deletesSoftlyAllowsSameYearAgainAndPreservesHiddenRows() throws Exception {
        try (var connection = source.getConnection(); var sql = connection.createStatement()) {
            sql.execute("""
                    INSERT INTO org_history_year
                        (tenant_id, branch_id, history_id, year_label, year_no, use_yn, created_by)
                    VALUES (101, 1, 77, '2010', 2010, 'N', 'fixture');
                    INSERT INTO org_history_event
                        (tenant_id, branch_id, event_id, history_id, event_date, description, use_yn, created_by)
                    VALUES (101, 1, 88, 9007199254740993, '01.01', 'hidden', 'N', 'fixture');
                    """);
        }
        service.setUpdate(new RequestContext(A, "operator", null, null), existing("Edited"));
        assertThat(mapper.selectStoredEvents(A)).hasSize(2);
        service.setUpdate(new RequestContext(A, "operator", null, null), request("{\"timeline\":[]}"));
        assertThat(mapper.selectStoredYears(A)).extracting(y -> y.getHistoryId()).containsExactly(77L);
        service.setCreate(new RequestContext(A, "operator", null, null), request("""
                {"timeline":[{"year":"2020","events":[{"date":"01.01","description":"New"}]}]}
                """));
        assertThat(service.getHistory(A).getTimeline()).hasSize(1);
        assertThat(service.getHistory(A).getTimeline().getFirst().getHistoryId()).isNotEqualTo("9007199254740993");
        service.delRemove(new RequestContext(A, "operator", null, null));
        assertThat(mapper.selectStoredYears(A)).isEmpty();
        assertThat(mapper.selectStoredEvents(A)).isEmpty();
        assertThat(service.getHistory(B).getTimeline()).hasSize(1);
        try (var connection = source.getConnection(); var sql = connection.createStatement();
                var rows = sql.executeQuery("SELECT count(*) FROM org_history_year WHERE branch_id=1 AND is_deleted AND deleted_by='operator'")) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getInt(1)).isEqualTo(3);
        }
    }

    @Test
    void rejectsForeignStaleDuplicateAndWrongParentIdsWithoutMutation() throws Exception {
        try (var connection = source.getConnection(); var sql = connection.createStatement()) {
            sql.execute("""
                    INSERT INTO org_history_year
                        (tenant_id, branch_id, history_id, year_label, year_no, created_by)
                    VALUES (101, 2, 444, '2022', 2022, 'other-branch')
                    """);
        }
        for (String body : List.of(
                """
                {"timeline":[{"historyId":"444","year":"2020","events":[]}]}
                """,
                """
                {"timeline":[{"year":"2021","events":[{"eventId":"9007199254740994","date":"01.01","description":"wrong parent"}]}]}
                """,
                """
                {"timeline":[{"year":"2020","events":[]},{"year":"2020","events":[]}]}
                """)) {
            assertThatThrownBy(() -> service.setUpdate(new RequestContext(A, "operator", null, null), request(body)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        service.delRemove(new RequestContext(A, "operator", null, null));
        assertThatThrownBy(() -> service.setUpdate(new RequestContext(A, "operator", null, null), existing("Stale")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.getHistory(A).getTimeline()).isEmpty();
        assertThat(service.getHistory(B).getTimeline()).hasSize(2);
    }

    @Test
    void retainsSharedImagesAndDeletesOnlyUnreferencedFiles() throws Exception {
        var file = new AttachmentDto();
        file.setTenantId(101L);
        file.setBranchId(1L);
        file.setFileId(123L);
        file.setPgmId("history");
        when(attachments.getFile(123L)).thenReturn(file);
        when(attachments.softDeleteFile(123L)).thenReturn(true);
        try (var connection = source.getConnection(); var sql = connection.createStatement()) {
            sql.execute("""
                    UPDATE org_history_event SET images='["123","/legacy,a.png"]' WHERE branch_id=1;
                    INSERT INTO org_history_event
                        (tenant_id, branch_id, event_id, history_id, event_date, description, images, created_by)
                    VALUES (101, 1, 90, 9007199254740993, '01.01', 'shared', '["123"]', 'fixture')
                    """);
        }
        var retained = existing("Retained");
        retained.getTimeline().getFirst().getEvents().getFirst().setImages(List.of("00123", "/legacy,a.png"));
        service.setUpdate(new RequestContext(A, "operator", null, null), retained);
        assertThat(mapper.selectStoredEvents(A)).hasSize(1);
        verify(attachments, never()).softDeleteFile(anyLong());
        retained.setDeletedFileIds(List.of(123L));
        assertThatThrownBy(() -> service.setUpdate(new RequestContext(A, "operator", null, null), retained))
                .isInstanceOf(IllegalArgumentException.class);
        verify(attachments, never()).softDeleteFile(anyLong());
        service.setUpdate(new RequestContext(A, "operator", null, null), existing("Removed"));
        verify(attachments).softDeleteFile(123L);
        assertThat(service.getHistory(A).getTimeline().getFirst().getEvents().getFirst().getImages())
                .containsExactly("/legacy,a.png");
    }

    @Test
    void swapsYearsAndRollsBackWhenImageDeletionFails() {
        service.setUpdate(new RequestContext(A, "operator", null, null), request("""
                {"timeline":[{"historyId":"9007199254740993","year":"2021","events":[]},
                             {"year":"2020","events":[]}]}
                """));
        var years = service.getHistory(A).getTimeline();
        var swap = request("""
                {"timeline":[{"historyId":"9007199254740993","year":"2020","events":[]},
                             {"historyId":"%s","year":"2021","events":[]}]}
                """.formatted(years.get(1).getHistoryId()));
        service.setUpdate(new RequestContext(A, "operator", null, null), swap);
        var file = new AttachmentDto();
        file.setTenantId(101L);
        file.setBranchId(1L);
        file.setFileId(123L);
        file.setPgmId("history");
        when(attachments.getFile(123L)).thenReturn(file);
        try (var connection = source.getConnection(); var sql = connection.createStatement()) {
            sql.execute("""
                    INSERT INTO org_history_event
                        (tenant_id, branch_id, history_id, event_date, description, images, created_by)
                    VALUES (101, 1, 9007199254740993, '01.01', 'with image', '["123"]', 'fixture')
                    """);
        } catch (java.sql.SQLException exception) {
            throw new AssertionError(exception);
        }
        when(attachments.softDeleteFile(123L)).thenThrow(new IllegalStateException("File failure"));
        assertThatThrownBy(() -> service.delRemove(new RequestContext(A, "operator", null, null))).hasMessage("File failure");
        assertThat(service.getHistory(A).getTimeline()).hasSize(2);
        assertThat(mapper.selectStoredEvents(A)).hasSize(1);
    }

    @Test
    void serializesEmptyTimelineWritersAndRejectsCrossBranchImages() throws Exception {
        var file = new AttachmentDto();
        file.setTenantId(101L);
        file.setBranchId(2L);
        file.setFileId(123L);
        file.setPgmId("history");
        when(attachments.getFile(123L)).thenReturn(file);
        var invalid = existing("Invalid image");
        invalid.getTimeline().getFirst().getEvents().getFirst().setImages(List.of("123"));
        assertThatThrownBy(() -> service.setUpdate(new RequestContext(A, "operator", null, null), invalid))
                .isInstanceOf(IllegalArgumentException.class);
        verify(attachments, never()).softDeleteFile(anyLong());
        service.delRemove(new RequestContext(A, "operator", null, null));
        var started = new CountDownLatch(1);
        try (var executor = Executors.newSingleThreadExecutor()) {
            var result = transaction.execute(status -> {
                assertThat(mapper.lockScope(A)).isEqualTo(1L);
                var pending = executor.submit(() -> {
                    started.countDown();
                    service.setCreate(new RequestContext(A, "writer", null, null),
                            request("{\"timeline\":[{\"year\":\"2022\",\"events\":[]}]}"));
                });
                try {
                    assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
                    assertThatThrownBy(() -> pending.get(250, TimeUnit.MILLISECONDS))
                            .isInstanceOf(java.util.concurrent.TimeoutException.class);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(exception);
                }
                return pending;
            });
            result.get(5, TimeUnit.SECONDS);
            assertThat(service.getHistory(A).getTimeline()).extracting(y -> y.getYear()).containsExactly("2022");
        }
    }
}
