from pathlib import Path
import re
import unittest
from unittest.mock import Mock
from scripts.restore import create_tables, require_empty, validate_target, quarantine


class RestoreDestinationTest(unittest.TestCase):
    def test_single_database_requires_explicit_confirmation(self):
        validate_target('zcommerce', 'zcommerce')
        for name, confirm in [('zcommerce', None), ('zcommerce', 'other'), ('mysql', 'mysql'), ('sys', 'sys')]:
            with self.subTest(name=name, confirm=confirm), self.assertRaises(ValueError):
                validate_target(name, confirm)

    def test_preflight_only_reads_and_refuses_existing_tables_or_views(self):
        for row in [('market_orders', 'BASE TABLE'), ('report', 'VIEW')]:
            cursor = Mock()
            cursor.fetchone.side_effect = [('zcommerce',), row]
            with self.assertRaisesRegex(ValueError, 'EMPTY'):
                require_empty(cursor, 'zcommerce')
            self.assertEqual([call.args[0] for call in cursor.execute.call_args_list], ['SELECT DATABASE()', 'SHOW FULL TABLES'])

    def test_empty_named_schema_only(self):
        cursor = Mock()
        cursor.fetchone.side_effect = [('other',), ('zcommerce',), None]
        with self.assertRaisesRegex(ValueError, 'Unexpected destination'):
            require_empty(cursor, 'zcommerce')
        require_empty(cursor, 'zcommerce')

    def test_only_create_each_archived_table_never_reuse_existing_data(self):
        self.assertEqual(create_tables('CREATE TABLE IF NOT EXISTS items (id INT);', ['items']),
                         ['CREATE TABLE `items` (id INT)'])
        for sql in ['USE other', 'CREATE TABLE other.items (id INT)', 'CREATE TABLE surprise (id INT)', '']:
            with self.subTest(sql=sql), self.assertRaises(ValueError):
                create_tables(sql, ['items'])

    def test_archive_plan_rejects_an_empty_or_duplicate_manifest(self):
        with self.assertRaises(ValueError):
            create_tables('', [])
        with self.assertRaises(ValueError):
            create_tables('CREATE TABLE items (id INT);', ['items', 'items'])

    def test_notification_quarantine_is_backward_compatible_and_never_promotes_previews(self):
        for tables in [[], ['commerce_deliveries']]:
            cursor = Mock()
            quarantine(cursor, tables)
            statements = [c.args[0] for c in cursor.execute.call_args_list]
            self.assertTrue(any('UPDATE mail_outbox' in s for s in statements))
            notifications = [s for s in statements if 'commerce_deliveries' in s]
            self.assertEqual(notifications, ["UPDATE commerce_deliveries SET state_name='Skipped' WHERE state_name IN ('Pending','Sending')"] if tables else [])

    def test_marketplace_archive_schema_and_foreign_key_order(self):
        base = Path(__file__).resolve().parents[1] / 'backend/src/main'
        schema = (base / 'resources/schema.sql').read_text()
        writer = next((base / 'java').rglob('SnapshotWriter.java')).read_text()
        names = re.findall(r'"([a-z_]+)"', writer.split('TABLES = List.of(',1)[1].split(');',1)[0])
        plan = create_tables(schema, names)
        self.assertEqual(len(plan), len(set(names)))
        self.assertTrue({'buyer_accounts','buyer_orders','buyer_threads','order_notice_contacts','staff_role_policies','commerce_deliveries'} <= set(names))
        for stmt in plan:
            name = re.search(r'CREATE TABLE `([^`]+)`', stmt)[1]
            for parent in re.findall(r'REFERENCES\s+([a-z_]+)', stmt, re.I):
                self.assertLess(names.index(parent), names.index(name))
