#!/usr/bin/env python3
"""Verify an authenticated FruitPop snapshot; optionally restore to an EMPTY staging database.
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
from cryptography.hazmat.primitives.ciphers.aead import AESGCM


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('archive', type=Path)
    p.add_argument('--project-zip', type=Path, help='Save the bundled sources at a NEW path')
    p.add_argument('--database', help='Optional empty fruitpop_restore_* MySQL schema')
    p.add_argument('--host', default='127.0.0.1')
    p.add_argument('--port', type=int, default=3306)
    p.add_argument('--user', default='fruitpop_restore')
    args = p.parse_args()
    raw = args.archive.read_bytes()
    if not raw.startswith(b'FPOP2\n'):
        raise ValueError('Not a FruitPop v2 archive')
    key = base64.b64decode(os.getenv('BACKUP_KEY') or getpass.getpass('Backup key: '), validate=True)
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
    for t in tables:
        if len(json.loads(z.read(f'tables/{t}.json'))) != manifest['rowCounts'][t]:
            raise ValueError('Row count mismatch: '+t)
    print(f"Verified {len(tables)} tables and project sources, snapshot {manifest['createdAt']}")
    if args.project_zip:
        with args.project_zip.open('xb') as dest:
            dest.write(project)
    if not args.database:
        return
    if not re.fullmatch(r'fruitpop_restore_[a-z0-9_]+', args.database):
        raise ValueError('Restore only to a new fruitpop_restore_* staging schema')
    import pymysql
    conn = pymysql.connect(host=args.host, port=args.port, user=args.user, database=args.database,
                           password=os.getenv('RESTORE_DB_PASSWORD') or getpass.getpass('Staging DB password: '),
                           charset='utf8mb4', autocommit=False)
    try:
        with conn.cursor() as c:
            c.execute('SHOW TABLES')
            if c.fetchall():
                raise ValueError('Destination must be EMPTY; nothing was changed')
            c.execute("SET time_zone='+00:00'")
            ddl = '\n'.join(l for l in z.read('schema.sql').decode().splitlines() if not l.lstrip().startswith('--'))
            for statement in ddl.split(';'):
                if statement.strip():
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
            # Never replay payments, shipments, email, or exports when verifying a restored snapshot.
            c.execute('UPDATE site_settings SET maintenance=true,auto_dispatch=false')
            c.execute('UPDATE integrations SET enabled=false,live_mode=false')
            c.execute('UPDATE market_policy SET backup_auto=false')
            c.execute("UPDATE integration_events SET status='Needs review' WHERE status IN ('Pending','Sending')")
            c.execute("UPDATE mail_outbox SET state_name='Skipped' WHERE state_name IN ('Pending','Sending')")
            c.execute("UPDATE campaigns SET state_name='Draft',scheduled_for=NULL WHERE state_name='Scheduled'")
            c.execute("UPDATE backup_runs SET state_name='Expired',detail='Previous archive storage not restored' WHERE state_name IN ('Running','Ready')")
        conn.commit()
        print('Restored to staging in maintenance mode. Reconcile queues and balances before cutover.')
    finally:
        conn.close()

if __name__ == '__main__':
    main()
