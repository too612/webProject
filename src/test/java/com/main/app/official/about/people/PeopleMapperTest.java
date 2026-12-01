package com.main.app.official.about.people;

import java.io.InputStream;
import java.sql.PreparedStatement;
import java.util.List;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.Test;

import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.people.dto.PeopleDto.DetailQuery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PeopleMapperTest {
    @Test
    void parsesStatementsAndBindsScopedQueriesThroughMapperProxy() throws Exception {
        var configuration = new Configuration();
        String resource = "mapper/official/about/people/PeopleMapper.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        for (String id : List.of("selectPeopleMembers", "selectPeopleEducations", "selectPeopleCareers",
                "insertPeople", "updatePeople", "deletePeople")) {
            assertThat(configuration.hasStatement(PeopleMapper.class.getName() + "." + id)).isTrue();
        }
        var scope = new TenantScope(101, 2);
        var query = new DetailQuery(scope, "EMP001");
        var session = mock(SqlSession.class);
        when(session.getConfiguration()).thenReturn(configuration);
        var mapper = configuration.getMapper(PeopleMapper.class, session);
        mapper.selectPeopleMembers(scope);
        mapper.selectPeopleEducations(query);
        mapper.selectPeopleCareers(query);
        verify(session).selectList(PeopleMapper.class.getName() + ".selectPeopleMembers", scope);
        verify(session).selectList(PeopleMapper.class.getName() + ".selectPeopleEducations", query);
        verify(session).selectList(PeopleMapper.class.getName() + ".selectPeopleCareers", query);

        assertBindings(configuration, "selectPeopleMembers", scope, List.of(101L, 2L, 101L, 2L));
        var memberSql = configuration
                .getMappedStatement(PeopleMapper.class.getName() + ".selectPeopleMembers")
                .getBoundSql(scope)
                .getSql();
        assertThat(memberSql).contains(
                "cg.code_name LIKE '%목사%'",
                "cp.code_name LIKE '%목사%'",
                "cg.code_name LIKE '%권사%'",
                "cp.code_name LIKE '%권사%'",
                "cg.code_name LIKE '%장로%'",
                "cp.code_name LIKE '%장로%'");
        assertBindings(configuration, "selectPeopleEducations", query, List.of(101L, 2L, "EMP001"));
        assertBindings(configuration, "selectPeopleCareers", query, List.of(101L, 2L, "EMP001"));
    }

    private void assertBindings(Configuration configuration, String id, Object input, List<Object> expected)
            throws Exception {
        var mapped = configuration.getMappedStatement(PeopleMapper.class.getName() + "." + id);
        var sql = mapped.getBoundSql(input);
        var statement = mock(PreparedStatement.class);
        configuration.newParameterHandler(mapped, input, sql).setParameters(statement);
        assertThat(sql.getParameterMappings()).hasSize(expected.size());
        for (int i = 0; i < expected.size(); i++) {
            if (expected.get(i) instanceof Long value) {
                verify(statement).setLong(i + 1, value);
            } else {
                verify(statement).setString(i + 1, (String) expected.get(i));
            }
        }
    }
}
