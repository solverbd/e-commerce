"""Offline tests for the operator evidence reader; never call an external service."""
import importlib.util
from pathlib import Path
import unittest

spec = importlib.util.spec_from_file_location('checker', Path(__file__).resolve().parents[1] / 'scripts/staging-check.py')
checker = importlib.util.module_from_spec(spec)
spec.loader.exec_module(checker)
SINCE = checker.time_value('2026-10-01T00:00:00Z')
NOW = '2026-10-01T10:00:00Z'


class EvidenceTest(unittest.TestCase):
    def test_offline_redaction_and_origin_guard(self):
        env = {k: 'private-marker' for keys in checker.SERVICES.values() for k in keys}
        env.update(PUBLIC_URL='https://staging.example.test', SSLCOMMERZ_ENV='production',
                   ENABLE_LIVE_INTEGRATIONS='true', COURIER_ENV='sandbox')
        checks = checker.preflight(env)
        self.assertIn('BLOCKED', checks['payment'])
        self.assertIn('CONFIG_ONLY', checks['pathao'])
        self.assertIn('BLOCKED', checks['steadfast'])
        self.assertNotIn('private-marker', str(checks))
        for url in ['http://example.test', 'https://u:p@example.test', 'https://store.test/?secret', 'https://store.test/#token']:
            with self.assertRaises(ValueError):
                checker.origin(url)

    def test_payment_must_be_fresh_paid_and_sandbox(self):
        order = dict(id='order', createdAt=NOW, status='Placed', paymentMethod='Online',
                     paymentMode='sandbox', paymentStatus='Paid', subtotal=680, delivery=60, discount=80, total=660)
        def check(**changes):
            return checker.evidence('payment', 'order', SINCE, lambda _: {'demo': False, 'role': 'Manager', 'orders': [{**order, **changes}]})
        self.assertTrue(check())
        for changes in [dict(paymentMode='demo'), dict(paymentMode='live'), dict(paymentStatus='Pending'),
                        dict(createdAt='2026-09-30T00:00:00Z'), dict(total=740), dict(id='other')]:
            self.assertFalse(check(**changes))

    def test_manually_linked_reference_is_not_api_acceptance(self):
        ship = dict(provider='pathao', createdAt=NOW, modeName='sandbox', status='Booked',
                    referenceNo='test-only-ref', message='Reference returned by provider')
        order = dict(id='order', createdAt=NOW, status='Dispatched', shipment=ship)
        def check():
            return checker.evidence('pathao', 'order', SINCE, lambda _: {'demo': False, 'role': 'Manager', 'orders': [order]})
        self.assertTrue(check())
        ship['message'] = 'Linked by manager after reconciliation'
        self.assertFalse(check())

    def test_mail_needs_both_acceptances_and_unsubscribed_recipient(self):
        email = 'operator@example.test'
        deliveries = [dict(createdAt=NOW, email=email, campaign=c, stateName='Accepted') for c in ['Confirmation','test-campaign']]
        news = {'mode':'Live', 'deliveries':deliveries, 'subscribers':[dict(email=email,stateName='Unsubscribed')]}
        self.assertTrue(checker.evidence('mail', 'test-campaign', SINCE, lambda _:news,email))
        deliveries[1]['stateName'] = 'Simulated'
        self.assertFalse(checker.evidence('mail', 'test-campaign', SINCE, lambda _:news,email))

    def test_ai_fallback_never_counts(self):
        msg = dict(speaker='Market guide', createdAt=NOW, bodyText='AI is unavailable right now.')
        t = dict(id='thread', createdAt=NOW, messages=[msg])
        self.assertFalse(checker.evidence('ai', 'thread', SINCE, lambda _:t))
        msg.update(speaker='AI assistant',bodyText='A reply in the test thread')
        self.assertTrue(checker.evidence('ai', 'thread', SINCE, lambda _:t))


if __name__ == '__main__':
    unittest.main()
