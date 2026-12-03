-- Safe smoke check on the ONE configured store. No DDL, business writes, customer data or passwords.
START TRANSACTION READ ONLY;
SELECT DATABASE() AS store_schema, @@server_uuid AS mysql_instance, VERSION() AS mysql_version;
SELECT s.name, s.maintenance, p.vendor_mode FROM site_settings s JOIN market_policy p ON p.id=s.id WHERE s.id=1;
SELECT EXISTS(SELECT 1 FROM access_users) AS directory_initialized;
ROLLBACK;
