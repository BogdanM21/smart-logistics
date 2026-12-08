#!/bin/bash
set -eo pipefail
: "${MYSQL_ROOT_PASSWORD:?Set MYSQL_ROOT_PASSWORD privately}"
: "${TEST_DB_PASSWORD:?Set TEST_DB_PASSWORD privately}"
# mysql --execute receives SQL via stdin. Reject characters which could change the SQL literal.
if [[ ! "$TEST_DB_PASSWORD" =~ ^[A-Za-z0-9_-]{16,128}$ ]]; then
  echo 'TEST_DB_PASSWORD must contain 16-128 ASCII letters/digits/underscore/hyphen' >&2
  exit 1
fi
MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -h "${MYSQL_HOST:-localhost}" -P "${MYSQL_PORT:-3306}" -u root <<SQL
CREATE USER IF NOT EXISTS 'smart_logistics_test_user'@'%' IDENTIFIED BY '$TEST_DB_PASSWORD';
ALTER USER 'smart_logistics_test_user'@'%' IDENTIFIED BY '$TEST_DB_PASSWORD';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'smart_logistics_test_user'@'%';
GRANT ALL PRIVILEGES ON smart_logistics_test.* TO 'smart_logistics_test_user'@'%';
GRANT SELECT ON performance_schema.data_lock_waits TO 'smart_logistics_test_user'@'%';
GRANT SELECT ON performance_schema.data_locks TO 'smart_logistics_test_user'@'%';
GRANT SELECT ON performance_schema.threads TO 'smart_logistics_test_user'@'%';
SQL
