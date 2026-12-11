CREATE ROLE sad_app_test LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE PASSWORD 'test-app-password';
ALTER DATABASE auto_dev_app_test OWNER TO sad_app_test;
