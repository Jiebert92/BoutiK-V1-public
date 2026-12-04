from pathlib import Path
import unittest,sys,json,io
ROOT=Path(__file__).resolve().parents[1]
def flatten(suite):
 for item in suite:
  if isinstance(item,unittest.TestSuite):yield from flatten(item)
  else:yield item
def run_chunk(size=45):
 ledger=ROOT/'verification/bloc7_segmented_passes.json';done=json.loads(ledger.read_text());alltests=list(flatten(unittest.defaultTestLoader.discover(str(ROOT/'tools'),pattern='test_*.py')))
 selected=[test for test in alltests if test.id() not in set(done)][:size];ids=[t.id() for t in selected]
 output=io.StringIO();result=unittest.TextTestRunner(stream=output,verbosity=2).run(unittest.TestSuite(selected));text=output.getvalue()
 (ROOT/f'verification/bloc7_segment_{len(done):03d}.txt').write_text(text)
 failed={t.id() for t,_ in result.failures+result.errors};skipped={t.id() for t,_ in result.skipped};done.extend(i for i in ids if i not in failed and i not in skipped);ledger.write_text(json.dumps(done,indent=2))
 print({'executed':result.testsRun,'failures':len(result.failures),'errors':len(result.errors),'passed_total':len(set(done)),'suite_total':len(alltests),'remaining':len([t for t in alltests if t.id() not in set(done)])})
 print(text[-2000:] if not result.wasSuccessful() else text[-150:])
if __name__=='__main__':run_chunk()
