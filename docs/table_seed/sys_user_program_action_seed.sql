-- Direct permission example for the existing baseline administrator only; no new account is created.
INSERT INTO public.sys_user_program_action
    (tenant_id, branch_id, user_seq, program_id, action_code, is_allowed, created_by)
SELECT u.tenant_id, u.branch_id, u.user_seq, a.program_id, a.action_code, true, 'system'
FROM public.sys_user u
JOIN public.sys_program_action a ON a.tenant_id = u.tenant_id AND a.branch_id = u.branch_id
WHERE u.tenant_id = 1 AND u.branch_id = 1 AND u.user_id = 'admin' AND NOT u.is_deleted
  AND a.program_id = 'PROGRAM_PASTOR' AND a.action_code = 'READ' AND a.is_active AND NOT a.is_deleted;
