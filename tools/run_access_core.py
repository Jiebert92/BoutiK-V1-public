"""Compile actual production Java security cores and run deterministic JVM checks."""
from pathlib import Path
import subprocess,tempfile,hashlib,re,json
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
EV=ROOT/'evidence/CP-BLOC02B';EV.mkdir(parents=True,exist_ok=True)
sources=[K/(n+'.java') for n in ['SessionLedger','AccessRequestGate','PasswordHasher','SessionTransactionBoundary']]+[ROOT/'tests-jvm/AccessCoreChecks.java']
with tempfile.TemporaryDirectory() as tmp:
 build=subprocess.run(['javac','--release','17','-d',tmp,*map(str,sources)],capture_output=True,text=True,timeout=60)
 (EV/'jvm-compile.log').write_text(build.stdout+build.stderr)
 if build.returncode:raise SystemExit(build.returncode)
 run=subprocess.run(['java','-cp',tmp,'AccessCoreChecks'],capture_output=True,text=True,timeout=60)
 (EV/'jvm-tests.log').write_text(run.stdout+run.stderr)
 assert run.returncode==0,run.stderr
 # Cross-check production Java PBKDF2 output against Python's independent crypto implementation.
 vector=re.search(r'^VECTOR (\w+)$',run.stdout,re.M).group(1)
 expected=hashlib.pbkdf2_hmac('sha256',b'test-only-passphrase',bytes(range(16)),600_000,32).hex()
 assert vector==expected,(vector,expected)
 total=int(re.search(r'^TOTAL (\d+)$',run.stdout,re.M).group(1))
 report={'production_java_compiled':True,'jvm_checks_passed':total,'independent_pbkdf2_vector_pass':True,'android_compiled':False,
 'source_sha256':{str(p.relative_to(ROOT)):hashlib.sha256(p.read_bytes()).hexdigest() for p in sources}}
 (EV/'jvm-verification.json').write_text(json.dumps(report,indent=2))
 print(f'{total} production JVM checks passed; independent PBKDF2 vector passed. Android NOT compiled.')
