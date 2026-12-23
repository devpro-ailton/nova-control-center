#!/usr/bin/python3
"""Root-owned broker: exactly two targets and three actions, no shell or user-defined commands."""
import json
import os
import re
import stat
import subprocess
import tempfile
import time
import uuid
from pathlib import Path

BASE = Path('/var/lib/nova-control-center-ops')
QUEUE = BASE / 'queue'
PRIVATE = BASE / 'private'
RESULTS = BASE / 'results'
STATUS = RESULTS / 'status.json'
TARGETS = ('nova-webui', 'nova-searxng')
ACTIONS = {'START', 'STOP', 'RESTART'}
UID = 10001
MAX_BYTES = 4096
TTL = 90
COOLDOWN = 120
ENV = {'PATH':'/usr/bin:/bin','LANG':'C.UTF-8'}
ID_RE = re.compile(r'[0-9a-f]{64}')
USER_RE = re.compile(r'[a-z0-9][a-z0-9_.-]{2,31}')

def docker(*args, timeout=10):
    return subprocess.run(['/usr/bin/docker', *args], timeout=timeout, check=True,
                          stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
                          text=True, env=ENV).stdout.strip()

def inspect(target):
    assert target in TARGETS
    try:
        data = docker('inspect','--type','container','--format','{{.Id}} {{.Name}} {{.State.Status}}',target).split()
        if len(data) != 3 or not ID_RE.fullmatch(data[0]) or data[1] != '/'+target:
            return None,'UNKNOWN'
        state = data[2].upper()
        return data[0], state if state in {'RUNNING','EXITED','CREATED','PAUSED','RESTARTING','DEAD','REMOVING'} else 'UNKNOWN'
    except (OSError, subprocess.SubprocessError):
        return None,'UNKNOWN'

def checked_request(obj, target, now, enforce_age=True):
    if not isinstance(obj,dict) or set(obj)!={'id','target','action','actor','createdAt'}:
        raise ValueError('schema')
    if not isinstance(obj['id'],str) or str(uuid.UUID(obj['id']))!=obj['id']:
        raise ValueError('id')
    if obj['target']!=target or target not in TARGETS or obj['action'] not in ACTIONS:
        raise ValueError('allowlist')
    if not isinstance(obj['actor'],str) or not USER_RE.fullmatch(obj['actor']):
        raise ValueError('actor')
    if type(obj['createdAt']) is not int or not 0 < obj['createdAt'] <= now+5 or (enforce_age and now-obj['createdAt']>TTL):
        raise ValueError('expired')
    return obj

def read_claimed(path):
    fd=os.open(path,os.O_RDONLY|os.O_NOFOLLOW|os.O_NONBLOCK)
    with os.fdopen(fd,'rb') as f:
        s=os.fstat(f.fileno())
        if not stat.S_ISREG(s.st_mode) or s.st_uid!=UID or s.st_nlink!=1 or s.st_size>MAX_BYTES:
            raise ValueError('file')
        data=f.read(MAX_BYTES+1)
        if len(data)>MAX_BYTES:raise ValueError('size')
    return json.loads(data)

def write_status(history, services):
    value={'schemaVersion':1,'updatedAt':int(time.time()),'services':services,'history':history[-100:]}
    fd,tmp=tempfile.mkstemp(prefix='.status-',dir=RESULTS)
    try:
        with os.fdopen(fd,'w',encoding='utf-8') as f:
            os.fchown(f.fileno(),0,UID);os.fchmod(f.fileno(),0o640)
            json.dump(value,f,ensure_ascii=False,separators=(',',':'));f.flush();os.fsync(f.fileno())
        os.replace(tmp,STATUS)
        # Persist the pre-action RUNNING marker prior to Docker invocation.
        dirfd=os.open(RESULTS,os.O_DIRECTORY)
        try:os.fsync(dirfd)
        finally:os.close(dirfd)
    finally:
        if os.path.exists(tmp):os.unlink(tmp)

def load_history():
    if not STATUS.exists():return []
    with STATUS.open(encoding='utf-8') as f:
        data=json.load(f)
    if data.get('schemaVersion')!=1 or not isinstance(data.get('history'),list) or len(data['history'])>100:
        raise ValueError('status')
    history=data['history']
    for event in history:
        if event['outcome']=='RUNNING':
            event['outcome']='UNKNOWN';event['finishedAt']=int(time.time())
            event['message']='Executor interrompido; confira o estado do serviço. Não repetido automaticamente.'
    return history

def decide(action, state):
    if action=='START' and state in {'EXITED','CREATED'}:return True
    if action in {'STOP','RESTART'} and state=='RUNNING':return True
    return False

def execute(job, cid, state):
    # The checked full immutable container ID, never a supplied argument or shell.
    if not cid or not ID_RE.fullmatch(cid) or not decide(job['action'],state):
        return 'REJECTED','Estado incompatível ou container não encontrado.'
    try:
        action=job['action']
        args={'START':['start'], 'STOP':['stop','--time','10'], 'RESTART':['restart','--time','10']}[action]
        docker(*args,cid,timeout=35)
        actual_id,actual=inspect(job['target'])
        expected={'START':'RUNNING','STOP':'EXITED','RESTART':'RUNNING'}[action]
        if actual_id!=cid or actual!=expected:
            return 'UNKNOWN','Comando retornou; estado final não confirmado. Confira o serviço.'
        return 'SUCCESS','Docker confirmou o comando e o estado esperado; saúde da aplicação não garantida.'
    except (OSError, subprocess.SubprocessError):
        return 'UNKNOWN','Comando não confirmado; verifique o estado. Não repetido automaticamente.'

def run():
    history=load_history()
    # On interrupted prior run, never replay a previously claimed request.
    for target in TARGETS:
        path=PRIVATE/(target+'.json')
        if path.is_symlink() or path.is_file():path.unlink()
    services=[{'target':t,'state':inspect(t)[1]} for t in TARGETS]
    write_status(history,services)
    # At most one fixed slot per timer invocation.
    for target in TARGETS:
        queued=QUEUE/(target+'.json'); claimed=PRIVATE/(target+'.json')
        try:
            st=queued.lstat()
            if not stat.S_ISREG(st.st_mode):
                if stat.S_ISLNK(st.st_mode):queued.unlink()
                continue
            os.replace(queued,claimed)
        except FileNotFoundError:continue
        except OSError:continue
        try:
            job=checked_request(read_claimed(claimed),target,int(time.time()),enforce_age=False)
        except (ValueError,TypeError,OSError,KeyError):
            print('NCC OPS: solicitação inválida descartada.',flush=True)
            # Never follow links or traverse directories supplied by an untrusted client.
            try:claimed.unlink()
            except OSError:pass
            continue
        try:
            if any(e['id']==job['id'] for e in history):continue
            now=int(time.time())
            previous=[e for e in history if e['target']==target and e['startedAt'] is not None]
            cid,state=inspect(target)
            event={**job,'startedAt':None,'finishedAt':now,'outcome':'REJECTED','message':''}
            if now-job['createdAt']>TTL:
                event['message']='Solicitação expirada; não executada.'
            elif previous and now-max(e['startedAt'] for e in previous)<COOLDOWN:
                event['message']='Intervalo mínimo de 120 segundos entre comandos deste serviço.'
            elif cid is None or not decide(job['action'],state):
                event['message']='Estado incompatível ou container indisponível.'
            else:
                # Persist before actually calling Docker; unknown on interruption, never automatic retry.
                event.update(startedAt=now,finishedAt=None,outcome='RUNNING',message='Comando em execução.')
                history.append(event)
                write_status(history,services)
                outcome,message=execute(job,cid,state)
                event.update(outcome=outcome,message=message,finishedAt=int(time.time()))
                print('NCC OPS:',job['id'],target,job['action'],outcome,flush=True)
                services=[{'target':t,'state':inspect(t)[1]} for t in TARGETS]
                write_status(history,services)
                break
            history.append(event)
            write_status(history,services)
        finally:
            try:claimed.unlink()
            except OSError:pass
    # Idle heartbeat independent of command outcomes.

if __name__=='__main__':
    run()
