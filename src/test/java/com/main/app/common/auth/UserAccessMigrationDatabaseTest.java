package com.main.app.common.auth;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserAccessMigrationDatabaseTest {
    @Test
    void migrationRejectsAmbiguousLocksAndSeedOnlyGrantsBaselineAdmin() throws Exception {
        String url = System.getenv("TENANT_TEST_JDBC_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "Requires a disposable empty database");
        try (var connection = DriverManager.getConnection(url, System.getenv("TENANT_TEST_DB_USER"),
                System.getenv("TENANT_TEST_DB_PASSWORD"))) {
            connection.setAutoCommit(false);
            try (var statement = connection.createStatement()) {
                try {
                    statement.execute("""
                            CREATE TABLE public.sys_user (
                              tenant_id bigint, branch_id bigint, user_id text, status char(1),
                              is_deleted boolean, lock_expires_at timestamptz
                            );
                            INSERT INTO public.sys_user VALUES
                              (1,1,'admin','A',false,NULL), (1,1,'inactive','I',false,now()),
                              (2,1,'admin','A',false,NULL), (1,1,'deleted','D',true,NULL);
                            """);
                    String migration = Files.readString(Path.of("docs", "sys_user_access_migration.sql"))
                            .replaceFirst("(?m)^BEGIN;\\r?\\n", "").replaceFirst("(?m)^COMMIT;\\r?\\n?", "");
                    var savepoint = connection.setSavepoint();
                    assertThatThrownBy(() -> statement.execute(migration)).isInstanceOf(SQLException.class)
                            .hasMessageContaining("Review legacy inactive/locked accounts");
                    connection.rollback(savepoint);
                    statement.execute("UPDATE public.sys_user SET lock_expires_at=NULL WHERE user_id='inactive'");
                    statement.execute(migration);
                    statement.execute(Files.readString(Path.of("docs", "table_seed", "sys_user_seed_migration.sql")));
                    try (var rows = statement.executeQuery("""
                            SELECT tenant_id, user_id, use_yn, erp_yn, community_yn, mypage_yn, system_yn
                            FROM public.sys_user ORDER BY tenant_id, user_id
                            """)) {
                        assertThat(rows.next()).isTrue();
                        assertThat(rows.getString(2)).isEqualTo("admin");
                        assertThat(rows.getString(3) + rows.getString(4) + rows.getString(5)
                                + rows.getString(6) + rows.getString(7)).isEqualTo("YYYYY");
                        assertThat(rows.next()).isTrue();
                        assertThat(rows.getString(2)).isEqualTo("deleted");
                        assertThat(rows.getString(3)).isEqualTo("N");
                        assertThat(rows.next()).isTrue();
                        assertThat(rows.getString(2)).isEqualTo("inactive");
                        assertThat(rows.getString(3)).isEqualTo("N");
                        assertThat(rows.next()).isTrue();
                        assertThat(rows.getLong(1)).isEqualTo(2);
                        assertThat(rows.getString(3)).isEqualTo("Y");
                        assertThat(rows.getString(4) + rows.getString(5) + rows.getString(6)
                                + rows.getString(7)).isEqualTo("NNNN");
                        assertThat(rows.next()).isFalse();
                    }
                    var invalid = connection.setSavepoint();
                    assertThatThrownBy(() -> statement.execute("UPDATE public.sys_user SET erp_yn='X'"))
                            .isInstanceOf(SQLException.class);
                    connection.rollback(invalid);
                } finally {
                    connection.rollback();
                }
            }
        }
    }
}
