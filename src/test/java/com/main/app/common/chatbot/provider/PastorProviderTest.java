package com.main.app.common.chatbot.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import java.util.List;
import java.util.Map;

import javax.sql.rowset.RowSetMetaDataImpl;
import javax.sql.rowset.RowSetProvider;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.executor.parameter.ParameterHandler;
import org.apache.ibatis.executor.resultset.DefaultResultSetHandler;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.RowBounds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.main.app.common.chatbot.provider.ChatbotPastorMapper.Profile;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;

class PastorProviderTest {

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void chatbotServiceUsesCurrentScopeAndPropagatesResolutionFailure() {
        var mapper = mock(ChatbotPastorMapper.class);
        var domains = mock(TenantDomainService.class);
        var service = new ChatbotPastorService(mapper, domains);
        var scope = new TenantScope(101, 2);
        var profile = new Profile();
        var request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        when(domains.requireRequestScope(request)).thenReturn(scope);
        when(mapper.selectProfile(scope)).thenReturn(profile);

        assertThat(service.getInfo()).isSameAs(profile);
        verify(mapper).selectProfile(scope);

        var failingMapper = mock(ChatbotPastorMapper.class);
        var failingDomains = mock(TenantDomainService.class);
        when(failingDomains.requireRequestScope(request)).thenThrow(new IllegalStateException("No scope"));
        assertThatThrownBy(() -> new ChatbotPastorService(failingMapper, failingDomains).getInfo())
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(failingMapper);

        RequestContextHolder.resetRequestAttributes();
        assertThatThrownBy(service::getInfo).isInstanceOf(IllegalStateException.class)
                .hasMessage("담임목사 정보를 요청한 HTTP 범위를 확인할 수 없습니다.");
    }

    @Test
    void providerKeepsExistingAnswerAndMissingProfileBehavior() {
        var service = mock(ChatbotPastorService.class);
        var profile = new Profile();
        profile.setChiefName("Pastor");
        profile.setIntroduction("<p>First line</p><p>Second line</p>");
        when(service.getInfo()).thenReturn(profile).thenReturn(null);
        var provider = new PastorProvider(service);

        assertThat(provider.resolve("")).isEqualTo(Map.of(
                "chief_name", "Pastor", "introduction", "First line\nSecond line"));
        assertThat(provider.resolve("")).isEqualTo(Map.of(
                "chief_name", "등록된 담임목사 정보가 없습니다.", "introduction", ""));
    }

    @Test
    void existingProfileWithEmptyFieldsRetainsMissingValueMessages() {
        var service = mock(ChatbotPastorService.class);
        when(service.getInfo()).thenReturn(new Profile());

        assertThat(new PastorProvider(service).resolve("")).isEqualTo(Map.of(
                "chief_name", "등록된 담임목사 정보가 없습니다.",
                "introduction", "등록된 담임목사 소개가 없습니다."));
    }

    @Test
    void providerCondensesLongIntroduction() {
        var service = mock(ChatbotPastorService.class);
        var profile = new Profile();
        profile.setIntroduction("a".repeat(151));
        when(service.getInfo()).thenReturn(profile);

        assertThat(new PastorProvider(service).resolve("").get("introduction"))
                .isEqualTo("a".repeat(150) + "…");
    }

    @Test
    void mapperBindsScopeAndMapsAnExistingProfileEvenWhenTextIsNull() throws Exception {
        var configuration = new Configuration();
        String resource = "mapper/common/chatbot/provider/ChatbotPastorMapper.xml";
        try (var input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var mapped = configuration.getMappedStatement(ChatbotPastorMapper.class.getName() + ".selectProfile");
        var scope = new TenantScope(101, 2);
        var boundSql = mapped.getBoundSql(scope);
        assertThat(boundSql.getSql()).contains(
                "tenant_id = ?", "branch_id = ?", "NOT is_deleted", "is_active", "NOT pastor_profile_deleted");
        var prepared = mock(PreparedStatement.class);
        configuration.newParameterHandler(mapped, scope, boundSql).setParameters(prepared);
        verify(prepared).setLong(1, 101L);
        verify(prepared).setLong(2, 2L);

        try (var rows = RowSetProvider.newFactory().createCachedRowSet()) {
            var metadata = new RowSetMetaDataImpl();
            String[] columns = {"tenant_id", "branch_id", "chief_name", "introduction"};
            metadata.setColumnCount(columns.length);
            for (int i = 0; i < columns.length; i++) {
                metadata.setColumnName(i + 1, columns[i]);
                metadata.setColumnLabel(i + 1, columns[i]);
                metadata.setColumnType(i + 1, i < 2 ? Types.BIGINT : Types.VARCHAR);
            }
            rows.setMetaData(metadata);
            rows.moveToInsertRow();
            rows.updateLong(1, 101L);
            rows.updateLong(2, 2L);
            rows.updateNull(3);
            rows.updateNull(4);
            rows.insertRow();
            rows.moveToCurrentRow();
            rows.beforeFirst();

            var resultSet = spy(rows);
            doReturn(false).when(resultSet).isClosed();
            var statement = mock(Statement.class);
            var connection = mock(Connection.class);
            when(statement.getResultSet()).thenReturn(resultSet);
            when(statement.getConnection()).thenReturn(connection);
            when(connection.getMetaData()).thenReturn(mock(DatabaseMetaData.class));
            var handler = new DefaultResultSetHandler(
                    mock(Executor.class), mapped, mock(ParameterHandler.class), null, boundSql, RowBounds.DEFAULT);

            List<Object> results = handler.handleResultSets(statement);
            assertThat(results).hasSize(1);
            assertThat(results.getFirst()).isInstanceOfSatisfying(Profile.class, profile -> {
                assertThat(profile.getTenantId()).isEqualTo(101L);
                assertThat(profile.getBranchId()).isEqualTo(2L);
                assertThat(profile.getChiefName()).isNull();
                assertThat(profile.getIntroduction()).isNull();
            });
        }
    }
}
