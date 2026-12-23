import importlib.util
import json
import os
from pathlib import Path
import subprocess
import tempfile
import time
import unittest
from unittest.mock import patch
import uuid

spec=importlib.util.spec_from_file_location('nova_ops',Path(__file__).resolve().parents[1]/'collector/nova_ops.py')
ops=importlib.util.module_from_spec(spec);spec.loader.exec_module(ops)
CID='a'*64

class OperationTests(unittest.TestCase):
    def job(self, **kwargs):
        return dict(id=str(uuid.uuid4()),target='nova-webui',action='RESTART',actor='admin',createdAt=int(time.time()))|kwargs
    def test_only_allowed_targets_actions_and_fresh_jobs(self):
        self.assertEqual(ops.checked_request(self.job(),'nova-webui',int(time.time()))['target'],'nova-webui')
        for fields in [{'target':'nova-postgres'},{'target':'nova-webui;id'},{'action':'EXEC'},{'action':'--privileged'},{'actor':'bad;user'},{'createdAt':int(time.time())-91},{'extra':'oops'}]:
            with self.assertRaises((ValueError,TypeError)):
                ops.checked_request(self.job(**fields),'nova-webui',int(time.time()))
    def test_state_checks(self):
        self.assertTrue(ops.decide('START','EXITED'))
        self.assertFalse(ops.decide('START','RUNNING'))
        self.assertTrue(ops.decide('STOP','RUNNING'))
        self.assertFalse(ops.decide('RESTART','EXITED'))
        self.assertFalse(ops.decide('STOP','UNKNOWN'))
    def test_exact_name_id(self):
        with patch.object(ops,'docker',return_value=CID+' /nova-postgres running'):
            self.assertEqual(ops.inspect('nova-webui'),(None,'UNKNOWN'))
        with patch.object(ops,'docker',return_value=CID+' /nova-webui running'):
            self.assertEqual(ops.inspect('nova-webui'),(CID,'RUNNING'))
    def test_fixed_command_and_post_state(self):
        with patch.object(ops,'docker') as call,patch.object(ops,'inspect',return_value=(CID,'RUNNING')):
            self.assertEqual(ops.execute(self.job(),CID,'RUNNING')[0],'SUCCESS')
            call.assert_called_once_with('restart','--time','10',CID,timeout=35)
        with patch.object(ops,'docker') as call:
            self.assertEqual(ops.execute(self.job(),'--evil','RUNNING')[0],'REJECTED')
            call.assert_not_called()
    def test_timeout_is_unknown_no_retry(self):
        with patch.object(ops,'docker',side_effect=subprocess.TimeoutExpired('docker',35)) as call:
            self.assertEqual(ops.execute(self.job(),CID,'RUNNING')[0],'UNKNOWN')
            self.assertEqual(call.call_count,1)
    def test_symlink_and_nonregular_rejection(self):
        with tempfile.TemporaryDirectory() as d:
            root=Path(d);f=root/'job.json';link=root/'link';fifo=root/'fifo'
            f.write_text(json.dumps(self.job()));link.symlink_to(f);os.mkfifo(fifo)
            with patch.object(ops,'UID',os.getuid()):
                self.assertEqual(ops.read_claimed(f)['target'],'nova-webui')
                with self.assertRaises(OSError):ops.read_claimed(link)
                with self.assertRaises(ValueError):ops.read_claimed(fifo)
    def test_real_queue_model_no_docker_and_cooldown(self):
        with tempfile.TemporaryDirectory() as work:
            root=Path(work);q=root/'queue';p=root/'private';r=root/'results'
            for d in [q,p,r]:d.mkdir()
            st=r/'status.json'
            with patch.multiple(ops,QUEUE=q,PRIVATE=p,RESULTS=r,STATUS=st,UID=os.getuid()),patch.object(ops.os,'fchown'),patch.object(ops,'inspect',return_value=(CID,'RUNNING')),patch.object(ops,'execute',return_value=('SUCCESS','fixture')) as execute:
                job=self.job()
                (q/'nova-webui.json').write_text(json.dumps(job))
                ops.run()
                execute.assert_called_once()
                self.assertEqual(json.loads(st.read_text())['history'][-1]['outcome'],'SUCCESS')
                (q/'nova-webui.json').write_text(json.dumps(self.job()))
                ops.run()
                self.assertEqual(execute.call_count,1)
                self.assertEqual(json.loads(st.read_text())['history'][-1]['outcome'],'REJECTED')
                (q/'nova-webui.json').write_text(json.dumps(job))
                ops.run()
                self.assertEqual(execute.call_count,1)
                data=json.loads(st.read_text());data['history'][0]['outcome']='RUNNING'
                st.write_text(json.dumps(data))
                (p/'nova-webui.json').write_text(json.dumps(job))
                ops.run()
                self.assertEqual(execute.call_count,1)
                self.assertEqual(json.loads(st.read_text())['history'][0]['outcome'],'UNKNOWN')
                self.assertFalse((p/'nova-webui.json').exists())
                (q/'nova-webui.json').write_text(json.dumps(self.job(createdAt=int(time.time())-100)))
                ops.run()
                self.assertEqual(execute.call_count,1)
                self.assertEqual(json.loads(st.read_text())['history'][-1]['message'],'Solicitação expirada; não executada.')
