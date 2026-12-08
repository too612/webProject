package com.main.app.official.about.pastor;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.DriverManager;

import com.main.app.common.context.RequestContext;
import com.main.app.common.chatbot.provider.ChatbotPastorMapper;
import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.pastor.dto.PastorDto.DeleteCommand;
import com.main.app.official.about.pastor.dto.PastorDto.SaveCommand;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

class PastorContextMapperDatabaseTest {
    @Test
    void prefixedContextBindsForCrudAndKeepsBranchesIsolated() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable tenant test database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var configuration = new Configuration(new Environment("pastor-context", new JdbcTransactionFactory(), source));
        String resource = "mapper/official/about/pastor/PastorMapper.xml";
        try (var input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        String chatResource = "mapper/common/chatbot/provider/ChatbotPastorMapper.xml";
        try (var input = Resources.getResourceAsStream(chatResource)) {
            new XMLMapperBuilder(input, configuration, chatResource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);
        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                statement.execute("""
                        CREATE TEMP TABLE com_corp (
                            tenant_id bigint NOT NULL, branch_id bigint NOT NULL,
                            corp_name text, business_registration_number text, chief_name text,
                            phone_number text, postal_code text, address_line1 text, address_line2 text,
                            introduction text, is_active boolean NOT NULL, is_deleted boolean NOT NULL,
                            pastor_display_mode varchar(20) NOT NULL DEFAULT 'split-editor-image',
                            pastor_profile_deleted boolean NOT NULL DEFAULT false,
                            created_by text, created_ip inet, updated_by text, updated_at timestamptz,
                            updated_ip inet, deleted_at timestamptz, deleted_by text,
                            PRIMARY KEY (tenant_id, branch_id)
                        )
                        """);
                statement.execute("""
                        INSERT INTO com_corp
                            (tenant_id, branch_id, corp_name, business_registration_number, chief_name, is_active, is_deleted)
                        VALUES (101, 1, 'Existing A', 'A', 'Original A', true, false),
                               (101, 2, 'Existing B', 'B', 'Original B', true, false)
                        """);
                var mapper = session.getMapper(PastorMapper.class);
                var chatMapper = session.getMapper(ChatbotPastorMapper.class);
                var first = new TenantScope(101, 1);
                var second = new TenantScope(101, 2);
                var firstContext = new RequestContext(first, "author", "192.0.2.1", null);
                var secondContext = new RequestContext(second, "other", "192.0.2.2", null);

                assertThat(mapper.updateProfile(save(firstContext, "First"))).isEqualTo(1);
                assertThat(mapper.updateProfile(save(secondContext, "Second"))).isEqualTo(1);
                assertThat(mapper.insertProfile(save(firstContext, "Overwrite using create"))).isZero();
                assertThat(mapper.selectProfile(first).getChiefName()).isEqualTo("First");
                assertThat(mapper.selectProfile(first).getDisplayMode()).isEqualTo("split-editor-image");
                var singleImage = save(firstContext, "First");
                singleImage.setDisplayMode("single-image");
                assertThat(mapper.updateProfile(singleImage)).isEqualTo(1);
                assertThat(mapper.selectProfile(first).getDisplayMode()).isEqualTo("single-image");
                assertThat(mapper.updateProfile(save(firstContext, "Updated"))).isEqualTo(1);
                assertThat(mapper.selectProfile(first).getChiefName()).isEqualTo("Updated");
                assertThat(mapper.selectProfile(first).getDisplayMode()).isEqualTo("single-image");
                assertThat(mapper.selectProfile(second).getChiefName()).isEqualTo("Second");

                try (var rows = statement.executeQuery("SELECT updated_by, host(updated_ip) FROM com_corp WHERE branch_id = 1")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getString(1)).isEqualTo("author");
                    assertThat(rows.getString(2)).isEqualTo("192.0.2.1");
                }
                assertThat(mapper.softDeleteProfile(new DeleteCommand(firstContext))).isEqualTo(1);
                assertThat(mapper.selectProfile(first)).isNull();
                assertThat(chatMapper.selectProfile(first)).isNull();
                assertThat(mapper.updateProfile(save(firstContext, "Stale"))).isZero();
                assertThat(mapper.softDeleteProfile(new DeleteCommand(firstContext))).isZero();
                assertThat(mapper.selectProfile(second).getChiefName()).isEqualTo("Second");
                try (var rows = statement.executeQuery(
                        "SELECT is_active, is_deleted, corp_name, chief_name FROM com_corp WHERE branch_id = 1")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getBoolean(1)).isTrue();
                    assertThat(rows.getBoolean(2)).isFalse();
                    assertThat(rows.getString(3)).isEqualTo("Church");
                    assertThat(rows.getString(4)).isEqualTo("Updated");
                }
                var recreated = save(firstContext, "Default name");
                recreated.setCorpName("Default organization");
                recreated.setBusinessRegistrationNumber("-");
                recreated.setIntroduction("New introduction");
                assertThat(mapper.insertProfile(recreated)).isEqualTo(1);
                assertThat(mapper.selectProfile(first).getCorpName()).isEqualTo("Church");
                assertThat(mapper.selectProfile(first).getBusinessRegistrationNumber()).isEqualTo("123");
                assertThat(mapper.selectProfile(first).getChiefName()).isEqualTo("Updated");
                assertThat(mapper.selectProfile(first).getIntroduction()).isEqualTo("New introduction");
                assertThat(mapper.selectProfile(first).getDisplayMode()).isEqualTo("single-image");
                assertThat(chatMapper.selectProfile(first).getChiefName()).isEqualTo("Updated");
                session.rollback();
            }
        }
    }

    private static SaveCommand save(RequestContext context, String chiefName) {
        return new SaveCommand(context, "Church", "123", chiefName, null, null, null, null, null, null);
    }
}
