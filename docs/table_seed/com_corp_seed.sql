\set ON_ERROR_STOP on
\if :{?church_domain}
\else
\prompt 'Church hostname or IPv4 address (without port): ' church_domain
\endif
SELECT set_config('bootstrap.church_domain', :'church_domain', false) AS bootstrap_church_domain
\gset
DO $check$
DECLARE
    hostname text := current_setting('bootstrap.church_domain');
BEGIN
    IF length(hostname) > 253 OR hostname !~ '^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)*$' THEN
        RAISE EXCEPTION 'Church hostname must be lowercase ASCII without scheme or port';
    END IF;
END
$check$;

INSERT INTO public.com_corp (
    tenant_id, branch_id, domain_name, corp_name, business_registration_number, chief_name, chief_image_path, phone_number, postal_code, address_line1, address_line2, introduction, photo_path, is_active, is_deleted, deleted_at, deleted_by, created_by, created_at, created_ip, updated_by, updated_at, updated_ip
) VALUES
    (1, 1, :'church_domain', '다사랑교회', '1110-222-2222', '김형수', 'split-editor-image', '031-373-2071', '18143', '경기도 오산시 오산로132번길 28-19 ', '승희프라자 5층 다사랑교회', '<p style="text-align: center;"><strong>사랑하는 성도 여러분,</strong></p><p>은혜와 평강이 우리 주 예수 그리스도의 이름으로 여러분 모두에게 함께하시기를 기원합니다.</p><p>저희 교회를 찾아주신 여러분을 진심으로 환영하며, 이 자리에 함께할 수 있음에 하나님께 깊이 감사드립니다.</p><p>저희 교회는 하나님의 말씀 위에 굳게 서서, 예배와 기도, 섬김과 사랑을 통해 하나님의 나라를 이 땅에 이루어 가고자 합니다. 한 사람 한 사람이 그리스도 안에서 온전히 세워지고, 서로 사랑하며, 세상을 향해 빛과 소금의 역할을 감당하는 공동체가 되기를 간절히 소망합니다.</p><p>처음 오신 분이든, 오랫동안 함께해 오신 분이든, 이곳이 여러분에게 참된 쉼과 회복의 자리가 되기를 바랍니다. 삶의 어떤 자리에 계시든지, 하나님께서는 여러분을 사랑하시고 여러분의 삶을 인도하십니다. 저희 교회 공동체가 그 여정에 함께하는 귀한 동반자가 되겠습니다.</p><p></p><p>앞으로도 말씀과 기도로 하나 되어, 은혜 위에 은혜를 더하시는 하나님의 인도하심을 함께 경험해 나가기를 소망합니다.</p><p><strong>"여호와는 나의 목자시니 내게 부족함이 없으리로다"</strong> (시편 23:1)</p><p></p><p>여러분의 가정과 삶 위에 하나님의 크신 축복이 언제나 넘치기를 기도드립니다.</p><p></p><p>담임목사 <strong>김형수</strong> 드림</p>', NULL, true, false, NULL, NULL, 'system', CURRENT_TIMESTAMP, inet '0.0.0.0', 'system', CURRENT_TIMESTAMP, inet '0.0.0.0');
