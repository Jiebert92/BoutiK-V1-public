from pathlib import Path
import unittest,subprocess,tempfile
ROOT=Path(__file__).resolve().parents[1];K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class StockPolicyTests(unittest.TestCase):
 def test_actual_production_policy_on_jvm(self):
  with tempfile.TemporaryDirectory() as tmp:
   build=subprocess.run(['javac','--release','17','-d',tmp,str(K/'StockPolicy.java'),str(ROOT/'tests-jvm/StockPolicyChecks.java')],capture_output=True,text=True,timeout=45)
   self.assertEqual(0,build.returncode,build.stderr)
   run=subprocess.run(['java','-cp',tmp,'StockPolicyChecks'],capture_output=True,text=True,timeout=20)
   self.assertEqual(0,run.returncode,run.stdout+run.stderr);self.assertIn('TOTAL 30',run.stdout)
if __name__=='__main__':unittest.main()
