package com.main.app.common.chatbot;

import com.main.app.common.menu.MenuMapper;
import com.main.app.common.menu.dto.MenuDto;
import com.main.app.common.chatbot.dto.ChatbotKnowledgeDto;
import com.main.app.common.chatbot.dto.ChatbotRequest;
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

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ChatbotMenuMatcherTest {

    @Test
    void chatbotMenuQuerySeparatesScopesAndDeletedMenus() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable empty database");
        String dbUser = System.getenv("TENANT_TEST_DB_USER");
        String dbPassword = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, dbUser, dbPassword);
        var configuration = new Configuration(new Environment("menu-test", new JdbcTransactionFactory(), source));
        configuration.setMapUnderscoreToCamelCase(true);
        String resource = "mapper/common/menu/MenuMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);
        try (var connection = DriverManager.getConnection(url, dbUser, dbPassword)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    statement.execute(Files.readString(Path.of("docs", "table", "sys_menu.sql")));
                    statement.execute("""
                            INSERT INTO sys_menu
                                (tenant_id,branch_id,menu_id,menu_nm,up_menu_id,path,param,level,order_no,created_by)
                            VALUES (101,1,'M_MAIN','Root A',NULL,'/official',NULL,'1','1','fixture'),
                                   (101,2,'M_MAIN','Root B',NULL,'/official',NULL,'1','1','fixture'),
                                   (102,1,'M_MAIN','Root C',NULL,'/official',NULL,'1','1','fixture'),
                                   (101,1,'M_MAIN_01','예배시간 A','M_MAIN','/worship/time','type=a','2','1','fixture'),
                                   (101,2,'M_MAIN_01','예배시간 B','M_MAIN','/worship/time','type=b','2','1','fixture'),
                                   (102,1,'M_MAIN_01','예배시간 C','M_MAIN','/worship/time','type=c','2','1','fixture');
                            INSERT INTO sys_menu
                                (tenant_id,branch_id,menu_id,menu_nm,up_menu_id,path,level,order_no,
                                 created_by,is_deleted,deleted_at,deleted_by)
                            VALUES (101,1,'M_MAIN_02','Deleted','M_MAIN','/deleted','2','2',
                                    'fixture',true,now(),'fixture');
                            """);
                    var mapper = session.getMapper(MenuMapper.class);
                    var a = mapper.getOfficialMenuList(new TenantScope(101, 1));
                    var b = mapper.getOfficialMenuList(new TenantScope(101, 2));
                    var c = mapper.getOfficialMenuList(new TenantScope(102, 1));
                    assertThat(a).extracting(MenuDto::getMenuName).containsExactly("Root A", "예배시간 A");
                    assertThat(b).extracting(MenuDto::getMenuName).containsExactly("Root B", "예배시간 B");
                    assertThat(c).extracting(MenuDto::getMenuName).containsExactly("Root C", "예배시간 C");
                    assertThat(a.get(1).getParam()).isEqualTo("type=a");
                    assertThat(b.get(1).getParam()).isEqualTo("type=b");
                    assertThat(mapper.getOfficialMenuList(new TenantScope(999, 1))).isEmpty();
                    assertThat(mapper.getMenuList("official")).hasSize(7);
                    assertThat(mapper.getMenuList("erp")).isEmpty();
                } finally {
                    connection.rollback();
                }
            }
        }
    }

    @Test
    void replyUsesTheCurrentScopeForKnowledgeAndTheExistingMenuMatcher() {
        var scope = new TenantScope(101, 2);
        var domains = mock(TenantDomainService.class);
        var knowledgeMapper = mock(ChatbotMapper.class);
        var menuMapper = mock(MenuMapper.class);
        var moderation = mock(ChatbotModerationService.class);
        var provider = mock(ChatbotDataProvider.class);
        var knowledge = new ChatbotKnowledgeDto();
        knowledge.setIntentCode("WORSHIP_TIME");
        knowledge.setKeywords("예배시간");
        knowledge.setAnswerTemplate("지점 {{value}}");
        knowledge.setMenuPath("/worship/time");
        when(domains.requireCurrentScope()).thenReturn(scope);
        when(knowledgeMapper.selectEnabledKnowledge(scope)).thenReturn(List.of(knowledge));
        when(menuMapper.getOfficialMenuList(scope)).thenReturn(List.of(
                menu("M_MAIN_02_01", "예배시간 안내", "/worship/time", "M_MAIN_02")));
        when(provider.intentCode()).thenReturn("WORSHIP_TIME");
        when(provider.resolve(anyString())).thenReturn(Map.of("value", "B"));
        var request = new ChatbotRequest();
        request.setMessage("예배시간 알려줘");

        var service = new ChatbotService(knowledgeMapper, List.of(provider), moderation,
                new ChatbotMenuMatcher(menuMapper), domains);
        var result = service.reply(request);

        assertThat(result.getReply()).isEqualTo("지점 B");
        verify(knowledgeMapper).selectEnabledKnowledge(scope);
        verify(menuMapper).getOfficialMenuList(scope);
    }

    @Test
    void knowledgeQueryKeepsBranchesAndDeletedEntriesSeparate() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable empty database");
        String dbUser = System.getenv("TENANT_TEST_DB_USER");
        String dbPassword = System.getenv("TENANT_TEST_DB_PASSWORD");
        var source = new UnpooledDataSource("org.postgresql.Driver", url, dbUser, dbPassword);
        var configuration = new Configuration(new Environment("chatbot-test", new JdbcTransactionFactory(), source));
        String resource = "mapper/common/chatbot/ChatbotMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var factory = new SqlSessionFactoryBuilder().build(configuration);
        try (var connection = DriverManager.getConnection(url, dbUser, dbPassword)) {
            connection.setAutoCommit(false);
            try (var session = factory.openSession(connection); var statement = connection.createStatement()) {
                try {
                    statement.execute("""
                            CREATE TEMP TABLE com_chat_knowledge (
                                tenant_id bigint, branch_id bigint, knowledge_id bigint,
                                intent_code varchar(40), keywords text, answer_template text,
                                priority integer, menu_path varchar(200), suggestions text,
                                use_yn char(1), sort_order integer, is_deleted boolean
                            );
                            INSERT INTO com_chat_knowledge VALUES
                                (101,1,1,'TIME','time','Branch A',1,NULL,'A','Y',1,false),
                                (101,2,2,'TIME','time','Branch B',1,NULL,'B','Y',1,false),
                                (102,1,3,'TIME','time','Other tenant',1,NULL,'C','Y',1,false),
                                (101,1,4,'DISABLED','time','Disabled',1,NULL,NULL,'N',1,false),
                                (101,1,5,'DELETED','time','Deleted',1,NULL,NULL,'Y',1,true);
                            """);
                    var mapper = session.getMapper(ChatbotMapper.class);
                    assertThat(mapper.selectEnabledKnowledge(new TenantScope(101, 1)))
                            .extracting(ChatbotKnowledgeDto::getAnswerTemplate).containsExactly("Branch A");
                    assertThat(mapper.selectEnabledKnowledge(new TenantScope(101, 2)))
                            .extracting(ChatbotKnowledgeDto::getAnswerTemplate).containsExactly("Branch B");
                    assertThat(mapper.selectEnabledKnowledge(new TenantScope(102, 1)))
                            .extracting(ChatbotKnowledgeDto::getAnswerTemplate).containsExactly("Other tenant");
                } finally {
                    connection.rollback();
                }
            }
        }
    }

    @Test
    void matchesOfficialMenuByMenuName() {
        MenuDto menu = menu("M_MAIN_02_01", "예배시간 안내", "/worship/time", "M_MAIN_02");
        MenuMapper mapper = mock(MenuMapper.class);
        var scope = new TenantScope(101, 1);
        when(mapper.getOfficialMenuList(scope)).thenReturn(List.of(menu));
        ChatbotMenuMatcher matcher = new ChatbotMenuMatcher(mapper);

        ChatbotMenuMatcher.MenuMatch result = matcher.findBest(
                ChatbotTextUtil.normalizeQuery("예배시간 알려줘"), scope);

        assertNotNull(result);
        assertEquals("/worship/time", result.path());
    }

    @Test
    void ignoresMainRootMenuWithoutPageIntent() {
        MenuDto menu = menu("M_MAIN", "메인", "/official", null);
        MenuMapper mapper = mock(MenuMapper.class);
        var scope = new TenantScope(101, 1);
        when(mapper.getOfficialMenuList(scope)).thenReturn(List.of(menu));
        ChatbotMenuMatcher matcher = new ChatbotMenuMatcher(mapper);

        ChatbotMenuMatcher.MenuMatch result = matcher.findBest(
                ChatbotTextUtil.normalizeQuery("메인"), scope);

        org.junit.jupiter.api.Assertions.assertNull(result);
    }

    private MenuDto menu(String id, String name, String path, String parentId) {
        MenuDto menu = new MenuDto();
        menu.setMenuId(id);
        menu.setMenuName(name);
        menu.setPath(path);
        menu.setParentId(parentId);
        return menu;
    }
}