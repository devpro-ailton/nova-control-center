#!/usr/bin/python3
"""Fixed read-only SQL, executed on host; never logs data or credentials."""
import json
import os
from pathlib import Path
import subprocess
import tempfile
import sys
from datetime import datetime, timezone

MAX_BYTES = 2 * 1024 * 1024
ROOT = Path('/var/lib/nova-control-center-nova-ro')
SQL = Path('/usr/local/libexec/nova-control-center-nova-overview.sql')
COMMAND = ['/usr/bin/docker', 'exec', '-i', 'nova-postgres', 'sh', '-c',
           'exec psql -XAtq -U "${POSTGRES_USER:-postgres}" -d nova -v ON_ERROR_STOP=1 -P pager=off']
TOP = {'schemaVersion','collectedAt','localDay','monthStart','summary','users','plans','channels','models'}
SUMMARY = {'userCount','planCount','activePlanCount','monthRecords','monthRequests','monthSuccessRecords','todayRequests','betaAcceptedToday','inputTokens','outputTokens','completeTokenRecords'}
USER = {'reference','displayName','status','subscriptionStatus','planCode','planActive','dailyLimit','monthlyLimit','todayRequests','betaAcceptedToday','monthRequests','monthRecords','inputTokens','outputTokens'}
PLAN = {'code','name','active','price','currency','dailyLimit','monthlyLimit','storageMb','permissions','permissionCount'}

def validate(raw):
    if len(raw) > MAX_BYTES:
        raise ValueError('limit')
    obj = json.loads(raw)
    if set(obj) != TOP or obj['schemaVersion'] != 1 or set(obj['summary']) != SUMMARY:
        raise ValueError('schema')
    age = (datetime.now(timezone.utc)-datetime.fromisoformat(obj['collectedAt'])).total_seconds()
    if not -10 <= age <= 60:
        raise ValueError('timestamp')
    for key, limit, fields in [('users',500,USER),('plans',100,PLAN),('channels',20,{'label','records'}),('models',20,{'label','records'})]:
        rows = obj[key]
        if not isinstance(rows,list) or len(rows)>limit or any(not isinstance(x,dict) or set(x)!=fields for x in rows):
            raise ValueError('schema')
    for plan in obj['plans']:
        perms = plan['permissions']
        if not isinstance(perms,list) or len(perms)>100 or any(set(x)!={'code','allowed'} for x in perms):
            raise ValueError('schema')
    return obj

def collect():
    result = subprocess.run(COMMAND,input=SQL.read_bytes(),stdout=subprocess.PIPE,stderr=subprocess.DEVNULL,
                            check=True,timeout=20,env={'PATH':'/usr/bin:/bin','LANG':'C.UTF-8'})
    validate(result.stdout)
    fd, temporary = tempfile.mkstemp(prefix='.snapshot-',dir=ROOT)
    try:
        with os.fdopen(fd,'wb') as f:
            os.fchown(f.fileno(),0,10001)
            os.fchmod(f.fileno(),0o640)
            f.write(result.stdout)
            f.flush()
            os.fsync(f.fileno())
        os.replace(temporary,ROOT/'overview.json')
    finally:
        if os.path.exists(temporary):
            os.unlink(temporary)
if __name__ == '__main__':
    try:
        collect()
        print('NOVA: snapshot somente leitura atualizado.')
    except Exception:
        print('NOVA: coleta indisponível; última amostra válida preservada.',file=sys.stderr)
        sys.exit(1)
