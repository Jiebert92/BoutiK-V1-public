from pathlib import Path
import unittest,subprocess,tempfile
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class CostEngineTests(unittest.TestCase):
 def test_actual_production_engine_on_jvm(self):
  with tempfile.TemporaryDirectory() as tmp:
   build=subprocess.run(['javac','--release','17','-d',tmp,str(K/'CostEngine.java'),str(ROOT/'tests-jvm/CostEngineChecks.java')],capture_output=True,text=True,timeout=30)
   self.assertEqual(0,build.returncode,build.stderr)
   run=subprocess.run(['java','-cp',tmp,'CostEngineChecks'],capture_output=True,text=True,timeout=45)
   self.assertEqual(0,run.returncode,run.stdout+'\n'+run.stderr)
   self.assertIn('TOTAL 52',run.stdout)
if __name__=='__main__':unittest.main()
