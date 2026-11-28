package com.main.app.common.attachment;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.DriverManager;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.main.app.common.tenant.TenantScope;

class AttachmentDraftMapperDatabaseTest {
    @Test
    void draftLinkingAndPathLookupRespectScopeAndUploader() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var config = new Configuration(new Environment("attachment-draft", new JdbcTransactionFactory(), source));
        String resource = "mapper/common/attachment/AttachmentMapper.xml";
        try (var input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(config);
        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                statement.execute("""
                        CREATE TEMP TABLE com_file (
                          tenant_id bigint, branch_id bigint, file_id bigint, pgm_id text, ref_id text,
                          file_path text, relative_path text, uploader_id text, file_usage text,
                          is_deleted boolean, updated_by text, updated_at timestamptz, updated_ip inet,
                          del_dt timestamp, deleted_at timestamptz, deleted_by text
                        );
                        CREATE TEMP TABLE com_post (content_html text);
                        INSERT INTO com_post VALUES ('<img src="/api/common/files/1/download">'),
                                                    ('<img src="/data/history/referenced.png">');
                        INSERT INTO com_file
                          (tenant_id,branch_id,file_id,pgm_id,ref_id,file_path,relative_path,uploader_id,
                           file_usage,is_deleted,updated_by,updated_at,updated_ip) VALUES
                          (1,1,1,'post','draft-01234567-89ab-cdef-0123-456789abcdef','old','old',
                           'actor','editor',false,NULL,NULL,NULL),
                          (1,1,2,'post','draft-01234567-89ab-cdef-0123-456789abcdef','other','other',
                           'other','editor',false,NULL,NULL,NULL),
                          (1,2,3,'post','draft-01234567-89ab-cdef-0123-456789abcdef','branch','branch',
                           'actor','editor',false,NULL,NULL,NULL),
                          (1,1,4,'post','42','deleted','history/old.png','actor','attachment',true,NULL,NULL,NULL),
                          (1,1,5,'post','42','attachment','attachment','actor','attachment',false,NULL,NULL,NULL)
                        """);
                var mapper = session.getMapper(AttachmentMapper.class);
                var scope = new TenantScope(1, 1);
                String draft = "draft-01234567-89ab-cdef-0123-456789abcdef";
                assertThat(mapper.selectDraftEditorFiles(scope, draft, "actor"))
                        .extracting(item -> item.getFileId()).containsExactly(1L);
                assertThat(mapper.selectFileByRelativePath(scope, "old").getUploaderId()).isEqualTo("actor");
                assertThat(mapper.existsPostFileReference("/api/common/files/1/download", "old")).isTrue();
                assertThat(mapper.existsPostFileReference("/api/common/files/2/download", "history/referenced.png")).isTrue();
                assertThat(mapper.existsPostFileReference("/api/common/files/3/download", null)).isFalse();
                try (var contents = mapper.selectPostEditorContents()) {
                    assertThat(contents).containsExactlyInAnyOrder(
                            "<img src=\"/api/common/files/1/download\">",
                            "<img src=\"/data/history/referenced.png\">");
                }
                assertThat(mapper.attachDraftEditorFile(scope, 2L, draft, "42", "new", "new", "actor", "192.0.2.1"))
                        .isZero();
                assertThat(mapper.attachDraftEditorFile(scope, 1L, draft, "42", "new", "new", "actor", "192.0.2.1"))
                        .isEqualTo(1);
                assertThat(mapper.selectFileByRelativePath(scope, "new").getRefId()).isEqualTo("42");
                assertThat(mapper.softDeleteFileByRef(scope, "post", "42", 1L, "actor", "192.0.2.1")).isZero();
                assertThat(mapper.softDeleteFileByRef(scope, "post", "42", 5L, "actor", "192.0.2.1")).isEqualTo(1);
                assertThat(mapper.selectFileByRelativePath(new TenantScope(1, 2), "new")).isNull();
                assertThat(mapper.selectFileByRelativePath(scope, "history/old.png")).isNull();
                assertThat(mapper.existsFileByRelativePath("history/old.png")).isTrue();
                session.rollback();
            }
        }
    }
}
