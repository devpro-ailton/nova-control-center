BEGIN READ ONLY;
SET LOCAL statement_timeout = '8s';
SET LOCAL lock_timeout = '2s';
WITH params AS (
 SELECT now() AS collected,
        (now() AT TIME ZONE 'America/Porto_Velho')::date AS local_day,
        date_trunc('day',now() AT TIME ZONE 'America/Porto_Velho') AT TIME ZONE 'America/Porto_Velho' AS day_start,
        date_trunc('month',now() AT TIME ZONE 'America/Porto_Velho') AT TIME ZONE 'America/Porto_Velho' AS month_start
), usage_month AS (
 SELECT u.user_id,u.request_id,u.channel,u.model_name,u.input_tokens,u.output_tokens,u.success,u.created_at
 FROM nova_auth.usage_logs u CROSS JOIN params p
 WHERE u.created_at >= p.month_start AND u.created_at <= p.collected
), usage_user AS (
 SELECT u.user_id,count(*) AS records,count(DISTINCT u.request_id) AS requests,
        count(DISTINCT u.request_id) FILTER (WHERE u.created_at>=p.day_start) AS today_requests,
        sum(u.input_tokens) FILTER (WHERE u.input_tokens>=0) AS input_tokens,
        sum(u.output_tokens) FILTER (WHERE u.output_tokens>=0) AS output_tokens
 FROM usage_month u CROSS JOIN params p GROUP BY u.user_id
), beta AS (
 SELECT b.user_id,count(*) AS accepted FROM nova_auth.beta_request_log b CROSS JOIN params p
 WHERE b.local_day=p.local_day GROUP BY b.user_id
), recent_users AS (
 SELECT user_id,display_name,status FROM nova_auth.users ORDER BY created_at DESC NULLS LAST,user_id LIMIT 500
), user_rows AS (
 SELECT jsonb_build_object(
   'reference',left(u.user_id::text,13),'displayName',left(coalesce(u.display_name,''),100),
   'status',left(u.status,60),'subscriptionStatus',left(s.status,60),
   'planCode',left(pl.plan_code,80),'planActive',pl.active,
   'dailyLimit',pl.daily_message_limit,'monthlyLimit',pl.monthly_token_limit,
   'todayRequests',coalesce(m.today_requests,0),'betaAcceptedToday',coalesce(b.accepted,0),
   'monthRequests',coalesce(m.requests,0),'monthRecords',coalesce(m.records,0),
   'inputTokens',m.input_tokens,'outputTokens',m.output_tokens
 ) AS row_data, u.user_id
 FROM recent_users u
 LEFT JOIN LATERAL (
    SELECT s.plan_id,s.status FROM nova_auth.subscriptions s CROSS JOIN params p
    WHERE s.user_id=u.user_id AND s.starts_at<=p.collected
      AND (s.expires_at IS NULL OR s.expires_at>p.collected)
    ORDER BY s.starts_at DESC,s.created_at DESC NULLS LAST,s.subscription_id LIMIT 1
 ) s ON true
 LEFT JOIN nova_auth.plans pl ON pl.plan_id=s.plan_id
 LEFT JOIN usage_user m ON m.user_id=u.user_id LEFT JOIN beta b ON b.user_id=u.user_id
), plan_rows AS (
 SELECT jsonb_build_object('code',left(p.plan_code,80),'name',left(p.plan_name,100),
    'active',p.active,'price',p.price_monthly,'currency',left(trim(p.currency),8),
    'dailyLimit',p.daily_message_limit,'monthlyLimit',p.monthly_token_limit,'storageMb',p.storage_limit_mb,
    'permissions',coalesce((SELECT jsonb_agg(jsonb_build_object('code',left(x.permission_code,80),'allowed',x.allowed))
           FROM (SELECT permission_code,allowed FROM nova_auth.permissions WHERE plan_id=p.plan_id ORDER BY permission_code,permission_id LIMIT 100) x),'[]'::jsonb),
    'permissionCount',(SELECT count(*) FROM nova_auth.permissions WHERE plan_id=p.plan_id)
 ) AS row_data,p.plan_code
 FROM (SELECT plan_id,plan_code,plan_name,active,price_monthly,currency,daily_message_limit,monthly_token_limit,storage_limit_mb FROM nova_auth.plans ORDER BY plan_code NULLS LAST,plan_id LIMIT 100) p
), channels AS (
 SELECT left(coalesce(channel,'(não informado)'),80) AS label,count(*) AS records
 FROM usage_month GROUP BY 1 ORDER BY records DESC,label LIMIT 20
), models AS (
 SELECT left(coalesce(model_name,'(não informado)'),100) AS label,count(*) AS records
 FROM usage_month GROUP BY 1 ORDER BY records DESC,label LIMIT 20
)
SELECT jsonb_build_object(
 'schemaVersion',1,'collectedAt',to_char(p.collected AT TIME ZONE 'UTC','YYYY-MM-DD"T"HH24:MI:SS"Z"'),
 'localDay',p.local_day::text,'monthStart',(p.month_start AT TIME ZONE 'America/Porto_Velho')::date::text,
 'summary',jsonb_build_object(
   'userCount',(SELECT count(*) FROM nova_auth.users),
   'planCount',(SELECT count(*) FROM nova_auth.plans),
   'activePlanCount',(SELECT count(*) FROM nova_auth.plans WHERE active IS TRUE),
   'monthRecords',(SELECT count(*) FROM usage_month),
   'monthRequests',(SELECT count(DISTINCT request_id) FROM usage_month),
   'monthSuccessRecords',(SELECT count(*) FROM usage_month WHERE success IS TRUE),
   'todayRequests',(SELECT count(DISTINCT request_id) FROM usage_month WHERE created_at>=p.day_start),
   'betaAcceptedToday',(SELECT coalesce(sum(accepted),0) FROM beta),
   'inputTokens',(SELECT sum(input_tokens) FROM usage_month WHERE input_tokens>=0),
   'outputTokens',(SELECT sum(output_tokens) FROM usage_month WHERE output_tokens>=0),
   'completeTokenRecords',(SELECT count(*) FROM usage_month WHERE input_tokens>=0 AND output_tokens>=0)
 ),
 'users',coalesce((SELECT jsonb_agg(row_data ORDER BY user_id) FROM user_rows),'[]'::jsonb),
 'plans',coalesce((SELECT jsonb_agg(row_data ORDER BY plan_code) FROM plan_rows),'[]'::jsonb),
 'channels',coalesce((SELECT jsonb_agg(to_jsonb(c) ORDER BY records DESC,label) FROM channels c),'[]'::jsonb),
 'models',coalesce((SELECT jsonb_agg(to_jsonb(m) ORDER BY records DESC,label) FROM models m),'[]'::jsonb)
)::text FROM params p;
COMMIT;
