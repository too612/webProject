package com.main.app.community.index;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class CommunityIndexDatabaseTest {

    @Test
    void mapperSqlDoesNotReferenceRetiredBoardTable() throws Exception {
        var resources = new PathMatchingResourcePatternResolver()
                .getResources("classpath*:mapper/**/*.xml");
        var boardTable = Pattern.compile("(?i)\\b(?:from|join|update|into)\\s+(?:public\\.)?\"?board\\b");
        assertThat(resources).isNotEmpty();
        for (var resource : resources) {
            try (var stream = resource.getInputStream()) {
                var xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                assertThat(boardTable.matcher(xml).find()).as(resource.getDescription()).isFalse();
            }
        }
    }

    @Test
    void affectedMappersHaveNoUnresolvedIncludes() throws Exception {
        var paths = new String[] {
                "community/facilities/calendar/CalendarMapper.xml",
                "community/facilities/dining/DiningMapper.xml",
                "community/facilities/prayer/PrayerMapper.xml",
                "community/group/groupa1/Groupa1Mapper.xml",
                "community/group/groupb2/Groupb2Mapper.xml",
                "community/group/manager/ManagerMapper.xml",
                "community/index/CommunityIndexMapper.xml",
                "community/saint/family/FamilyMapper.xml",
                "community/saint/job/JobMapper.xml",
                "community/saint/pray/PrayMapper.xml",
                "community/saint/sales/SalesMapper.xml",
                "community/world/christian/ChristianMapper.xml",
                "community/world/economic/EconomicMapper.xml",
                "community/world/health/HealthMapper.xml",
                "erp/sermon/write/WriteMapper.xml",
                "mypage/index/MypageIndexMapper.xml",
                "mypage/user/activity/ActivityMapper.xml",
                "mypage/user/inquiry/InquiryMapper.xml",
                "mypage/user/withdraw/WithdrawMapper.xml",
                "official/news/bulletin/BulletinMapper.xml",
                "official/nextgen/school/ChildrenMapper.xml",
                "official/nextgen/youth/YouthMapper.xml"
        };
        for (var relativePath : paths) {
            var path = "mapper/" + relativePath;
            var configuration = new Configuration();
            try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
                assertThat(stream).as(path).isNotNull();
                new XMLMapperBuilder(stream, configuration, path, configuration.getSqlFragments()).parse();
            }
            configuration.getMappedStatementNames();
        }
    }

    @Test
    void retiredCommunityStatementsAreAbsentAndMetadataRemainsMapped() throws Exception {
        var path = "mapper/community/index/CommunityIndexMapper.xml";
        var configuration = new Configuration();
        try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
            assertThat(stream).isNotNull();
            new XMLMapperBuilder(stream, configuration, path, configuration.getSqlFragments()).parse();
        }
        assertThat(configuration.getMappedStatementNames()).isNotEmpty();
        var prefix = CommunityIndexMapper.class.getName() + ".";
        assertThat(configuration.hasStatement(prefix + "selectMetadata")).isTrue();
        for (var name : new String[] {"selectStats", "selectMonthlyPosts", "selectCategories", "selectRecentPosts"}) {
            assertThat(configuration.hasStatement(prefix + name)).isFalse();
        }
    }

    @Test
    void mypageDemoStatementsRemainMappedWithoutLiveStatements() throws Exception {
        var path = "mapper/mypage/index/MypageIndexMapper.xml";
        var configuration = new Configuration();
        try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
            assertThat(stream).isNotNull();
            new XMLMapperBuilder(stream, configuration, path, configuration.getSqlFragments()).parse();
        }
        var prefix = "com.main.app.mypage.index.MypageIndexMapper.select";
        for (var suffix : new String[] {"Stats", "MonthlyActivities", "Categories", "RecentActivities"}) {
            assertThat(configuration.hasStatement(prefix + suffix)).isFalse();
            var demo = configuration.getMappedStatement(prefix + "Demo" + suffix).getBoundSql(null);
            assertThat(demo.getSql()).contains("generate_series(1, 24)").doesNotContain("FROM board");
        }
    }
}
