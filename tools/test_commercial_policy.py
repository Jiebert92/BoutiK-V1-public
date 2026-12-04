from pathlib import Path
import unittest,subprocess,tempfile
ROOT=Path(__file__).resolve().parents[1];K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class CommercialPolicyTests(unittest.TestCase):
 def test_production_java_commercial_arithmetic(self):
  with tempfile.TemporaryDirectory() as tmp:
   build=subprocess.run(['javac','--release','17','-d',tmp,str(K/'CostEngine.java'),str(K/'CommercialPolicy.java'),str(ROOT/'tests-jvm/CommercialPolicyChecks.java')],capture_output=True,text=True,timeout=45)
   self.assertEqual(0,build.returncode,build.stderr)
   run=subprocess.run(['java','-cp',tmp,'CommercialPolicyChecks'],capture_output=True,text=True,timeout=30)
   self.assertEqual(0,run.returncode,run.stdout+run.stderr);self.assertIn('TOTAL 27',run.stdout)
if __name__=='__main__':unittest.main()
