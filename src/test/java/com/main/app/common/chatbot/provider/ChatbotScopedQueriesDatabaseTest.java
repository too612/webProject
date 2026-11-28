package com.main.app.common.chatbot.provider;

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
import com.main.app.official.about.contribution.ContributionMapper;
import com.main.app.official.worship.live.LiveMapper;

class ChatbotScopedQueriesDatabaseTest {
    @Test
    void indexAndGroupsRespectScopeAndVisibility() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable empty database");
        String user = System.getenv("TENANT_TEST_DB_USER");
        String password = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, user, password);
        var config = new Configuration(new Environment("chatbot-scoped", new JdbcTransactionFactory(), source));
        config.setMapUnderscoreToCamelCase(true);
        for (String name : new String[] {"ChatbotIndexMapper", "ChatbotGroupMapper", "ChatbotSermonMapper"}) {
            String resource = "mapper/common/chatbot/provider/" + name + ".xml";
            try (var input = Resources.getResourceAsStream(resource)) {
                new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
            }
        }
        for (String resource : new String[] {
                "mapper/official/about/contribution/ContributionMapper.xml",
                "mapper/common/chatbot/provider/ChatbotContributionMapper.xml",
                "mapper/common/contribution/ContributionQueries.xml",
                "mapper/official/worship/live/LiveMapper.xml",
                "mapper/common/chatbot/provider/ChatbotLiveMapper.xml",
                "mapper/common/youtube/LiveFallbackQueries.xml"}) {
            try (var input = Resources.getResourceAsStream(resource)) {
                new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
            }
        }
        var factory = new SqlSessionFactoryBuilder().build(config);
        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    statement.execute("""
                            CREATE TEMP TABLE com_post (
                                tenant_id bigint, branch_id bigint, post_id bigint, title text,
                                created_at timestamp, menu_key text, template_code text, status text, is_deleted boolean
                            );
                            INSERT INTO com_post VALUES
                                (101,1,1,'notice A','2026-01-01','PINNABLE','PINNABLE','PUBLISHED',false),
                                (101,2,2,'notice B','2026-01-01','PINNABLE','PINNABLE','PUBLISHED',false),
                                (101,1,3,'draft','2026-01-02','PINNABLE','PINNABLE','DRAFT',false),
                                (101,1,4,'deleted','2026-01-02','GALLERY','GALLERY','PUBLISHED',true),
                                (101,1,5,'gallery A','2026-01-01','GALLERY','GALLERY','PUBLISHED',false),
                                (101,1,6,'bulletin A','2026-01-01','SINGLE_IMAGE','SINGLE_IMAGE','PUBLISHED',false);
                            ALTER TABLE com_post ADD COLUMN content_text text,
                                ADD COLUMN sermon_date date, ADD COLUMN scripture_reference text,
                                ADD COLUMN preacher_name text, ADD COLUMN is_secret boolean,
                                ADD COLUMN metadata jsonb NOT NULL DEFAULT '{}'::jsonb;
                            INSERT INTO com_post
                                (tenant_id,branch_id,post_id,title,created_at,menu_key,template_code,status,
                                 is_deleted,content_text,is_secret,metadata)
                            VALUES
                                (101,1,7,'Sermon A',now(),'SERMON','DEFAULT','PUBLISHED',false,'faith',false,
                                 '{"sermonDate":"2026-01-02","preacher":"Leader","scripture":"John"}'),
                                (101,2,8,'Sermon B',now(),'SERMON','DEFAULT','PUBLISHED',false,'faith',false,
                                 '{"sermonDate":"2026-01-03","preacher":"Other"}'),
                                (101,1,9,'Draft',now(),'SERMON','DEFAULT','DRAFT',false,'faith',false,'{}');
                            CREATE TEMP TABLE hrm_org_reorg (
                                tenant_id bigint, branch_id bigint, reorg_key bigint, reorg_dt date,
                                conf_yn text, use_yn text, is_deleted boolean, reg_dtm timestamp
                            );
                            CREATE TEMP TABLE hrm_org_dept (
                                tenant_id bigint, branch_id bigint, reorg_key bigint, dept_key bigint,
                                parent_dept_key bigint, dept_cd text, dept_nm text, remark text,
                                chef_emp_no text, use_yn text, is_deleted boolean, dept_level int, sort_order int
                            );
                            CREATE TEMP TABLE hrm_person (
                                tenant_id bigint, branch_id bigint, employee_no text, name_ko text,
                                grade_code text, position_code text, is_deleted boolean
                            );
                            CREATE TEMP TABLE com_code (
                                tenant_id bigint, branch_id bigint, code text, parent_code text,
                                use_yn text, is_deleted boolean
                            );
                            INSERT INTO hrm_org_reorg VALUES
                                (101,1,1,CURRENT_DATE,'Y','Y',false,CURRENT_TIMESTAMP),
                                (101,2,1,CURRENT_DATE,'Y','Y',false,CURRENT_TIMESTAMP);
                            INSERT INTO hrm_org_dept VALUES
                                (101,1,1,1,NULL,'D000004','parent',NULL,NULL,'Y',false,1,1),
                                (101,1,1,2,1,'CELL1','cell A',NULL,NULL,'Y',false,2,1),
                                (101,2,1,1,NULL,'D000004','parent',NULL,NULL,'Y',false,1,1),
                                (101,2,1,2,1,'CELL1','cell B',NULL,NULL,'Y',false,2,1),
                                (101,1,1,3,NULL,'D000002','service',NULL,NULL,'Y',false,1,2),
                                (101,1,1,4,3,'SVC1','service A',NULL,'person','Y',false,2,1),
                                (101,1,1,5,3,'SVC2','disabled',NULL,NULL,'N',false,2,2);
                            INSERT INTO hrm_person VALUES (101,1,'person','leader',NULL,NULL,false);
                            """);
                    var a = new TenantScope(101, 1);
                    var b = new TenantScope(101, 2);
                    var index = session.getMapper(ChatbotIndexMapper.class);
                    assertThat(index.selectNotices(a)).extracting(ChatbotIndexMapper.Item::getTitle)
                            .containsExactly("notice A");
                    assertThat(index.selectNotices(b)).extracting(ChatbotIndexMapper.Item::getTitle)
                            .containsExactly("notice B");
                    assertThat(index.selectGalleries(a)).extracting(ChatbotIndexMapper.Item::getTitle)
                            .containsExactly("gallery A");
                    assertThat(index.selectBulletins(a)).extracting(ChatbotIndexMapper.Item::getTitle)
                            .containsExactly("bulletin A");
                    var sermons = session.getMapper(ChatbotSermonMapper.class);
                    var result = sermons.selectSermons(new ChatbotSermonMapper.Search(101, 1, "faith"));
                    assertThat(result).hasSize(1);
                    assertThat(result.getFirst().getTitle()).isEqualTo("Sermon A");
                    assertThat(result.getFirst().getSermonDate()).isEqualTo("2026-01-02");
                    assertThat(result.getFirst().getPreacherName()).isEqualTo("Leader");
                    assertThat(result.getFirst().getScriptureReference()).isEqualTo("John");
                    assertThat(sermons.selectSermons(new ChatbotSermonMapper.Search(101, 2, "faith")))
                            .extracting(ChatbotSermonMapper.Sermon::getTitle).containsExactly("Sermon B");
                    var groups = session.getMapper(ChatbotGroupMapper.class);
                    assertThat(groups.selectCellGroups(a)).extracting(ChatbotGroupMapper.Group::getTitle)
                            .containsExactly("cell A");
                    assertThat(groups.selectCellGroups(b)).extracting(ChatbotGroupMapper.Group::getTitle)
                            .containsExactly("cell B");
                    assertThat(groups.selectServiceGroups(a)).extracting(ChatbotGroupMapper.Group::getLeaderName)
                            .containsExactly("leader");
                    assertThat(groups.selectServiceGroups(b)).isEmpty();
                    var screenAccounts = session.getMapper(ContributionMapper.class).selectAccounts();
                    var chatAccounts = session.getMapper(ChatbotContributionMapper.class).selectAccounts();
                    assertThat(chatAccounts).hasSameSizeAs(screenAccounts);
                    for (int i = 0; i < screenAccounts.size(); i++) {
                        assertThat(chatAccounts.get(i).getAccountNumber()).isEqualTo(screenAccounts.get(i).getAccountNumber());
                        assertThat(chatAccounts.get(i).getBankName()).isEqualTo(screenAccounts.get(i).getBankName());
                    }
                    var screenRules = session.getMapper(ContributionMapper.class).selectRules();
                    var chatRules = session.getMapper(ChatbotContributionMapper.class).selectRules();
                    assertThat(chatRules).extracting(ChatbotContributionMapper.Rule::getPurpose)
                            .containsExactlyElementsOf(screenRules.stream().map(rule -> rule.getPurpose()).toList());
                    var screenLive = session.getMapper(LiveMapper.class).selectLiveItems();
                    var chatLive = session.getMapper(ChatbotLiveMapper.class).selectFallbackItems();
                    assertThat(chatLive).extracting(ChatbotLiveMapper.Item::getTitle)
                            .containsExactlyElementsOf(screenLive.stream().map(item -> item.getTitle()).toList());
                } finally {
                    connection.rollback();
                }
            }
        }
    }
}
