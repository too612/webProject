-- Run with psql against the explicitly selected, empty target database.
\set ON_ERROR_STOP on
\encoding UTF8
\if :{?confirm_database}
\else
\prompt 'Target database name: ' confirm_database
\endif

BEGIN;
SELECT set_config('bootstrap.target_database', :'confirm_database', true) AS bootstrap_target
\gset
DO $check$
BEGIN
    IF current_database() <> current_setting('bootstrap.target_database') THEN
        RAISE EXCEPTION 'Connected database does not match the confirmed target';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'church_owner' AND NOT rolcanlogin AND NOT rolsuper) THEN
        RAISE EXCEPTION 'Required non-login, non-superuser role church_owner does not exist';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'church_app' AND rolcanlogin AND NOT rolsuper
                   AND NOT rolcreatedb AND NOT rolcreaterole) THEN
        RAISE EXCEPTION 'Required non-administrative login role church_app does not exist';
    END IF;
END
$check$;

CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS pgcrypto;

\ir cal_event.sql
\ir com_chat_knowledge.sql
\ir com_code.sql
\ir com_comment.sql
\ir com_corp.sql
\ir com_file.sql
\ir com_history.sql
\ir com_history_event.sql
\ir com_post.sql
\ir com_post_ai_chunk.sql
\ir com_post_revision.sql
\ir hrm_org_reorg.sql
\ir hrm_org_dept.sql
\ir hrm_org_dept_hist.sql
\ir hrm_person.sql
\ir hrm_concurrent_person.sql
\ir hrm_assignment.sql
\ir hrm_career.sql
\ir hrm_education.sql
\ir hrm_person_concurrent.sql
\ir hrm_person_assignment.sql
\ir hrm_person_career.sql
\ir hrm_person_education.sql
\ir hrm_reorganization.sql
\ir hrm_worship_time.sql
\ir org_history_year.sql
\ir org_history_event.sql
\ir sys_country.sql
\ir sys_country_code.sql
\ir sys_menu.sql
\ir sys_program.sql
\ir sys_role.sql
\ir sys_program_action.sql
\ir sys_role_program_action.sql
\ir sys_scheduler_business_hold.sql
\ir sys_scheduler_definition.sql
\ir sys_scheduler_execution.sql
\ir sys_scheduler_hold.sql
\ir sys_scheduler_job.sql
\ir sys_scheduler_history.sql
\ir sys_scheduler_pause.sql
\ir sys_scheduler_suspension.sql
\ir sys_terms_policy.sql
\ir sys_user.sql
\ir sys_user_role.sql
\ir sys_user_program_action.sql
\ir sys_permission_history.sql
\ir sys_user_terms_consent.sql
ALTER FUNCTION public.fn_sys_user_terms_consent_snapshot() OWNER TO church_owner;
GRANT USAGE ON SCHEMA public TO church_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO church_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO church_app;
REVOKE UPDATE, DELETE, TRUNCATE ON public.sys_permission_history FROM church_app;
COMMIT;
