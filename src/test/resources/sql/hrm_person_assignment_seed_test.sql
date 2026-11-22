-- Run only against a disposable database with person, concurrent, organization
-- and legacy assignment DDL and seeds installed. The organization date below
-- is synthetic test data; it is not a correction to the repository seed.
\set ON_ERROR_STOP on
UPDATE public.hrm_org_reorg SET reorg_dt = '1990-01-01';

SELECT json_object_agg(trim(a.assignment_key), trim(d.dept_key))::text AS assignment_department_map
FROM public.hrm_assignment a
JOIN public.hrm_org_dept d
  ON d.tenant_id = a.tenant_id AND d.branch_id = a.branch_id AND d.dept_cd = a.dept_cd
\gset
\ir '..\\..\\..\\..\\docs\\table_seed\\hrm_person_assignment_seed.sql'

DO $$
BEGIN
    IF (SELECT count(*) FROM public.hrm_person_assignment) <> 20
       OR EXISTS (
           SELECT tenant_id, branch_id, assignment_key, person_key, employee_no,
                  concurrent_key, assignment_date, assignment_order, assignment_type_code,
                  dept_cd, grade_code, position_code, employment_type_code, job_title_code,
                  assignment_content, assignment_end_date, dispatch_country_code, remark,
                  version, historical_reason
           FROM public.hrm_assignment
           EXCEPT
           SELECT a.tenant_id, a.branch_id, a.assignment_key, a.person_key, a.employee_no_snapshot,
                  a.concurrent_key, a.assignment_date, a.assignment_order, a.assignment_type_code,
                  d.dept_cd, a.grade_code, a.position_code, a.employment_type_code, a.job_title_code,
                  a.assignment_content, a.assignment_end_date, a.dispatch_country_code, a.remark,
                  a.version, a.historical_reason
           FROM public.hrm_person_assignment a
           JOIN public.hrm_org_dept d
             ON d.tenant_id = a.tenant_id AND d.branch_id = a.branch_id
            AND d.dept_key = a.department_key
       ) THEN
        RAISE EXCEPTION 'Assignment seed data does not match the source';
    END IF;
    IF EXISTS (
        SELECT 1 FROM public.hrm_person p
        WHERE p.applied_assignment_key IS NOT NULL AND NOT EXISTS (
            SELECT 1 FROM public.hrm_person_assignment a
            WHERE a.tenant_id = p.tenant_id AND a.branch_id = p.branch_id
              AND a.person_key = p.person_key
              AND a.assignment_key = p.applied_assignment_key
              AND a.version = p.applied_assignment_version
        )
    ) THEN
        RAISE EXCEPTION 'A person assignment pointer does not match the source assignments';
    END IF;
END
$$;
