-- Run only against an empty, disposable database with the event DDL installed.
\ir '..\\..\\..\\..\\docs\\table_seed\\cal_event_seed.sql'

DO $$
BEGIN
    IF (SELECT count(*) FROM public.cal_event WHERE tenant_id = 1 AND branch_id = 1) <> 2
       OR EXISTS (SELECT 1 FROM public.cal_event WHERE (tenant_id, branch_id) <> (1, 1))
       OR NOT EXISTS (
           SELECT 1 FROM public.cal_event
           WHERE tenant_id = 1 AND branch_id = 1
             AND event_key = '382d2e1c2d96fcee50c5fdd8db7c4206a503119215993e815caf258e57f09b3acbf51cbcd436bace'
             AND category_cd = '201-010' AND title = 'TEST'
             AND reg_dtm = '2026-10-09 16:28:27.914988+09'::timestamptz
       )
       OR NOT EXISTS (
           SELECT 1 FROM public.cal_event
           WHERE tenant_id = 1 AND branch_id = 1
             AND event_key = '4634a4c381b3bcb5660fba454396bbc39740edf77b1ea25e82746e41034aae09e5eab35ca09c1f95'
             AND category_cd = '201-020' AND title = 'TEST2'
             AND reg_dtm = '2026-10-09 16:28:39.793904+09'::timestamptz
       )
       OR EXISTS (
           SELECT 1 FROM public.cal_event
           WHERE is_deleted OR deleted_at IS NOT NULL OR deleted_by IS NOT NULL
              OR created_by <> 'system' OR updated_by IS DISTINCT FROM 'system'
              OR updated_at IS DISTINCT FROM created_at
              OR created_ip IS DISTINCT FROM inet '0.0.0.0' OR updated_ip IS DISTINCT FROM inet '0.0.0.0'
       ) THEN
        RAISE EXCEPTION 'Event data or audit metadata was not preserved';
    END IF;
    INSERT INTO public.cal_event
        (tenant_id, branch_id, category_cd, title, start_dtm, end_dtm, created_by)
    VALUES (102, 2, 'test', 'Without corp', now(), now(), 'test');
    IF NOT EXISTS (SELECT 1 FROM public.cal_event WHERE tenant_id = 102 AND branch_id = 2 AND title = 'Without corp') THEN
        RAISE EXCEPTION 'Event row unexpectedly requires a com_corp reference';
    END IF;
END;
$$;
