-- This update applies only to the baseline administrator inserted by sys_user_seed.sql.
UPDATE public.sys_user
   SET use_yn = 'Y', erp_yn = 'Y', community_yn = 'Y', mypage_yn = 'Y', system_yn = 'Y'
 WHERE tenant_id = 1 AND branch_id = 1 AND user_id = 'admin'
   AND status = 'A' AND NOT is_deleted;
