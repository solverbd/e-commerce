#!/usr/bin/env python3
"""Verify an authenticated Z Commerce snapshot; optionally restore to a confirmed EMPTY MySQL database.
Install cryptography and pymysql in a separate environment. Never use an online unzip service.
"""
import argparse
import base64
import getpass
import io
import json
import os
import re
import zipfile
from datetime import datetime, timezone
from decimal import Decimal
from pathlib import Path


def validate_target(database, confirmation):
    if (not re.fullmatch(r'[a-zA-Z0-9_]{1,64}', database) or database != confirmation
            or database.lower() in {'mysql', 'sys', 'performance_schema', 'information_schema'}):
        raise ValueError('Repeat the empty application schema name with --confirm-empty; never restore to a system schema')


def require_empty(cursor, database):
    cursor.execute('SELECT DATABASE()')
    if cursor.fetchone() != (database,):
        raise ValueError('Unexpected destination; nothing was changed')
    cursor.execute('SHOW FULL TABLES')
    if cursor.fetchone() is not None:
        raise ValueError('Destination must be EMPTY; nothing was changed')


def create_tables(schema, table_names):
    # Z Commerce snapshots use additive CREATE TABLE statements. A restore never needs
    # USE, DROP, qualified destinations, or IF NOT EXISTS (which could reuse a table).
    ddl = '\n'.join(line for line in schema.splitlines() if not line.lstrip().startswith('--'))
    remaining, plan = set(table_names), []
    if not remaining or len(remaining) != len(table_names):
        raise ValueError('An archive must list every table exactly once')
    for statement in filter(str.strip, ddl.split(';')):
        match = re.fullmatch(r'CREATE\s+TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?([a-z_]+)\s*(\(.*\))',
                             statement.strip(), flags=re.IGNORECASE | re.DOTALL)
        if not match or match[1] not in remaining:
            raise ValueError('Unexpected table definition in backup schema')
        remaining.remove(match[1])
        plan.append(f'CREATE TABLE `{match[1]}` {match[2]}')
    if remaining:
        raise ValueError('Missing table definition in backup schema')
    return plan


def quarantine(c, tables):
    # Never replay payments, shipments, email, or exports when verifying a restored snapshot.
    c.execute('UPDATE site_settings SET maintenance=true,auto_dispatch=false')
    c.execute('UPDATE integrations SET enabled=false,live_mode=false')
    c.execute('UPDATE market_policy SET backup_auto=false')
    c.execute("UPDATE integration_events SET status='Needs review' WHERE status IN ('Pending','Sending')")
    if 'commerce_deliveries' in tables:
        c.execute("UPDATE commerce_deliveries SET state_name='Skipped' WHERE state_name IN ('Pending','Sending')")
    c.execute("UPDATE mail_outbox SET state_name='Skipped' WHERE state_name IN ('Pending','Sending')")
    c.execute("UPDATE campaigns SET state_name='Draft',scheduled_for=NULL WHERE state_name='Scheduled'")
    c.execute("UPDATE backup_runs SET state_name='Expired',detail='Previous archive storage not restored' WHERE state_name IN ('Running','Ready')")


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('archive', type=Path)
    p.add_argument('--project-zip', type=Path, help='Save the bundled sources at a NEW path')
    p.add_argument('--database', help='Empty replacement MySQL schema (verify-only when omitted)')
    p.add_argument('--confirm-empty', help='Repeat the database name to explicitly authorize recovery')
    p.add_argument('--host', default='127.0.0.1')
    p.add_argument('--port', type=int, default=3306)
    # Old recovery jobs may omit --user. New installations pass their actual MySQL account.
    p.add_argument('--user', default=os.getenv('DB_USER', 'fruitpop'))
    args = p.parse_args()
    if args.database is not None:
        validate_target(args.database, args.confirm_empty)
    elif args.confirm_empty is not None:
        p.error('--confirm-empty requires --database')
    raw = args.archive.read_bytes()
    if not raw.startswith(b'FPOP2\n'):
        raise ValueError('Not a Z Commerce v2 archive')
    key = base64.b64decode(os.getenv('BACKUP_KEY') or getpass.getpass('Backup key: '), validate=True)
    from cryptography.hazmat.primitives.ciphers.aead import AESGCM
    z = zipfile.ZipFile(io.BytesIO(AESGCM(key).decrypt(raw[6:18], raw[18:], None)))
    manifest = json.loads(z.read('manifest.json'))
    tables = manifest['tables']
    if manifest['format'] != 2 or not all(re.fullmatch(r'[a-z_]+', t) for t in tables):
        raise ValueError('Unexpected manifest')
    if z.testzip():
        raise ValueError('Archive checksum failed')
    project = z.read('project.zip')
    with zipfile.ZipFile(io.BytesIO(project)) as source:
        if source.testzip() or source.read('backend/src/main/resources/schema.sql') != z.read('schema.sql'):
            raise ValueError('Source bundle and database schema disagree')
    # Verify schema coverage even for archive-only checks, before claiming the source copy is recoverable.
    plan = create_tables(z.read('schema.sql').decode(), tables)
    for t in tables:
        if len(json.loads(z.read(f'tables/{t}.json'))) != manifest['rowCounts'][t]:
            raise ValueError('Row count mismatch: '+t)
    print(f"Verified {len(tables)} tables and project sources, snapshot {manifest['createdAt']}")
    if args.project_zip:
        with args.project_zip.open('xb') as dest:
            dest.write(project)
    if not args.database:
        return
    import pymysql
    conn = pymysql.connect(host=args.host, port=args.port, user=args.user, database=args.database,
                           password=os.getenv('RESTORE_DB_PASSWORD') or getpass.getpass('Recovery DB password: '),
                           charset='utf8mb4', autocommit=False)
    try:
        with conn.cursor() as c:
            require_empty(c, args.database)
            c.execute("SET time_zone='+00:00'")
            for statement in plan:
                c.execute(statement)
            for t in tables:
                c.execute(f'SHOW COLUMNS FROM `{t}`')
                cols = [r[0] for r in c.fetchall()]
                if not all(re.fullmatch(r'[a-z_0-9]+', k) for k in cols):
                    raise ValueError('Unexpected column name')
                rows = json.loads(z.read(f'tables/{t}.json'), parse_float=Decimal)
                def value(v):
                    if isinstance(v,str) and re.fullmatch(r'\d{4}-\d\d-\d\dT[0-9:.]+Z',v):
                        return datetime.fromisoformat(v[:-1]+'+00:00').astimezone(timezone.utc).replace(tzinfo=None)
                    return v
                sql = f'INSERT INTO `{t}` (' + ','.join('`'+k+'`' for k in cols) + ') VALUES (' + ','.join(['%s']*len(cols)) + ')'
                for i in range(0, len(rows), 500):
                    c.executemany(sql, [tuple(value(r[k]) for k in cols) for r in rows[i:i+500]])
            quarantine(c, tables)
        conn.commit()
        print('Restored to the empty database in maintenance mode. Reconcile queues and balances before cutover.')
    finally:
        conn.close()

if __name__ == '__main__':
    main()
