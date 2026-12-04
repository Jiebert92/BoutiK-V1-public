#!/usr/bin/env python3
"""Native evidence gate. Python checks are not Android test results."""
import argparse,datetime,hashlib,json,os,pathlib,re,shutil,subprocess,sys,zipfile
import xml.etree.ElementTree as ET
ROOT=pathlib.Path(__file__).resolve().parents[1]
PROJECT=ROOT/'android-client'
def source_hash():
    h=hashlib.sha256()
    for p in sorted(PROJECT.rglob('*')):
        if p.is_file() and not any(x in {'build','.gradle','.idea'} for x in p.relative_to(PROJECT).parts) and p.name!='local.properties':
            h.update(p.relative_to(PROJECT).as_posix().encode());h.update(b'\0');h.update(p.read_bytes());h.update(b'\0')
    return h.hexdigest()
def xml_summary(pattern):
    files=sorted(PROJECT.glob(pattern));tests=failures=errors=skipped=0
    for p in files:
        cases=list(ET.parse(p).getroot().iter('testcase'));tests+=len(cases)
        failures+=sum(c.find('failure') is not None for c in cases)
        errors+=sum(c.find('error') is not None for c in cases)
        skipped+=sum(c.find('skipped') is not None for c in cases)
    return dict(files=len(files),tests=tests,failures=failures,errors=errors,skipped=skipped)
def main():
    parser=argparse.ArgumentParser();parser.add_argument('--phase',choices=['build','connected'],default='build')
    parser.add_argument('--gradle',default='gradle');parser.add_argument('--evidence',type=pathlib.Path,default=ROOT/'evidence/native')
    args=parser.parse_args();dest=args.evidence.resolve();dest.mkdir(parents=True,exist_ok=True)
    report={'phase':args.phase,'source_sha256':source_hash(),'timestamp_utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'status':'BLOCKED','commands':[],'reason':None}
    def save(): (dest/(args.phase+'.json')).write_text(json.dumps(report,indent=2,ensure_ascii=False)+'\n')
    def stop(reason,code=2):report['reason']=reason;save();print(reason);return code
    def run(command,label):
        try:
            p=subprocess.run(command,cwd=PROJECT,text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=1800)
            log=p.stdout;code=p.returncode
        except (OSError,subprocess.TimeoutExpired) as e:log=str(e);code=125
        (dest/(label+'.log')).write_text(log,encoding='utf-8');report['commands'].append({'argv':command,'exit_code':code,'log':label+'.log'});save()
        return code,log
    save();executable=shutil.which(args.gradle)
    if executable is None and pathlib.Path(args.gradle).is_file():executable=str(pathlib.Path(args.gradle).resolve())
    if executable is None:return stop('GRADLE_9_1_0_NOT_AVAILABLE')
    code,version=run([executable,'--version'],'gradle-version')
    if code or not re.search(r'^Gradle 9\.1\.0\s*$',version,re.M):return stop('EXACT_GRADLE_9_1_0_REQUIRED')
    sdk=os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT')
    if not sdk or not (pathlib.Path(sdk)/'platforms/android-36/android.jar').is_file():return stop('ANDROID_SDK_PLATFORM_36_REQUIRED')
    if args.phase=='build':tasks=['clean',':app:assembleDebug',':app:testDebugUnitTest',':app:lintDebug',':app:assembleDebugAndroidTest']
    else:
        prior=dest/'build.json'
        if not prior.is_file():return stop('BUILD_EVIDENCE_REQUIRED')
        try:build=json.loads(prior.read_text())
        except (ValueError,OSError):return stop('INVALID_BUILD_EVIDENCE')
        if build.get('status')!='PASS' or build.get('source_sha256')!=report['source_sha256']:return stop('PASSING_BUILD_FOR_SAME_SOURCES_REQUIRED')
        tasks=[':app:connectedDebugAndroidTest'];shutil.rmtree(PROJECT/'app/build/outputs/androidTest-results/connected',ignore_errors=True)
    code,_=run([executable,'--no-daemon','--console=plain','--stacktrace']+tasks,args.phase)
    if code:report['status']='FAIL';return stop('NATIVE_TASK_FAILED',1)
    try:
        summary=xml_summary('app/build/test-results/testDebugUnitTest/TEST-*.xml' if args.phase=='build' else 'app/build/outputs/androidTest-results/connected/**/TEST-*.xml');report['tests']=summary
        if summary['tests']==0 or summary['failures'] or summary['errors'] or summary['skipped']:raise ValueError('NATIVE_TESTS_MISSING_FAILED_OR_SKIPPED')
        if args.phase=='build':
            apk=PROJECT/'app/build/outputs/apk/debug/app-debug.apk'
            with zipfile.ZipFile(apk) as z:
                if 'AndroidManifest.xml' not in z.namelist() or 'classes.dex' not in z.namelist():raise ValueError('INVALID_APK_CONTENTS')
            report['apk']={'path':str(apk.relative_to(ROOT)),'sha256':hashlib.sha256(apk.read_bytes()).hexdigest(),'bytes':apk.stat().st_size}
            lint=PROJECT/'app/build/reports/lint-results-debug.xml'
            if not lint.is_file():raise ValueError('LINT_REPORT_MISSING')
            issues=ET.parse(lint).getroot().findall('issue');report['lint']={'errors':sum(i.get('severity') in {'Error','Fatal'} for i in issues),'warnings':sum(i.get('severity')=='Warning' for i in issues)}
            if report['lint']['errors']:raise ValueError('LINT_ERRORS')
        if source_hash()!=report['source_sha256']:raise ValueError('SOURCES_CHANGED_DURING_RUN')
        report['status']='PASS';report['reason']=None;save();print(json.dumps(report,ensure_ascii=False));return 0
    except (OSError,ValueError,ET.ParseError,zipfile.BadZipFile) as e:return stop(str(e),1)
if __name__=='__main__':sys.exit(main())
