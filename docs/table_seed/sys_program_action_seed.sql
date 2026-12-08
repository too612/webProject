-- Single-site baseline only. Exports remain disabled until a guarded export API exists.
INSERT INTO public.sys_program_action
    (tenant_id, branch_id, program_id, action_code, action_name, is_active, created_by)
SELECT p.tenant_id, p.branch_id, p.program_id, a.code, a.name, a.supported, 'system'
FROM public.sys_program p
CROSS JOIN (VALUES
    ('READ', '조회', true), ('CREATE', '등록', true), ('UPDATE', '수정', true),
    ('DELETE', '삭제', true), ('EXPORT_EXCEL', '엑셀', false), ('EXPORT_PDF', 'PDF', false)
) AS a(code, name, supported)
WHERE p.tenant_id = 1 AND p.branch_id = 1 AND NOT p.is_deleted;
