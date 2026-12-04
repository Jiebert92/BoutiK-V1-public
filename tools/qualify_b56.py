from pathlib import Path
import unittest,json,sys,time,hashlib,shutil,os,importlib.util,xml.etree.ElementTree as ET
ROOT=Path(__file__).resolve().parents[1];sys.path.insert(0,str(ROOT));sys.path.insert(0,str(ROOT/'tools'))
from check_c6_delimiters import check
class EvidenceResult(unittest.TextTestResult):
 def __init__(self,*a,**k):super().__init__(*a,**k);self.passed=[]
 def addSuccess(self,test):super().addSuccess(test);self.passed.append(test.id())
def main():
 out=ROOT/'evidence/AUDIT-B56';out.mkdir(parents=True,exist_ok=True)
 source={str(p.relative_to(ROOT)):hashlib.sha256(p.read_bytes()).hexdigest() for p in sorted((ROOT/'android-client').rglob('*')) if p.is_file() and p.suffix in {'.kt','.java','.xml','.kts','.sql','.json','.properties'} and 'build' not in p.parts}
 (out/'source-manifest.json').write_text(json.dumps(source,indent=2))
 lexical={};xml={}
 for p in sorted((ROOT/'android-client').rglob('*.kt')):
  try:check(p.read_text());lexical[str(p.relative_to(ROOT))]='PASS_LEXICAL_ONLY'
  except Exception as e:lexical[str(p.relative_to(ROOT))]=str(e)
 for p in sorted((ROOT/'android-client/app/src').rglob('*.xml')):
  try:ET.parse(p);xml[str(p.relative_to(ROOT))]='PASS_XML_ONLY'
  except Exception as e:xml[str(p.relative_to(ROOT))]=str(e)
 (out/'lexical.json').write_text(json.dumps(lexical,indent=2));(out/'xml.json').write_text(json.dumps(xml,indent=2))
 start=time.monotonic()
 with (out/'full_final.log').open('w') as log:
  old=sys.stdout;sys.stdout=log
  try:r=unittest.TextTestRunner(stream=log,verbosity=2,resultclass=EvidenceResult).run(unittest.defaultTestLoader.discover(str(ROOT/'tools'),pattern='test_*.py'))
  finally:sys.stdout=old
 result={'tests_run':r.testsRun,'passed':len(r.passed),'failures':len(r.failures),'errors':len(r.errors),'skipped':len(r.skipped),'duration_seconds':round(time.monotonic()-start,3),'passed_tests':r.passed,'skipped_tests':[{'test':t.id(),'reason':reason} for t,reason in r.skipped],'failed_tests':[{'test':t.id(),'trace':trace} for t,trace in r.failures+r.errors]}
 (out/'unit-results.json').write_text(json.dumps(result,indent=2))
 gates={'source_tests':'PASS' if r.wasSuccessful() else 'FAIL','lexical':'PASS' if all(v=='PASS_LEXICAL_ONLY' for v in lexical.values()) else 'FAIL','xml':'PASS' if all(v=='PASS_XML_ONLY' for v in xml.values()) else 'FAIL','kotlin_ast':'NOT_RUN' if importlib.util.find_spec('tree_sitter') else 'BLOCKED_ENV_TREE_SITTER_MISSING','android_build':'NOT_RUN','android_lint':'NOT_RUN','android_instrumentation':'NOT_RUN','device_visual_accessibility_performance':'NOT_RUN','environment':{n:shutil.which(n) for n in ['java','javac','gradle','kotlinc','adb']},'release_status':'NOT_CERTIFIED_ANDROID','note':'Unit tests, lexical balance and XML validity are not Android compilation or device certification.'}
 (out/'qualification.json').write_text(json.dumps(gates,indent=2));print(json.dumps({k:v for k,v in result.items() if not isinstance(v,list)}));print(json.dumps(gates))
 return 0 if r.wasSuccessful() and gates['lexical']=='PASS' and gates['xml']=='PASS' else 1
if __name__=='__main__':sys.exit(main())
