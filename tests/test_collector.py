import importlib.util
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
from datetime import datetime

MODULE_PATH=Path(__file__).resolve().parents[1]/"collector"/"collector.py"
spec=importlib.util.spec_from_file_location("ncc_collector",MODULE_PATH)
collector=importlib.util.module_from_spec(spec)
spec.loader.exec_module(collector)

class CollectorTests(unittest.TestCase):
    def test_demo_contract(self):
        data=collector.demo()
        self.assertEqual(data["schemaVersion"],1)
        self.assertEqual(data["mode"],"DEMO")
        self.assertEqual(len(data["docker"]["services"]),7)
        self.assertEqual(data["ollama"]["loadedCount"],1)
        datetime.fromisoformat(data["collectedAt"].replace("Z","+00:00"))

    def test_docker_unavailable_not_fake(self):
        with patch.object(collector,"run",return_value=None):
            data=collector.docker_info()
        self.assertFalse(data["available"])
        self.assertTrue(all(x["status"]=="UNKNOWN" for x in data["services"]))

    def test_docker_filter_and_health(self):
        result="\n".join(json.dumps(x) for x in [
            {"Names":"nova-webui","State":"running","Status":"Up 2h (healthy)","Command":"sensitive-value"},
            {"Names":"nova-postgres","State":"exited","Status":"Exited"},
            {"Names":"private-container","State":"running","Status":"Up", "Command":"token"}])
        stats=json.dumps({"Name":"nova-webui","CPUPerc":"124.9%","MemPerc":"3%"})
        with patch.object(collector,"run",side_effect=[result,stats]) as call:
            data=collector.docker_info()
        services={x["name"]:x for x in data["services"]}
        self.assertEqual(services["nova-webui"]["health"],"healthy")
        self.assertEqual(services["nova-webui"]["cpuPercent"],124.9)
        self.assertEqual(services["nova-postgres"]["status"],"STOPPED")
        self.assertEqual(services["nova-n8n"]["status"],"NOT_FOUND")
        self.assertNotIn("private-container",services)
        self.assertNotIn("sensitive-value",json.dumps(data))
        self.assertEqual(call.call_args_list[1].args[0][-1],"nova-webui")

    def test_gpu_unavailable(self):
        with patch.object(collector,"run",return_value=None):
            self.assertEqual(collector.gpu_info(),{"available":False,"devices":[]})

    def test_gpu_multiple_and_missing_values(self):
        with patch.object(collector,"run",return_value="0, RTX 3060, 40, 3000, 12288, 60\n1, RTX 3060, N/A, 2000, 12288, 59\n"):
            data=collector.gpu_info()
        self.assertTrue(data["available"])
        self.assertEqual(len(data["devices"]),2)
        self.assertIsNone(data["devices"][1]["utilizationPercent"])

    def test_ollama_no_fake_counts(self):
        with patch.object(collector,"ollama_result",side_effect=[[{"name":"qwen3:8b"}],None]):
            data=collector.ollama_info()
        self.assertTrue(data["available"])
        self.assertEqual(data["installedCount"],1)
        self.assertIsNone(data["loadedCount"])

    def test_atomic_export(self):
        with tempfile.TemporaryDirectory() as tmp:
            path=Path(tmp)/"metrics.json"
            collector.atomic_write(path,collector.demo())
            data=json.loads(path.read_text())
            self.assertEqual(data["mode"],"DEMO")
            self.assertEqual(list(Path(tmp).iterdir()),[path])
            self.assertEqual(path.stat().st_mode & 0o777,0o644)

    def test_real_host_properties(self):
        data=collector.host_info()
        self.assertTrue(0 <= data["cpuPercent"] <= 100)
        self.assertGreater(data["memoryTotalBytes"],0)
        self.assertLessEqual(data["memoryUsedBytes"],data["memoryTotalBytes"])
        self.assertGreater(data["diskTotalBytes"],0)

if __name__=="__main__": unittest.main()
