-- Explicit sample grants; there is no administrator bypass in the permission evaluator.
INSERT INTO public.sys_role_program_action
    (tenant_id, branch_id, role_id, program_id, action_code, is_allowed, created_by)
SELECT a.tenant_id, a.branch_id, r.role_id, a.program_id, a.action_code, true, 'system'
FROM public.sys_program_action a
JOIN public.sys_role r ON r.tenant_id = a.tenant_id AND r.branch_id = a.branch_id
WHERE a.tenant_id = 1 AND a.branch_id = 1 AND a.is_active AND NOT a.is_deleted
  AND (
      r.role_id = 'R_ADM_001'
      OR (r.role_id = 'R_USER_001' AND a.action_code = 'READ')
      OR (r.role_id = 'R_GEN_001' AND a.program_id IN (
          'PROGRAM_HISTORY', 'PROGRAM_SERMONS', 'PROGRAM_SCHOOL', 'PROGRAM_YOUTH',
          'PROGRAM_NOTICE', 'PROGRAM_BULLETIN', 'PROGRAM_GALLERY', 'PROGRAM_EVENTCALENDAR',
          'PROGRAM_MISSION', 'PROGRAM_MEMBER', 'PROGRAM_BANNER'
      ) AND a.action_code IN ('READ', 'CREATE', 'UPDATE', 'DELETE'))
  );
