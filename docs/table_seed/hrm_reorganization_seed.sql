INSERT INTO public.hrm_reorganization (
    tenant_id, branch_id, reorganization_key, reorganization_date, is_confirmed, is_active,
    title, remark, is_deleted, deleted_at, deleted_by,
    created_by, created_at, created_ip, updated_by, updated_at, updated_ip
) VALUES (
    1, 1, 'e0212441546e5799a80077c5ef1acf3d16419877c8cd471f34e2f6ce25c10911eb4b2feaf4bdf378',
    '2026-01-01', true, true, '2026-01 다사랑교회 조직체계', '샘플 조직개편 헤더',
    false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0',
    'system', CURRENT_TIMESTAMP, inet '0.0.0.0'
);
