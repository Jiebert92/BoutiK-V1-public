from pathlib import Path
import unittest,tempfile,subprocess
ROOT=Path(__file__).resolve().parents[1];K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class SectorPolicyTests(unittest.TestCase):
 def test_actual_production_java_rules(self):
  with tempfile.TemporaryDirectory() as tmp:
   p=subprocess.run(['javac','--release','17','-d',tmp,str(K/'SectorPolicy.java'),str(ROOT/'tests-jvm/SectorPolicyChecks.java')],capture_output=True,text=True,timeout=45)
   self.assertEqual(0,p.returncode,p.stderr)
   p=subprocess.run(['java','-cp',tmp,'SectorPolicyChecks'],capture_output=True,text=True,timeout=30)
   self.assertEqual(0,p.returncode,p.stdout+p.stderr);self.assertIn('TOTAL 36',p.stdout)
if __name__=='__main__':unittest.main()
