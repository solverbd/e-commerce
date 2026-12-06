import unittest
from unittest.mock import Mock
from scripts.restore import create_tables, require_empty, validate_target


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
