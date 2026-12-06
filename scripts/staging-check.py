#!/usr/bin/env python3
"""No arguments: offline configuration preflight (never authenticates a provider).
With --case: inspect a specific operator-created staging transaction via the store's HTTPS API.
Never creates orders, starts payments, books parcels, sends email or prompts a model.
"""
import argparse
from datetime import datetime, timezone
import getpass
import hashlib
import json
import os
import re
import sys
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import build_opener, HTTPRedirectHandler, Request

SERVICES = {
    'payment': ('SSLCOMMERZ_STORE_ID', 'SSLCOMMERZ_PASSWORD'),
    'redx': ('REDX_TOKEN', 'COURIER_AREAS'),
    'pathao': ('PATHAO_CLIENT_ID', 'PATHAO_CLIENT_SECRET', 'PATHAO_USERNAME', 'PATHAO_PASSWORD', 'PATHAO_STORE_ID', 'COURIER_AREAS'),
    'steadfast': (),
    'mail': ('NEWSLETTER_API_KEY', 'NEWSLETTER_FROM', 'NEWSLETTER_TEST_RECIPIENT'),
    'ai': ('AI_CHAT_KEY', 'AI_CHAT_MODEL', 'AI_CHAT_URL'),
}


def origin(value):
    # No attached credentials, fragments, query, path or redirects with our bearer token.
    if not re.fullmatch(r'https://[A-Za-z0-9.-]+(?::[0-9]{1,5})?/?', value):
        raise ValueError('Use only your trusted HTTPS staging origin (no path or credentials).')
    return value.rstrip('/')


def time_value(value):
    dt = datetime.fromisoformat(value.replace('Z', '+00:00'))
    if dt.tzinfo is None:
        raise ValueError('Use a run-start timestamp with UTC offset.')
    return dt


def preflight(env):
    result = {}
    for case, keys in SERVICES.items():
        problems = [k + ' missing' for k in keys if not env.get(k, '').strip()]
        try:
            origin(env.get('PUBLIC_URL', ''))
        except ValueError:
            problems.append('PUBLIC_URL must be the staging HTTPS origin')
        if 'demo' in env.get('SPRING_PROFILES_ACTIVE', '').split(','):
            problems.append('demo profile')
        if case in ('payment', 'redx', 'pathao'):
            flag = 'SSLCOMMERZ_ENV' if case == 'payment' else 'COURIER_ENV'
            if env.get(flag) != 'sandbox':
                problems.append(flag + ' must explicitly be sandbox')
            if env.get('ENABLE_LIVE_INTEGRATIONS', '').lower() != 'true':
                problems.append('ENABLE_LIVE_INTEGRATIONS not true')
        if case == 'steadfast':
            problems = ['no approved non-dispatching sandbox route; production must not be used']
        if case == 'mail' and env.get('ENABLE_LIVE_MAIL', '').lower() != 'true':
            problems.append('ENABLE_LIVE_MAIL not true')
        if case == 'ai' and not env.get('AI_CHAT_URL', '').startswith('https://'):
            problems.append('AI endpoint must be trusted HTTPS')
        result[case] = 'BLOCKED: ' + '; '.join(problems) if problems else 'CONFIG_ONLY: not acceptance'
    return result


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def evidence(case, ref, since, api, recipient=None):
    def recent(row):
        return bool(row and row.get('createdAt') and time_value(row['createdAt']) >= since)

    if case in ('payment', 'redx', 'pathao'):
        ws = api('/staff/workspace?' + urlencode({'view': 'orders', 'q': ref}))
        if ws.get('demo') is not False or ws.get('role') != 'Manager':
            return False
        order = next((r for r in ws['orders'] if r['id'] == ref), {})
        if not recent(order) or order['status'] == 'Cancelled':
            return False
        if case == 'payment':
            return (order['paymentMethod'] == 'Online' and order['paymentMode'] == 'sandbox'
                    and order['paymentStatus'] == 'Paid' and order['total'] > 0
                    and order['total'] == order['subtotal'] + order['delivery'] - order['discount'])
        sh = order.get('shipment') or {}
        return (recent(sh) and sh['provider'] == case and sh['modeName'] == 'sandbox'
                and sh['status'] == 'Booked' and bool(sh['referenceNo'])
                and sh['message'] == 'Reference returned by provider')
    if case == 'mail':
        news = api('/staff/studio/news')
        deliveries = [r for r in news['deliveries'] if recent(r) and r['email'].lower() == recipient
                      and r['stateName'] == 'Accepted']
        return (news['mode'] == 'Live' and any(d['campaign'] == 'Confirmation' for d in deliveries)
                and any(d['campaign'] == ref for d in deliveries)
                and any(s['email'].lower() == recipient and s['stateName'] == 'Unsubscribed'
                        for s in news['subscribers']))
    if case == 'ai':
        thread = api('/desk/' + ref)
        return (thread['id'] == ref and recent(thread)
                and any(m['speaker'] == 'AI assistant' and m['bodyText'].strip()
                        and recent(m) for m in thread['messages']))
    return False


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--case', choices=SERVICES)
    parser.add_argument('--origin', default=os.getenv('STAGING_ORIGIN', ''), help='Trusted staging HTTPS origin')
    parser.add_argument('--ref', help='Test order ID, campaign ID, or handed-off conversation ID; NOT a token')
    parser.add_argument('--since', help='UTC time recorded BEFORE starting this test run, e.g. 2026-11-18T08:00:00Z')
    args = parser.parse_args()
    if not args.case:
        print('OFFLINE PREFLIGHT — exported variables on this machine only; no network requests.')
        checks = preflight(os.environ)
        for key, status in checks.items():
            print(key + ': ' + status)
        return 2 if any(s.startswith('BLOCKED') for s in checks.values()) else 0
    if args.case == 'steadfast':
        print('BLOCKED: no verified non-dispatching Steadfast sandbox endpoint. No request made.')
        return 2
    base = origin(args.origin)
    pattern = r'[a-fA-F0-9]{8}(?:-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}' if args.case in ('ai', 'mail') else r'(?:ZC|FP)-[0-9A-F]{12}'
    if not re.fullmatch(pattern, args.ref or '') or not args.since:
        raise ValueError('Supply the test record ID and the UTC start of this run.')
    since = time_value(args.since)
    if since > datetime.now(timezone.utc):
        raise ValueError('Run start is in the future.')
    http = build_opener(NoRedirect())
    token = ''

    def api(path, body=None):
        req = Request(base + '/api' + path, headers={'Content-Type': 'application/json'},
                      data=None if body is None else json.dumps(body).encode())
        if token:
            req.add_header('Authorization', 'Bearer ' + token)
        with http.open(req, timeout=15) as r:
            return json.load(r)

    if api('/store').get('demo') is not False:
        raise ValueError('Refusing a demo store.')
    token = os.getenv('STAGING_MANAGER_TOKEN', '')
    temporary = not token
    if temporary:
        token = api('/staff/login', {'password': getpass.getpass('Staging manager password for ' + base + ': ')})['token']
    try:
        mailbox = getpass.getpass('Operator-controlled test inbox: ').strip().lower() if args.case == 'mail' else None
        found = evidence(args.case, args.ref, since, api, mailbox)
    finally:
        if temporary:
            api('/staff/logout', {})
    # Only redacted correlation and verdict; never output the HTTP body, keys, session, PII or chat content.
    print(json.dumps({'checkedAt': datetime.now(timezone.utc).isoformat(), 'case': args.case,
                      'recordFingerprint': hashlib.sha256(args.ref.encode()).hexdigest()[:12],
                      'result': 'APP_EVIDENCE' if found else 'NOT_VERIFIED',
                      'signoff': 'Independent portal/inbox/provider log comparison still required.'}))
    return 0 if found else 1


if __name__ == '__main__':
    try:
        sys.exit(main())
    except HTTPError as err:
        sys.exit('NOT_VERIFIED: staging API returned HTTP ' + str(err.code) + ' (no redirect followed).')
    except (KeyError, TypeError, ValueError, OSError, URLError, EOFError):
        sys.exit('NOT_VERIFIED: check the trusted HTTPS origin, private login, test record ID and run time. No response body logged.')
