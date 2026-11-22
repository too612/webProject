import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { spawnSync } from "node:child_process";
import test from "node:test";

const read = (path) => readFileSync(new URL(path, import.meta.url), "utf8");
const ddl = read("../../docs/table/sys_country.sql");
const seed = read("../../docs/table_seed/sys_country_code_seed.sql");
const mapperPaths = [
  "../../src/main/resources/mapper/official/training/outreach/OutreachMapper.xml",
  "../../src/main/resources/mapper/official/news/mission/MissionMapper.xml",
];
const queries = mapperPaths.map((path) => {
  const match = read(path).match(/<select id="getInfo"[^>]*>([\s\S]*?)<\/select>/);
  assert.ok(match);
  return match[1].replaceAll("&lt;", "<").replaceAll("&gt;", ">").trim();
});

test("every seeded country has one valid reference coordinate and both queries agree", () => {
  const codes = new Set([...seed.matchAll(/\('([A-Z]{2})',/g)].map((m) => m[1]));
  const rows = [...seed.matchAll(/\('([A-Z]{2})',[^\r\n]*?,'[A-Z_]+',(-?[\d.]+),(-?[\d.]+),/g)];
  assert.equal(codes.size, 200);
  assert.equal(rows.length, codes.size);
  assert.deepEqual(new Set(rows.map((m) => m[1])), codes);
  for (const [, code, lat, lon] of rows) {
    assert.ok(Number.isFinite(Number(lat)) && Math.abs(Number(lat)) <= 90, code);
    assert.ok(Number.isFinite(Number(lon)) && Math.abs(Number(lon)) <= 180, code);
  }
  assert.equal(queries[0], queries[1]);
  assert.match(ddl, /ck_sys_country_coordinate_pair/);
});

test("PostgreSQL executes redesigned personnel/country DDL and missionary query cases", {
  skip: !process.env.MISSION_SQL_TEST_PSQL && "Set MISSION_SQL_TEST_PSQL and PG* for a disposable PostgreSQL database",
}, () => {
  const query = queries[0].replaceAll("#{tenant.tenantId}", "101").replaceAll("#{tenant.branchId}", "1");
  const check = (condition, label) =>
    `DO $$ BEGIN IF NOT (${condition}) THEN RAISE EXCEPTION '${label}'; END IF; END $$;`;
  const results = (assertions) => `
    CREATE TEMP TABLE actual AS ${query};
    ${assertions}
    DROP TABLE actual;
  `;
  const sql = `
    BEGIN;
    CREATE SCHEMA mission_country_test;
    SET LOCAL search_path = mission_country_test, public;
    ${read("../../docs/table_prerequisites.sql").replaceAll("public.", "mission_country_test.")}
    ${["com_corp", "com_code", "hrm_org_reorg", "hrm_org_dept", "hrm_person",
      "sys_country", "sys_country_code", "hrm_person_concurrent", "hrm_person_assignment", "hrm_person_education"]
      .map((table) => read("../../docs/table/" + table + ".sql").replaceAll("public.", "mission_country_test.")).join("\n")}
    INSERT INTO com_corp(tenant_id,branch_id,corp_name,business_registration_number,chief_name,created_by)
    VALUES(101,1,'Fixture','fixture-101-1','Fixture','TEST');
    INSERT INTO com_code(tenant_id,branch_id,code,code_name,parent_code,created_by)
    SELECT 101,1,code,code,'000','TEST' FROM (VALUES ('000'),('105-030'),('102-060'),('110-010')) c(code);
    INSERT INTO hrm_org_reorg(tenant_id,branch_id,reorg_key,reorg_dt,created_by)
    VALUES(101,1,repeat('2',80),'2000-01-01','TEST');
    INSERT INTO hrm_org_dept(tenant_id,branch_id,dept_key,reorg_key,dept_cd,dept_nm,change_type_cd,dept_sys_cd,created_by)
    VALUES(101,1,repeat('1',80),repeat('2',80),'D1','Fixture','NEW','D1','TEST');
    CREATE TEMP TABLE sys_country_code_baseline_source AS SELECT * FROM sys_country_code WITH NO DATA;
    ${seed.match(/INSERT INTO sys_country_code_baseline_source\b[\s\S]*?;/g).join("\n")}
    INSERT INTO sys_country(tenant_id,branch_id,country_code,country_name_ko,country_name_en,flag_emoji,
      region_code,map_latitude,map_longitude,is_active,sort_order,created_by)
    SELECT 101,1,country_code,country_name_ko,country_name_en,flag_emoji,region_code,map_latitude,map_longitude,
      use_yn='Y',sort_order,'TEST' FROM sys_country_code_baseline_source;
    ${check("(SELECT COUNT(*) = 200 FROM sys_country)", "Country count")}
    ${check("(SELECT COUNT(*) = 0 FROM sys_country WHERE map_latitude IS NULL OR map_longitude IS NULL)", "Missing coordinates")}
    INSERT INTO hrm_person (tenant_id,branch_id,person_key,employee_no,name_ko,service_status_code,created_by)
    SELECT 101,1,lpad(n::TEXT,80,'0'),lpad(n::TEXT,6,'0'),'Fixture '||n,'101-010','TEST'
    FROM generate_series(98, 102) n;
    INSERT INTO hrm_person_assignment(tenant_id,branch_id,assignment_key,person_key,employee_no_snapshot,department_key,
      assignment_date,assignment_order,assignment_type_code,grade_code,dispatch_country_code,created_by)
    SELECT 101,1,person_key,person_key,employee_no,repeat('1',80),CURRENT_DATE-10,1,'105-030','102-060',
      (ARRAY['PH','KH','US','JP','TH'])[employee_no::integer-97],'TEST' FROM hrm_person;
    ${results(`
      ${check("(SELECT COUNT(*) = 5 FROM actual)", "Five seeded missionaries")}
      ${check("(SELECT COUNT(DISTINCT country_code) = 5 FROM actual)", "Five dispatch countries")}
      ${check("(SELECT latitude = 12.879721 AND longitude = 121.774017 AND city IS NULL AND region IS NULL FROM actual WHERE country_code = 'PH')", "Country reference point")}
    `)}
    INSERT INTO hrm_person_assignment (
      tenant_id,branch_id,department_key,assignment_key,person_key,employee_no_snapshot,assignment_date,assignment_order,assignment_type_code,
      grade_code,dispatch_country_code,created_by
    )
    SELECT 101,1,repeat('1',80),repeat('a',80),person_key,employee_no,CURRENT_DATE,1,'105-030',
           '102-060','KR','TEST'
    FROM hrm_person WHERE employee_no = '000098';
    ${results(`
      ${check("(SELECT COUNT(*) = 5 FROM actual)", "Latest dispatch preserves people")}
      ${check("(SELECT country_code = 'KR' FROM actual WHERE employee_no = '000098')", "Latest per person")}
    `)}
    UPDATE sys_country SET map_latitude = NULL, map_longitude = NULL WHERE country_code = 'KR';
    ${results(`
      ${check("(SELECT COUNT(*) = 5 FROM actual)", "Missing coordinates preserve list")}
      ${check("(SELECT latitude IS NULL AND longitude IS NULL FROM actual WHERE country_code = 'KR')", "Null coordinate output")}
    `)}
    UPDATE sys_country SET is_active = false WHERE country_code = 'KR';
    ${results(check("(SELECT COUNT(*) = 4 FROM actual)", "Inactive latest country must not revive old dispatch"))}
    UPDATE sys_country SET is_active = true WHERE country_code = 'KR';
    UPDATE hrm_person_assignment SET is_deleted=true,is_active=false,deleted_by='TEST',deleted_at=NOW() WHERE employee_no_snapshot='000099';
    UPDATE hrm_person_assignment SET assignment_date = CURRENT_DATE + 1 WHERE employee_no_snapshot = '000100';
    UPDATE hrm_person_assignment SET assignment_end_date = CURRENT_DATE - 1 WHERE employee_no_snapshot = '000101';
    UPDATE hrm_person SET service_status_code = '101-020' WHERE employee_no = '000102';
    ${results(check("(SELECT COUNT(*) = 1 FROM actual)", "Deleted future expired retired excluded"))}
    UPDATE hrm_person SET service_status_code = '101-010', retire_date = CURRENT_DATE WHERE employee_no = '000102';
    ${results(check("(SELECT COUNT(*) = 1 FROM actual)", "Retirement date excluded"))}
    UPDATE hrm_person SET retire_date = NULL WHERE employee_no = '000102';
    UPDATE hrm_person_assignment SET dispatch_country_code = 'KR', assignment_end_date = CURRENT_DATE WHERE employee_no_snapshot = '000102';
    ${results(`
      ${check("(SELECT COUNT(*) = 2 FROM actual)", "End date inclusive")}
      ${check("(SELECT COUNT(*) = 2 FROM actual WHERE country_code = 'KR')", "Same country multiple people")}
    `)}
    INSERT INTO hrm_person_assignment (
      tenant_id,branch_id,department_key,assignment_key,person_key,employee_no_snapshot,assignment_date,assignment_order,assignment_type_code,
      grade_code,dispatch_country_code,created_by,created_at
    )
    SELECT 101,1,department_key,repeat('f',80),person_key,employee_no_snapshot,CURRENT_DATE,2,'105-030',
           '102-060','US','TEST',created_at
    FROM hrm_person_assignment WHERE employee_no_snapshot='000098' AND dispatch_country_code='KR';
    ${results(check("(SELECT country_code = 'US' FROM actual WHERE employee_no = '000098')", "Same date processing order"))}
    DO $$ BEGIN
      BEGIN
        UPDATE sys_country SET map_latitude = 91, map_longitude = 0 WHERE country_code = 'KR';
        RAISE EXCEPTION 'Invalid latitude accepted';
      EXCEPTION WHEN check_violation THEN NULL; END;
      BEGIN
        UPDATE sys_country SET map_latitude = 0, map_longitude = 181 WHERE country_code = 'KR';
        RAISE EXCEPTION 'Invalid longitude accepted';
      EXCEPTION WHEN check_violation THEN NULL; END;
      BEGIN
        UPDATE sys_country SET map_latitude = 0, map_longitude = NULL WHERE country_code = 'KR';
        RAISE EXCEPTION 'Half coordinate accepted';
      EXCEPTION WHEN check_violation THEN NULL; END;
    END $$;
    INSERT INTO hrm_person_education (
      tenant_id,branch_id,education_key,person_key,school_type_code,school_name,country_code,created_by
    ) SELECT 101,1,repeat('e',80),person_key,'110-010','Fixture','PH','TEST'
      FROM hrm_person WHERE employee_no = '000098';
    ${check("(SELECT COUNT(*) = 2 FROM pg_constraint WHERE connamespace = 'mission_country_test'::regnamespace AND conname IN ('fk_hrm_person_assignment_country', 'fk_hrm_person_education_country'))", "Country references installed")}
    ${check("(SELECT COUNT(*) = 1 FROM hrm_person_education)", "Education uses redesigned country")}
    ${results(check("(SELECT COUNT(*) = 2 FROM actual)", "Related education preserves assignments"))}
    ROLLBACK;
  `;
  const result = spawnSync(process.env.MISSION_SQL_TEST_PSQL,
    ["-X", "-v", "ON_ERROR_STOP=1", "-f", "-"],
    { input: sql, encoding: "utf8", timeout: 60000 });
  if (result.error) throw result.error;
  assert.equal(result.status, 0, result.stderr);
});
