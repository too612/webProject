package com.main.app.common.article;

import com.main.app.common.article.dto.ArticleRequest;
import com.main.app.common.attachment.AttachmentMapper;
import com.main.app.common.attachment.dto.AttachmentDto;
import com.main.app.common.comment.CommentMapper;
import com.main.app.common.comment.dto.CommentDto;
import com.main.app.common.tenant.TenantScope;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ArticleCommentMapperDatabaseTest {
    @Test
    void scopedWritesAndRepliesUseTheNewDdl() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        String schema = "article_test_" + UUID.randomUUID().toString().replace("-", "");
        try (var connection = DriverManager.getConnection(url, user, password);
             var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
        }
        try {
            var source = new UnpooledDataSource("org.postgresql.Driver",
                    url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema + ",public", user, password);
            try (var connection = source.getConnection(); var statement = connection.createStatement()) {
                for (String file : List.of("com_post.sql", "com_comment.sql", "com_file.sql")) {
                    statement.execute(Files.readString(Path.of("docs", "table", file)).replace("public.", schema + "."));
                }
            }
            var config = new Configuration(new Environment("article-test", new JdbcTransactionFactory(), source));
            for (String resource : List.of("mapper/common/article/ArticleMapper.xml", "mapper/common/comment/CommentMapper.xml",
                    "mapper/common/attachment/AttachmentMapper.xml")) {
                try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
                    assertThat(input).isNotNull();
                    new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
                }
            }
            var factory = new SqlSessionFactoryBuilder().build(config);
            TenantScope first = new TenantScope(101, 1);
            TenantScope other = new TenantScope(101, 2);
            try (var session = factory.openSession(true)) {
                var articles = session.getMapper(ArticleMapper.class);
                var comments = session.getMapper(CommentMapper.class);
                var attachments = session.getMapper(AttachmentMapper.class);
                var post = new ArticleRequest();
                post.setTitle("title");
                post.setCont("content");
                post.setMenuKey("PINNABLE");
                post.setTemplateCode("PINNABLE");
                post.setDepth(0);
                post.setOrderNo(0);
                articles.insert(first, post, "author", "127.0.0.1");
                assertThat(post.getArticleId()).isNotNull();
                assertThat(articles.selectById(first, post.getArticleId()).getAuthorId()).isEqualTo("author");
                assertThat(articles.selectById(other, post.getArticleId())).isNull();
                post.setTitle("updated");
                articles.update(first, post, "editor", "127.0.0.1");
                assertThat(articles.selectById(first, post.getArticleId()).getTitle()).isEqualTo("updated");
                var file = new AttachmentDto();
                file.setTenantId(first.tenantId());
                file.setBranchId(first.branchId());
                file.setPgmId("post");
                file.setRefId(post.getArticleId().toString());
                file.setOrgFileNm("a.txt");
                file.setStoredFileNm("a.txt");
                file.setInsId("author");
                file.setUploaderIp("127.0.0.1");
                attachments.insertFile(file);
                assertThat(attachments.selectFile(first, file.getFileId())).isNotNull();
                assertThat(attachments.selectFile(other, file.getFileId())).isNull();
                assertThat(attachments.softDeleteFileByRef(other, "post", file.getRefId(), file.getFileId(), "author", "127.0.0.1")).isZero();
                assertThat(attachments.softDeleteFileByRef(first, "history", file.getRefId(), file.getFileId(), "author", "127.0.0.1")).isZero();
                assertThat(attachments.softDeleteFileByRef(first, "post", "other", file.getFileId(), "author", "127.0.0.1")).isZero();
                assertThat(attachments.selectFile(first, file.getFileId())).isNotNull();

                var comment = new CommentDto();
                comment.setPgmId("post");
                comment.setRefId(post.getArticleId().toString());
                comment.setWriter("display name");
                comment.setContent("parent");
                comments.insertComment(first, comment, "author", "127.0.0.1");
                var parents = comments.selectCommentList(first, "post", comment.getRefId());
                assertThat(parents).hasSize(1);
                var reply = new CommentDto();
                reply.setPgmId("post");
                reply.setRefId(comment.getRefId());
                reply.setParentCommentId(parents.getFirst().getCommentId());
                reply.setWriter("display name");
                reply.setContent("reply");
                comments.insertComment(first, reply, "author", "127.0.0.1");
                assertThat(comments.selectCommentList(first, "post", comment.getRefId()).getFirst().getReplies())
                        .hasSize(1);
                assertThat(comments.countComments(other, "post", comment.getRefId())).isZero();
                comments.updateVote(first, parents.getFirst().getCommentId(), "like", 1, "editor", "127.0.0.1");
                assertThat(comments.selectCommentById(first, parents.getFirst().getCommentId()).getLikes()).isEqualTo(1);
                var params = new HashMap<String, Object>();
                params.put("scope", first);
                params.put("size", 10);
                params.put("offset", 0);
                assertThat(articles.selectList(params).getFirst().getCommentCount()).isEqualTo(2);
                assertThat(articles.selectList(params).getFirst().getFileCount()).isEqualTo(1);
                comments.softDeleteCommentsByRef(first, "post", comment.getRefId(), "author", "127.0.0.1");
                assertThat(attachments.softDeleteFileByRef(first, "post", file.getRefId(), file.getFileId(), "author", "127.0.0.1")).isEqualTo(1);
                articles.softDelete(first, post.getArticleId(), "author", "127.0.0.1");
                assertThat(comments.countComments(first, "post", comment.getRefId())).isZero();
                assertThat(articles.selectById(first, post.getArticleId())).isNull();
            }
        } finally {
            try (var connection = DriverManager.getConnection(url, user, password);
                 var statement = connection.createStatement()) {
                statement.execute("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }
}
