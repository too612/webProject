package com.main.app.common.chatbot.provider;

import com.main.app.official.worship.time.TimeService;
import com.main.app.official.worship.time.TimeMapper;
import com.main.app.official.worship.time.TimeController;
import com.main.app.official.worship.time.dto.TimeDto;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WorshipTimeProviderTest {

    @Test
    void timeReplacementLocksTheCurrentScopeAndRecordsTheActor() {
        var mapper = mock(TimeMapper.class);
        var domains = mock(TenantDomainService.class);
        var scope = new TenantScope(101, 2);
        var row = item("주일", "예배", "10시");
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(mapper.lockScope(scope)).thenReturn(2L);
        when(mapper.insertItem(scope, row, "operator", "192.0.2.1")).thenReturn(1);

        new TimeService(mapper, domains).setUpdate(List.of(row), "operator", "192.0.2.1");

        verify(mapper).lockScope(scope);
        verify(mapper).deleteAllItems(scope, "operator", "192.0.2.1");
        verify(mapper).insertItem(scope, row, "operator", "192.0.2.1");
        assertThat(row.getOrderNo()).isEqualTo(1);
    }

    @Test
    void timeWriteRequiresAnAuthenticatedActor() {
        var service = mock(TimeService.class);
        var controller = new TimeController(service);
        assertThatThrownBy(() -> controller.setUpdate(List.of(), new MockHttpServletRequest()))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode().value()).isEqualTo(401));
        verifyNoInteractions(service);
    }

    @Test
    void timeWriteUsesTheAuthenticatedPrincipalAndRequestIp() {
        var service = mock(TimeService.class);
        var request = new MockHttpServletRequest();
        request.setUserPrincipal(() -> "operator");
        request.setRemoteAddr("192.0.2.1");

        new TimeController(service).setUpdate(List.of(), request);

        verify(service).setUpdate(List.of(), "operator", "192.0.2.1");
    }

    @Test
    void timeReplacementRejectsAnUnsuccessfulInsert() {
        var mapper = mock(TimeMapper.class);
        var domains = mock(TenantDomainService.class);
        var scope = new TenantScope(101, 2);
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(mapper.lockScope(scope)).thenReturn(2L);

        assertThatThrownBy(() -> new TimeService(mapper, domains)
                .setUpdate(List.of(item("주일", "예배", "10시")), "operator", null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void timeSqlScopesReadsAndSoftDeletesToTheCurrentBranch() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable empty database");
        String dbUser = System.getenv("TENANT_TEST_DB_USER");
        String dbPassword = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, dbUser, dbPassword);
        var configuration = new Configuration(new Environment("worship-time-test", new JdbcTransactionFactory(), source));
        configuration.setMapUnderscoreToCamelCase(true);
        String resource = "mapper/official/worship/time/TimeMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        String chatbotResource = "mapper/common/chatbot/provider/ChatbotWorshipTimeMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(chatbotResource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, chatbotResource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);
        try (var connection = DriverManager.getConnection(url, dbUser, dbPassword)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    statement.execute(Files.readString(Path.of("docs", "table", "hrm_worship_time.sql")));
                    statement.execute("""
                            CREATE TEMP TABLE com_corp (
                                tenant_id bigint, branch_id bigint, is_active boolean, is_deleted boolean
                            );
                            INSERT INTO com_corp VALUES (101,1,true,false), (101,2,true,false),
                                (102,1,true,false), (103,1,false,false);
                            """);
                    var mapper = session.getMapper(TimeMapper.class);
                    var chatbotMapper = session.getMapper(ChatbotWorshipTimeMapper.class);
                    var a = new TenantScope(101, 1);
                    var b = new TenantScope(101, 2);
                    var c = new TenantScope(102, 1);
                    var row = item("주일", "예배", "10시");
                    row.setOrderNo(1);
                    assertThat(mapper.lockScope(a)).isEqualTo(1L);
                    assertThat(mapper.lockScope(new TenantScope(103, 1))).isNull();
                    assertThat(mapper.insertItem(a, row, "operator", "192.0.2.1")).isEqualTo(1);
                    assertThat(mapper.insertItem(b, row, "operator", null)).isEqualTo(1);
                    assertThat(mapper.insertItem(c, row, "operator", null)).isEqualTo(1);
                    assertThat(mapper.deleteAllItems(a, "operator", "192.0.2.1")).isEqualTo(1);
                    assertThat(mapper.selectTimeItems(a)).isEmpty();
                    assertThat(mapper.selectTimeItems(b)).hasSize(1);
                    assertThat(mapper.selectTimeItems(c)).hasSize(1);
                    assertThat(chatbotMapper.selectItems(a)).isEmpty();
                    assertThat(chatbotMapper.selectItems(b))
                            .extracting(ChatbotWorshipTimeMapper.Item::getTitle).containsExactly("예배");
                    assertThat(chatbotMapper.selectItems(c))
                            .extracting(ChatbotWorshipTimeMapper.Item::getTitle).containsExactly("예배");
                    var savepoint = connection.setSavepoint();
                    assertThat(mapper.deleteAllItems(b, "operator", null)).isEqualTo(1);
                    var invalid = item("주일", null, "10시");
                    invalid.setOrderNo(1);
                    assertThatThrownBy(() -> mapper.insertItem(b, invalid, "operator", null))
                            .isInstanceOf(RuntimeException.class);
                    connection.rollback(savepoint);
                    session.clearCache();
                    assertThat(mapper.selectTimeItems(b)).hasSize(1);
                    try (var rows = statement.executeQuery("""
                            SELECT is_deleted, use_yn, deleted_by, updated_ip::text
                            FROM hrm_worship_time WHERE tenant_id=101 AND branch_id=1
                            """)) {
                        assertThat(rows.next()).isTrue();
                        assertThat(rows.getBoolean(1)).isTrue();
                        assertThat(rows.getString(2)).isEqualTo("N");
                        assertThat(rows.getString(3)).isEqualTo("operator");
                        assertThat(rows.getString(4)).isEqualTo("192.0.2.1/32");
                    }
                } finally {
                    connection.rollback();
                }
            }
        }
    }

    @Test
    void timeServiceRollsBackFailedReplacementAndSerializesSameBranchWrites() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable empty database");
        String dbUser = System.getenv("TENANT_TEST_DB_USER");
        String dbPassword = System.getenv("TENANT_TEST_DB_PASSWORD");
        String schema = "worship_test_" + UUID.randomUUID().toString().replace("-", "");
        try (var connection = DriverManager.getConnection(url, dbUser, dbPassword);
                var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
        }
        try {
            var source = new UnpooledDataSource("org.postgresql.Driver",
                    url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema, dbUser, dbPassword);
            try (var connection = source.getConnection(); var statement = connection.createStatement()) {
                statement.execute(Files.readString(Path.of("docs", "table", "hrm_worship_time.sql"))
                        .replace("public.", schema + "."));
                statement.execute("""
                        CREATE TABLE com_corp (
                            tenant_id bigint, branch_id bigint, is_active boolean, is_deleted boolean
                        );
                        INSERT INTO com_corp VALUES (101,1,true,false), (101,2,true,false);
                        INSERT INTO hrm_worship_time (tenant_id,branch_id,category,title,time,created_by)
                        VALUES (101,1,'Sunday','Original A','10','fixture'),
                               (101,2,'Sunday','Original B','11','fixture')
                        """);
            }
            var configuration = new Configuration(new Environment("worship-service-test",
                    new SpringManagedTransactionFactory(), source));
            String resource = "mapper/official/worship/time/TimeMapper.xml";
            try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
                assertThat(input).isNotNull();
                new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
            }
            var mapper = new SqlSessionTemplate(new SqlSessionFactoryBuilder().build(configuration))
                    .getMapper(TimeMapper.class);
            var manager = new DataSourceTransactionManager(source);
            var transaction = new TransactionTemplate(manager);
            var domains = mock(TenantDomainService.class);
            var scope = new TenantScope(101, 1);
            when(domains.requireCurrentScope()).thenReturn(scope);
            var proxy = new ProxyFactory(new TimeService(mapper, domains));
            proxy.addAdvice(new TransactionInterceptor(manager, new AnnotationTransactionAttributeSource()));
            var service = (TimeService) proxy.getProxy();

            assertThatThrownBy(() -> service.setUpdate(List.of(item("Sunday", null, "10")), "operator", null))
                    .isInstanceOf(RuntimeException.class);
            assertThat(service.getTimeItems()).extracting(TimeDto::getTitle).containsExactly("Original A");
            assertThat(mapper.selectTimeItems(new TenantScope(101, 2)))
                    .extracting(TimeDto::getTitle).containsExactly("Original B");

            var started = new CountDownLatch(1);
            try (var executor = Executors.newSingleThreadExecutor()) {
                var pending = transaction.execute(status -> {
                    assertThat(mapper.lockScope(scope)).isEqualTo(1L);
                    var future = executor.submit(() -> {
                        started.countDown();
                        service.setUpdate(List.of(item("Sunday", "Replacement", "12")), "operator", null);
                    });
                    try {
                        assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
                        assertThatThrownBy(() -> future.get(250, TimeUnit.MILLISECONDS))
                                .isInstanceOf(TimeoutException.class);
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        throw new AssertionError(exception);
                    }
                    return future;
                });
                assertThat(pending).isNotNull();
                pending.get(5, TimeUnit.SECONDS);
            }
            assertThat(service.getTimeItems()).extracting(TimeDto::getTitle).containsExactly("Replacement");
            assertThat(mapper.selectTimeItems(new TenantScope(101, 2)))
                    .extracting(TimeDto::getTitle).containsExactly("Original B");
        } finally {
            try (var connection = DriverManager.getConnection(url, dbUser, dbPassword);
                    var statement = connection.createStatement()) {
                statement.execute("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }

    @Test
    void filtersByRequestedHour() {
        ChatbotWorshipTimeService service = mock(ChatbotWorshipTimeService.class);
        when(service.getTimeItems()).thenReturn(List.of(
                chatbotItem("새벽예배", "새벽기도회", "매일 오전 5시"),
                chatbotItem("주일예배", "주일저녁 찬양예배", "주일 오후 7시")));

        String reply = new WorshipTimeProvider(service).resolve("7시 예배 있어?").get("worship_items");

        assertTrue(reply.contains("주일저녁 찬양예배"));
        assertTrue(!reply.contains("새벽기도회"));
    }

    @Test
    void filtersDawnPrayerByDayCategory() {
        ChatbotWorshipTimeService service = mock(ChatbotWorshipTimeService.class);
        when(service.getTimeItems()).thenReturn(List.of(
                chatbotItem("새벽예배", "새벽기도회", "매일 오전 5시"),
                chatbotItem("주일예배", "주일오전 축제예배", "주일 오전 11시")));

        String reply = new WorshipTimeProvider(service).resolve("새벽기도 언제야?").get("worship_items");

        assertTrue(reply.contains("새벽기도회"));
        assertTrue(!reply.contains("주일오전 축제예배"));
    }

    @Test
    void reportsWhenRequestedHourDoesNotExist() {
        ChatbotWorshipTimeService service = mock(ChatbotWorshipTimeService.class);
        when(service.getTimeItems()).thenReturn(List.of(chatbotItem("새벽예배", "새벽기도회", "매일 오전 5시")));

        String reply = new WorshipTimeProvider(service).resolve("8시 예배 있어?").get("worship_items");

        assertTrue(reply.contains("8시에 등록된 예배가 없습니다."));
    }

    private TimeDto item(String category, String title, String time) {
        TimeDto item = new TimeDto();
        item.setCategory(category);
        item.setTitle(title);
        item.setTime(time);
        return item;
    }

    private ChatbotWorshipTimeMapper.Item chatbotItem(String category, String title, String time) {
        var item = new ChatbotWorshipTimeMapper.Item();
        item.setCategory(category);
        item.setTitle(title);
        item.setTime(time);
        return item;
    }
}