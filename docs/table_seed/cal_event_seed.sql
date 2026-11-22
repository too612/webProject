INSERT INTO public.cal_event (
    tenant_id, branch_id, event_key, category_cd, title, description, start_dtm, end_dtm,
    all_day_yn, location_nm, color_cd, use_yn, reg_user, reg_dtm, reg_ip, upd_user, upd_dtm, upd_ip,
    is_deleted, deleted_at, deleted_by, created_by, created_at, created_ip, updated_by, updated_at, updated_ip
) VALUES
	 (1,1,'382d2e1c2d96fcee50c5fdd8db7c4206a503119215993e815caf258e57f09b3acbf51cbcd436bace','201-010','TEST',NULL,'2026-10-09 16:28:00+09','2026-10-09 17:28:00+09','Y','TEST','sky','Y','system','2026-10-09 16:28:27.914988+09','::1'::inet,'system','2026-10-09 16:28:27.914988+09','::1'::inet,false,NULL,NULL,'system',CURRENT_TIMESTAMP,inet '0.0.0.0','system',CURRENT_TIMESTAMP,inet '0.0.0.0'),
	 (1,1,'4634a4c381b3bcb5660fba454396bbc39740edf77b1ea25e82746e41034aae09e5eab35ca09c1f95','201-020','TEST2','111','2026-10-09 16:28:00+09','2026-10-23 17:28:00+09','Y','1111','green','Y','system','2026-10-09 16:28:39.793904+09','::1'::inet,'system','2026-10-09 16:28:39.793904+09','::1'::inet,false,NULL,NULL,'system',CURRENT_TIMESTAMP,inet '0.0.0.0','system',CURRENT_TIMESTAMP,inet '0.0.0.0');