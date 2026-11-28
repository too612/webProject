package com.main.app.official.about.pastor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import java.util.List;

import javax.sql.rowset.RowSetMetaDataImpl;
import javax.sql.rowset.RowSetProvider;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.executor.parameter.ParameterHandler;
import org.apache.ibatis.executor.resultset.DefaultResultSetHandler;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.RowBounds;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import com.main.app.common.attachment.AttachmentService;
import com.main.app.common.attachment.dto.AttachmentDto;
import com.main.app.common.context.RequestContext;
import com.main.app.common.context.RequestContextMapper;
import com.main.app.common.context.RequestContextService;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantRequestFilter;
import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.pastor.dto.PastorDto;
import com.main.app.official.about.pastor.dto.PastorDto.DeleteCommand;
import com.main.app.official.about.pastor.dto.PastorDto.SaveCommand;
import com.main.app.official.about.pastor.dto.PastorRequest;

class PastorServiceTest {

    private static final TenantScope SCOPE = new TenantScope(1, 2);
    private static final String ACTOR = "authenticated-user";
    private static final String CLIENT_IP = "192.0.2.15";
    private static final RequestContext CONTEXT = new RequestContext(SCOPE, ACTOR, CLIENT_IP, null);

    private final PastorMapper pastorMapper = mock(PastorMapper.class);
    private final AttachmentService attachmentService = mock(AttachmentService.class);
    private final TenantDomainService tenantDomainService = mock(TenantDomainService.class);
    private final RequestContextMapper contextMapper = mock(RequestContextMapper.class);
    private final PastorService pastorService = new PastorService(
            pastorMapper, attachmentService, new RequestContextService(tenantDomainService, contextMapper));

    private MockHttpServletRequest request;

    @BeforeEach
    void setRequestContext() {
        request = new MockHttpServletRequest("POST", "/api/official/about/pastor/setCreate");
        request.setRemoteAddr(CLIENT_IP);
        request.getSession().setAttribute("userId", ACTOR);
        request.getSession().setAttribute(TenantRequestFilter.SESSION_SCOPE, SCOPE);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        when(tenantDomainService.requireCurrentScope()).thenReturn(SCOPE);
        when(contextMapper.selectContextUser(SCOPE, ACTOR)).thenReturn(new RequestContextMapper.ContextUser(ACTOR, null));
    }

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void createUsesAuthenticatedActorAndUploadsThroughSharedAttachmentService() {
        PastorRequest body = new PastorRequest();
        List<MultipartFile> files = List.of(mock(MultipartFile.class));
        when(pastorMapper.insertProfile(any())).thenReturn(1);

        pastorService.setCreate(body, files);

        var command = ArgumentCaptor.forClass(SaveCommand.class);
        verify(pastorMapper).insertProfile(command.capture());
        assertThat(command.getValue()).isEqualTo(new SaveCommand(
                CONTEXT, "기관정보", null, "담임목사",
                null, null, null, null, null, null));
        assertThat(body.getCorpName()).isNull();
        assertThat(body.getChiefName()).isNull();
        verify(attachmentService).saveScopeFiles("pastor", files, null, 1,
                com.main.app.common.attachment.AttachmentFilePolicy.IMAGES);
    }

    @Test
    void getInfoCombinesProfileAndAttachmentsInCurrentScope() {
        var profile = new PastorDto();
        profile.setChiefName("Pastor");
        var file = new AttachmentDto();
        file.setFileId(19L);
        when(pastorMapper.selectProfile(SCOPE)).thenReturn(profile);
        when(attachmentService.getScopeFileList("pastor")).thenReturn(List.of(file));

        assertThat(pastorService.getInfo()).isSameAs(profile);
        assertThat(profile.getFileList()).containsExactly(file);
        verify(pastorMapper).selectProfile(SCOPE);
        verify(attachmentService).getScopeFileList("pastor");
    }

    @Test
    void missingProfileDoesNotFetchAttachments() {
        when(pastorMapper.selectProfile(SCOPE)).thenReturn(null);

        assertThat(pastorService.getInfo()).isNull();
        verifyNoInteractions(attachmentService);
    }

    @Test
    void updateRejectsFilesOutsidePastorReference() {
        PastorRequest body = new PastorRequest();
        body.setDeletedFileIds(List.of(19L));
        when(pastorMapper.updateProfile(any())).thenReturn(1);
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "첨부파일을 찾을 수 없습니다."))
                .when(attachmentService).saveScopeFiles("pastor", List.of(), List.of(19L), 1,
                        com.main.app.common.attachment.AttachmentFilePolicy.IMAGES);

        assertThatThrownBy(() -> pastorService.setUpdate(body, List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");

        verify(attachmentService).saveScopeFiles("pastor", List.of(), List.of(19L), 1,
                com.main.app.common.attachment.AttachmentFilePolicy.IMAGES);
    }

    @Test
    void updatePassesNewFilesAndDeletedIdsToSharedAttachmentService() {
        PastorRequest body = new PastorRequest();
        body.setDeletedFileIds(List.of(19L));
        List<MultipartFile> files = List.of(mock(MultipartFile.class));
        when(pastorMapper.updateProfile(any())).thenReturn(1);

        pastorService.setUpdate(body, files);

        verify(attachmentService).saveScopeFiles("pastor", files, List.of(19L), 1,
                com.main.app.common.attachment.AttachmentFilePolicy.IMAGES);
    }

    @Test
    void clientCannotRaisePastorAttachmentLimit() {
        var body = new PastorRequest();
        body.setAttachmentMaxFiles(100);
        when(pastorMapper.insertProfile(any())).thenReturn(1);

        pastorService.setCreate(body, List.of());

        verify(attachmentService).saveScopeFiles("pastor", List.of(), null, 1,
                com.main.app.common.attachment.AttachmentFilePolicy.IMAGES);
    }

    @Test
    void updateCopiesProfileFieldsAndDeleteUsesOnlyServerContext() {
        PastorRequest body = new PastorRequest();
        body.setCorpName("Church");
        body.setBusinessRegistrationNumber("123");
        body.setChiefName("Pastor");
        body.setPhoneNumber("1234");
        body.setPostalCode("12345");
        body.setAddressLine1("Address");
        body.setAddressLine2("Detail");
        body.setIntroduction("<p>Introduction</p>");
        body.setDisplayMode("single-image");
        var expected = new SaveCommand(
                CONTEXT, "Church", "123", "Pastor",
                "1234", "12345", "Address", "Detail", "<p>Introduction</p>", "single-image");
        when(pastorMapper.updateProfile(expected)).thenReturn(1);
        var deletion = new DeleteCommand(CONTEXT);
        when(pastorMapper.softDeleteProfile(deletion)).thenReturn(1);

        pastorService.setUpdate(body, List.of());
        pastorService.delRemove();

        verify(pastorMapper).updateProfile(expected);
        verify(pastorMapper).softDeleteProfile(deletion);
        verify(attachmentService).softDeleteScopeFiles("pastor");
    }

    @Test
    void createAndUpdateApplyTheSameDefaultsAndCopyTheSameFields() {
        var defaults = new PastorRequest();
        defaults.setCorpName(" ");
        defaults.setChiefName("");
        var details = new PastorRequest();
        details.setCorpName("Church");
        details.setBusinessRegistrationNumber("123");
        details.setChiefName("Pastor");
        details.setPhoneNumber("1234");
        details.setPostalCode("12345");
        details.setAddressLine1("Address");
        details.setAddressLine2("Detail");
        details.setIntroduction("Introduction");
        var defaultCommand = new SaveCommand(CONTEXT, "기관정보", null, "담임목사", null, null, null, null, null, null);
        var detailCommand = new SaveCommand(CONTEXT, "Church", "123", "Pastor", "1234", "12345", "Address", "Detail", "Introduction", null);
        when(pastorMapper.insertProfile(any())).thenReturn(1);
        when(pastorMapper.updateProfile(any())).thenReturn(1);

        pastorService.setCreate(defaults, List.of());
        pastorService.setUpdate(defaults, List.of());
        pastorService.setCreate(details, List.of());
        pastorService.setUpdate(details, List.of());

        verify(pastorMapper).insertProfile(defaultCommand);
        verify(pastorMapper).updateProfile(defaultCommand);
        verify(pastorMapper).insertProfile(detailCommand);
        verify(pastorMapper).updateProfile(detailCommand);
        assertThat(defaults.getCorpName()).isEqualTo(" ");
        assertThat(defaults.getChiefName()).isEmpty();
    }

    @Test
    void mapperProxyBindsFlatParametersForEveryOperation() throws Exception {
        var configuration = mapperConfiguration();
        var session = mock(SqlSession.class);
        when(session.getConfiguration()).thenReturn(configuration);
        var mapper = configuration.getMapper(PastorMapper.class, session);
        var save = new SaveCommand(
                CONTEXT, "Church", "123", "Pastor",
                "1234", "12345", "Address", "Detail", "Introduction", "single-image");
        save.setChiefName("Updated Pastor");
        var deletion = new DeleteCommand(CONTEXT);
        String namespace = PastorMapper.class.getName() + ".";

        mapper.selectProfile(SCOPE);
        mapper.insertProfile(save);
        mapper.updateProfile(save);
        mapper.softDeleteProfile(deletion);
        verify(session).selectOne(namespace + "selectProfile", SCOPE);
        verify(session).update(namespace + "insertProfile", save);
        verify(session).update(namespace + "updateProfile", save);
        verify(session).update(namespace + "softDeleteProfile", deletion);

        assertBindings(configuration, "selectProfile", SCOPE,
                List.of(SCOPE.tenantId(), SCOPE.branchId()));
        assertBindings(configuration, "insertProfile", save, List.of(
                "Church", "123", "Updated Pastor", "1234", "12345", "Address", "Detail",
                "Introduction", "single-image", ACTOR, CLIENT_IP, SCOPE.tenantId(), SCOPE.branchId()));
        assertBindings(configuration, "updateProfile", save, List.of(
                "Church", "123", "Updated Pastor", "1234", "12345", "Address", "Detail", "Introduction",
                "single-image", ACTOR, CLIENT_IP, SCOPE.tenantId(), SCOPE.branchId()));
        assertBindings(configuration, "softDeleteProfile", deletion,
                List.of(ACTOR, CLIENT_IP, SCOPE.tenantId(), SCOPE.branchId()));
    }

    @Test
    void invalidDisplayModeIsRejectedBeforeSaving() {
        var body = new PastorRequest();
        body.setDisplayMode("invalid");

        assertThatThrownBy(() -> pastorService.setCreate(body, List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("400");
        assertThatThrownBy(() -> pastorService.setUpdate(body, List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("400");
        verifyNoInteractions(pastorMapper, attachmentService);
    }

    @Test
    void deletingMissingProfileDoesNotDeleteAttachments() {
        when(pastorMapper.softDeleteProfile(any())).thenReturn(0);

        assertThatThrownBy(pastorService::delRemove)
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(attachmentService);
    }

    @Test
    void mapsProfileWithoutBindingLegacyPhotoPathToMissingDtoField() throws Exception {
        var configuration = mapperConfiguration();
        var mappedStatement = configuration.getMappedStatement(PastorMapper.class.getName() + ".selectProfile");
        var boundSql = mappedStatement.getBoundSql(SCOPE);

        try (var rows = RowSetProvider.newFactory().createCachedRowSet()) {
            var metadata = new RowSetMetaDataImpl();
            String[] columns = {"tenant_id", "branch_id", "chief_name", "photo_path"};
            metadata.setColumnCount(columns.length);
            for (int i = 0; i < columns.length; i++) {
                metadata.setColumnName(i + 1, columns[i]);
                metadata.setColumnLabel(i + 1, columns[i]);
                metadata.setColumnType(i + 1, i < 2 ? Types.BIGINT : Types.VARCHAR);
            }
            rows.setMetaData(metadata);
            rows.moveToInsertRow();
            rows.updateLong(1, SCOPE.tenantId());
            rows.updateLong(2, SCOPE.branchId());
            rows.updateString(3, "Pastor");
            rows.updateString(4, "/legacy/photo.jpg");
            rows.insertRow();
            rows.moveToCurrentRow();
            rows.beforeFirst();

            // CachedRowSet의 미지원 isClosed 호출만 대체하고 실제 행 변환은 MyBatis로 검증한다.
            var resultSet = spy(rows);
            doReturn(false).when(resultSet).isClosed();
            var statement = mock(Statement.class);
            var connection = mock(Connection.class);
            var databaseMetadata = mock(DatabaseMetaData.class);
            when(statement.getResultSet()).thenReturn(resultSet);
            when(statement.getConnection()).thenReturn(connection);
            when(connection.getMetaData()).thenReturn(databaseMetadata);
            var handler = new DefaultResultSetHandler(
                    mock(Executor.class), mappedStatement, mock(ParameterHandler.class),
                    null, boundSql, RowBounds.DEFAULT);

            List<Object> results = handler.handleResultSets(statement);

            assertThat(results).hasSize(1);
            assertThat(results.getFirst()).isInstanceOfSatisfying(PastorDto.class, profile -> {
                assertThat(profile.getTenantId()).isEqualTo(SCOPE.tenantId());
                assertThat(profile.getBranchId()).isEqualTo(SCOPE.branchId());
                assertThat(profile.getChiefName()).isEqualTo("Pastor");
            });
        }
    }

    private Configuration mapperConfiguration() throws Exception {
        var configuration = new Configuration();
        String resource = "mapper/official/about/pastor/PastorMapper.xml";
        try (var input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        return configuration;
    }

    private void assertBindings(Configuration configuration, String method, Object command,
            List<Object> expected) throws Exception {
        var mappedStatement = configuration.getMappedStatement(PastorMapper.class.getName() + "." + method);
        var boundSql = mappedStatement.getBoundSql(command);
        var statement = mock(PreparedStatement.class);
        configuration.newParameterHandler(mappedStatement, command, boundSql).setParameters(statement);
        assertThat(boundSql.getParameterMappings()).hasSize(expected.size());
        for (int i = 0; i < expected.size(); i++) {
            Object value = expected.get(i);
            if (value instanceof Long number) {
                verify(statement).setLong(i + 1, number);
            } else {
                verify(statement).setString(i + 1, (String) value);
            }
        }
    }
}
