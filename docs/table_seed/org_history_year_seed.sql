-- One-time seed; load org_history_year before org_history_event.
-- Stop writes and ID allocation, including sessions with cached sequence values.
-- Legacy reg_*/upd_* columns have no destination; the source seed remains authoritative.
-- Existing created_*/updated_* values and CURRENT_TIMESTAMP expressions are retained.
\set ON_ERROR_STOP on
BEGIN;
LOCK TABLE public.org_history_year IN ACCESS EXCLUSIVE MODE;

INSERT INTO public.org_history_year (
    tenant_id, branch_id, history_id, year_label, year_no, use_yn, sort_order, is_deleted, deleted_at, deleted_by, created_by, created_at, created_ip, updated_by, updated_at, updated_ip
) VALUES
    (1, 1, 1, '2026년', 2026, 'Y', 1, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 2, '2025년', 2025, 'Y', 2, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 3, '2024년', 2024, 'Y', 3, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 4, '2023년', 2023, 'Y', 4, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 5, '2022년', 2022, 'Y', 5, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 6, '2021년', 2021, 'Y', 6, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 7, '2020년', 2020, 'Y', 7, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 8, '2019년', 2019, 'Y', 8, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 9, '2018년', 2018, 'Y', 9, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 10, '2017년', 2017, 'Y', 10, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 11, '2016년', 2016, 'Y', 11, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 12, '2015년', 2015, 'Y', 12, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 13, '2014년', 2014, 'Y', 13, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 14, '2013년', 2013, 'Y', 14, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 15, '2012년', 2012, 'Y', 15, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 16, '2011년', 2011, 'Y', 16, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 17, '2010년', 2010, 'Y', 17, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 18, '2009년', 2009, 'Y', 18, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 19, '2008년', 2008, 'Y', 19, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 20, '2007년', 2007, 'Y', 20, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 21, '2006년', 2006, 'Y', 21, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 22, '2005년', 2005, 'Y', 22, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 23, '2004년', 2004, 'Y', 23, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 24, '2003년', 2003, 'Y', 24, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 25, '2002년', 2002, 'Y', 25, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 26, '2001년', 2001, 'Y', 26, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 27, '2000년', 2000, 'Y', 27, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 28, '1999년', 1999, 'Y', 28, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 29, '1998년', 1998, 'Y', 29, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 30, '1997년', 1997, 'Y', 30, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 31, '1996년', 1996, 'Y', 31, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 32, '1995년', 1995, 'Y', 32, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 33, '1994년', 1994, 'Y', 33, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 34, '1993년', 1993, 'Y', 34, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 35, '1992년', 1992, 'Y', 35, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 36, '1991년', 1991, 'Y', 36, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 37, '1990년', 1990, 'Y', 37, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 38, '1989년', 1989, 'Y', 38, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 39, '1988년', 1988, 'Y', 39, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0'),
    (1, 1, 40, '1987년', 1987, 'Y', 40, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0');

COMMIT;
