-- One-time baseline seed for an empty database. See docs/md/core/tenant-data-policy.md.
\set ON_ERROR_STOP on
\encoding UTF8
\if :{?confirm_database}
\else
\prompt 'Target database name: ' confirm_database
\endif
\if :{?source_utc_offset_minutes}
\else
\prompt 'Verified source UTC offset in minutes: ' source_utc_offset_minutes
\endif
\if :{?source_created_by}
\else
\prompt 'Verified scheduler history creator: ' source_created_by
\endif
\if :{?source_creators}
\else
\prompt 'Verified consent creators JSON (keys 10, 11, 12): ' source_creators
\endif
\set tenant_id 1
\set branch_id 1

SELECT set_config('bootstrap.target_database', :'confirm_database', false) AS bootstrap_target,
       set_config('bootstrap.source_offset', :'source_utc_offset_minutes', false) AS bootstrap_offset,
       set_config('bootstrap.scheduler_creator', :'source_created_by', false) AS bootstrap_scheduler_creator,
       set_config('bootstrap.consent_creators', :'source_creators', false) AS bootstrap_consent_creators
\gset

DO $check$
DECLARE
    table_name text;
    has_rows boolean;
    creators jsonb := current_setting('bootstrap.consent_creators')::jsonb;
    creator_key text;
    source_offset integer := current_setting('bootstrap.source_offset')::integer;
BEGIN
    IF current_database() <> current_setting('bootstrap.target_database') THEN
        RAISE EXCEPTION 'Connected database does not match the confirmed target';
    END IF;
    IF source_offset NOT BETWEEN -840 AND 840 THEN
        RAISE EXCEPTION 'Source UTC offset must be between -840 and 840 minutes';
    END IF;
    IF btrim(current_setting('bootstrap.scheduler_creator')) = '' THEN
        RAISE EXCEPTION 'The scheduler history creator must not be empty';
    END IF;
    IF jsonb_typeof(creators) <> 'object' THEN
        RAISE EXCEPTION 'Consent creators must be a JSON object';
    END IF;
    FOREACH creator_key IN ARRAY ARRAY['10', '11', '12']
    LOOP
        IF jsonb_typeof(creators -> creator_key) IS DISTINCT FROM 'string'
           OR btrim(creators ->> creator_key) = '' THEN
            RAISE EXCEPTION 'A nonempty consent creator is required for ID %', creator_key;
        END IF;
    END LOOP;
    IF to_regprocedure('crypt(text,text)') IS NULL OR to_regprocedure('gen_salt(text,integer)') IS NULL
       OR to_regprocedure('gen_random_bytes(integer)') IS NULL THEN
        RAISE EXCEPTION 'pgcrypto functions are not available in the search path';
    END IF;
    FOREACH table_name IN ARRAY ARRAY[
        'cal_event', 'com_chat_knowledge', 'com_code', 'com_corp',
        'com_history', 'com_history_event', 'hrm_org_reorg', 'hrm_org_dept',
        'hrm_person', 'hrm_person_concurrent', 'hrm_person_assignment',
        'hrm_reorganization', 'hrm_worship_time', 'org_history_year',
        'org_history_event', 'sys_country', 'sys_country_code', 'sys_menu',
        'sys_program', 'sys_role', 'sys_program_action', 'sys_role_program_action',
        'sys_user_program_action', 'sys_permission_history',
        'sys_scheduler_job', 'sys_scheduler_history', 'sys_terms_policy',
        'sys_user', 'sys_user_role', 'sys_user_terms_consent'
    ]
    LOOP
        EXECUTE format('SELECT EXISTS (SELECT 1 FROM public.%I)', table_name) INTO has_rows;
        IF has_rows THEN
            RAISE EXCEPTION 'Seed target public.% is not empty', table_name;
        END IF;
    END LOOP;
END
$check$;

\ir com_corp_seed.sql
\ir com_code_seed.sql
\ir sys_country_code_seed.sql
\ir sys_country_seed.sql
\ir hrm_org_reorg_seed.sql
\ir hrm_org_dept_seed.sql
\ir hrm_person_seed.sql
\ir hrm_person_concurrent_seed.sql
\ir hrm_person_assignment_seed.sql
\ir hrm_person_career_seed.sql
\ir hrm_person_education_seed.sql
\ir hrm_career_seed.sql
\ir hrm_education_seed.sql
\ir hrm_reorganization_seed.sql
\ir hrm_worship_time_seed.sql
\ir sys_user_seed.sql
\ir sys_user_seed_migration.sql
\ir sys_terms_policy_seed.sql
\ir sys_user_terms_consent_seed.sql
\ir sys_role_seed.sql
\ir sys_program_seed.sql
\ir sys_program_action_seed.sql
\ir sys_role_program_action_seed.sql
\ir sys_user_role_seed.sql
\ir sys_user_program_action_seed.sql
\ir sys_menu_seed.sql
\ir sys_scheduler_job_seed.sql
\ir sys_scheduler_history_seed.sql
\ir com_chat_knowledge_seed.sql
\ir cal_event_seed.sql
\ir com_history_seed.sql
\ir com_history_event_seed.sql
\ir org_history_year_seed.sql
\ir org_history_event_seed.sql
\ir seed_sequence_sync.sql
