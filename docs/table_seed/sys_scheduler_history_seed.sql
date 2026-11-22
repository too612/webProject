INSERT INTO public.sys_scheduler_history (
    tenant_id, branch_id, history_id, job_code, trigger_type, status, scheduled_at, started_at, finished_at, duration_ms, processed_count, message, error_message, instance_id, reg_dtm, created_by, created_at, is_deleted, deleted_at, deleted_by, created_ip, updated_by, updated_at, updated_ip
) VALUES
    (:'tenant_id'::bigint, :'branch_id'::bigint, 1, 'HRM_ASSIGNMENT_SYNC', 'CATCHUP', 'SUCCESS', '2026-10-09 18:22:54.744196+09', '2026-10-09 18:22:54.765196+09', '2026-10-09 18:22:55.165815+09', 400, 18, '발령 마스터 동기화 완료', NULL, '35676@DESKTOP-CG9F5CH#c57a0ed6', '2026-10-09 18:22:54.768121+09', :'source_created_by', '2026-10-09 18:22:54.768121+09', DEFAULT, DEFAULT, DEFAULT, DEFAULT, DEFAULT, DEFAULT, DEFAULT);
