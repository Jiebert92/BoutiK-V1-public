from pathlib import Path
import unittest,subprocess,tempfile
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class CatalogPolicyTests(unittest.TestCase):
 def test_actual_production_policy_on_jvm(self):
  with tempfile.TemporaryDirectory() as tmp:
   build=subprocess.run(['javac','--release','17','-d',tmp,str(K/'CatalogPolicy.java'),str(ROOT/'tests-jvm/CatalogPolicyChecks.java')],capture_output=True,text=True,timeout=30)
   self.assertEqual(0,build.returncode,build.stderr)
   run=subprocess.run(['java','-cp',tmp,'CatalogPolicyChecks'],capture_output=True,text=True,timeout=30)
   self.assertEqual(0,run.returncode,run.stdout+'\n'+run.stderr)
   self.assertIn('TOTAL 35',run.stdout)
if __name__=='__main__':unittest.main()
