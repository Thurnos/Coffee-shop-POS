-- Fails (non-zero exit) if the schema is incomplete; otherwise prints a short summary.
-- Run by build-database.sh, or by hand:  psql -d brewpos -v ON_ERROR_STOP=1 -f database/verify.sql

DO $$
DECLARE
    missing text;
BEGIN
    SELECT string_agg(t, ', ') INTO missing
    FROM unnest(ARRAY['option_group', 'extra_option', 'menu_item', 'customer', 'orders', 'order_line',
                      'order_line_extras', 'staff_user', 'print_job', 'shop_settings', 'shift']) AS t
    WHERE to_regclass('public.' || t) IS NULL;
    IF missing IS NOT NULL THEN
        RAISE EXCEPTION 'Missing tables: %', missing;
    END IF;
    IF (SELECT count(*) FROM shop_settings) <> 1 THEN
        RAISE EXCEPTION 'shop_settings must have exactly one row';
    END IF;
END
$$;

SELECT 'menu items' AS what, count(*) AS rows FROM menu_item
UNION ALL SELECT 'extras', count(*) FROM extra_option
UNION ALL SELECT 'staff logins (owner is created when the app first starts)', count(*) FROM staff_user
UNION ALL SELECT 'orders', count(*) FROM orders;
