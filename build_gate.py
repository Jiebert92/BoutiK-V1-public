"""Honest Android build gate: static/Python tests are never Android proof."""
from pathlib import Path
import argparse,shutil,os,subprocess,json,hashlib,datetime
root=Path(__file__).resolve().parent
parser=argparse.ArgumentParser();parser.add_argument('--run',action='store_true');args=parser.parse_args()
java=shutil.which('java');gradle=shutil.which('gradle')
sdk=next((Path(s) for s in [os.environ.get('ANDROID_HOME',''),os.environ.get('ANDROID_SDK_ROOT',''),str(Path.home()/'Android/Sdk'),'/opt/android-sdk'] if s and (Path(s)/'platforms/android-36/android.jar').is_file()),None)
report={'checkpoint':'CP-CONST03','checked_at':datetime.datetime.now(datetime.timezone.utc).isoformat(),'android_compiled':False,'apk_generated':False,'native_tests_executed':False,'build_attempted':False,'blockers':[]}
if not java:report['blockers'].append('JAVA_NOT_FOUND')
if not gradle:report['blockers'].append('GRADLE_EXECUTABLE_NOT_FOUND_WRAPPER_JAR_NOT_BUNDLED')
if not sdk:report['blockers'].append('ANDROID_SDK_PLATFORM_36_NOT_FOUND')
if args.run and not report['blockers']:
 env=os.environ.copy();env['ANDROID_HOME']=str(sdk)
 report['build_attempted']=True
 try:
  result=subprocess.run([gradle,'--no-daemon','--console=plain','--rerun-tasks',':app:assembleDebug',':app:testDebugUnitTest',':app:assembleDebugAndroidTest'],cwd=root/'android-client',env=env,capture_output=True,text=True,timeout=900)
  (root/'android-build.log').write_text(result.stdout+result.stderr,encoding='utf-8');report['exit_code']=result.returncode
  apk=root/'android-client/app/build/outputs/apk/debug/app-debug.apk'
  report['android_compiled']=result.returncode==0
  report['apk_generated']=result.returncode==0 and apk.is_file()
  if report['apk_generated']:report['apk_sha256']=hashlib.sha256(apk.read_bytes()).hexdigest()
 except subprocess.TimeoutExpired as e:
  report['blockers'].append('BUILD_TIMEOUT');(root/'android-build.log').write_text(str(e),encoding='utf-8')
report['status']='BUILD_SUCCEEDED_DEVICE_TESTS_STILL_REQUIRED' if report['apk_generated'] else ('BLOCKED_BEFORE_COMPILATION' if report['blockers'] and not report['build_attempted'] else 'NOT_VALIDATED')
(root/'BUILD_STATUS_CP-CONST03.json').write_text(json.dumps(report,indent=2,ensure_ascii=False),encoding='utf-8');print(json.dumps(report,ensure_ascii=False))
raise SystemExit(0 if report['apk_generated'] else 2)
