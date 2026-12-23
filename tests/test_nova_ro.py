import importlib.util
import unittest
import pathlib
import json
from datetime import datetime, timezone, timedelta

BASE=pathlib.Path(__file__).resolve().parents[1]
spec=importlib.util.spec_from_file_location('nova_ro',BASE/'collector/nova_ro.py')
ro=importlib.util.module_from_spec(spec)
spec.loader.exec_module(ro)

class NovaReadOnlyTest(unittest.TestCase):
    def sample(self):
        now=datetime.now(timezone.utc)
        return dict(schemaVersion=1,collectedAt=now.isoformat(),localDay='2026-12-22',monthStart='2026-12-01',
                    summary={key:0 for key in ro.SUMMARY},users=[],plans=[],channels=[],models=[])
    def test_empty_snapshot(self):
        self.assertEqual(ro.validate(json.dumps(self.sample()).encode())['schemaVersion'],1)
    def test_extra_keys_rejected(self):
        s=self.sample();s['users']=[dict.fromkeys(ro.USER) | {'email':'fixture'}]
        with self.assertRaises(ValueError):ro.validate(json.dumps(s).encode())
    def test_stale_rejected(self):
        s=self.sample();s['collectedAt']=(datetime.now(timezone.utc)-timedelta(minutes=10)).isoformat()
        with self.assertRaises(ValueError):ro.validate(json.dumps(s).encode())
    def test_query_is_fixed_read_only(self):
        sql=(BASE/'collector/nova-overview.sql').read_text().lower()
        self.assertTrue(sql.startswith('begin read only;'))
        self.assertTrue(sql.rstrip().endswith('commit;'))
        for sensitive in ['nova_auth.api_keys','nova_auth.sessions','nova_auth.identities','nova_auth.audit_logs','nova_auth.data_namespaces','key_hash','token_hash','u.email']:
            self.assertNotIn(sensitive,sql)
        self.assertIn('nova-postgres',ro.COMMAND)
