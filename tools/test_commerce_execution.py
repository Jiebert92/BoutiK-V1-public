from pathlib import Path
import unittest,subprocess,tempfile
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class CommerceExecutionTests(unittest.TestCase):
 def test_actual_production_engine_compiles_and_runs(self):
  with tempfile.TemporaryDirectory() as tmp:
   build=subprocess.run(['javac','--release','17','-d',tmp,str(K/'CommerceCommandEngine.java'),str(ROOT/'tests-jvm/CommerceCoreChecks.java')],capture_output=True,text=True,timeout=30)
   self.assertEqual(0,build.returncode,build.stderr)
   run=subprocess.run(['java','-cp',tmp,'CommerceCoreChecks'],capture_output=True,text=True,timeout=30)
   self.assertEqual(0,run.returncode,run.stderr);self.assertIn('TOTAL 8',run.stdout)
 def test_activity_no_longer_owns_worker_or_snapshot(self):
  s=(K/'MainActivity.kt').read_text()
  self.assertNotIn('worker.execute',s)
  self.assertIn('val data=commerce.state.snapshot',s)
  self.assertIn('commerce.execute(work)',s)
 def test_vm_suppresses_results_after_session_lock(self):
  s=(K/'CommerceViewModel.kt').read_text()
  self.assertIn('if(gate.finish(request))',s)
  self.assertIn('if(!sessionActive()) {state=CommerceUiState();return@post}',s)
 def test_vm_closes_repository_after_queued_work(self):
  s=(K/'CommerceViewModel.kt').read_text()
  self.assertLess(s.index('gate.close()'),s.index('worker.execute {try {repository.clearDocumentExports()} finally {repository.close()}}'))
  self.assertLess(s.index('worker.execute {try {repository.clearDocumentExports()} finally {repository.close()}}'),s.index('worker.shutdown()'))
 def test_read_requests_freeze_arguments_before_worker(self):
  s=(K/'MainActivity.kt').read_text()
  self.assertIn('read(CommerceQuery.Invoices(invoiceSearch.trim(),invoiceStart,invoiceEnd,invoiceFilter))',s)
  self.assertNotIn('result=repository.',s)
  self.assertNotIn('statement=repository.',s)
 def test_initial_cursor_matches_repository(self):
  s=(K/'CommerceQuery.kt').read_text()
  self.assertEqual(3,s.count('val cursor: Long=Long.MAX_VALUE'))
  self.assertNotIn('val cursor: Long=0',s)
 def test_inventory_read_is_outside_committed_command(self):
  # Refonte : l'inventaire est devenu le moteur « stocktake » de
  # StockScreens.kt (l'ancien startInventory de MainActivity n'a plus
  # d'appelant UI). La commande validée part via submit() (commerce.execute)
  # et la relecture de la vue se fait APRÈS, par un read séparé —
  # jamais une lecture synchrone dans la commande.
  s=(K/'StockScreens.kt').read_text()
  self.assertIn('submit {repo.startStocktake(op,id,title,scope,"",emptyList());Unit}',s)
  self.assertIn('read(CommerceQuery.Stocktake(id)){ui.stocktake=it}',s)
  self.assertNotIn('repo.inventory(',s)
  self.assertNotIn(';result=repository.inventory(',s)
 def test_read_callbacks_are_published_on_main(self):
  s=(K/'CommerceViewModel.kt').read_text().split('fun <T> read(',1)[1].split('override fun onCleared',1)[0]
  self.assertLess(s.index('main.post'),s.index('result.fold(onSuccess,onFailure)'))
  self.assertIn('if(!sessionActive()) {state=CommerceUiState();return@post}',s)
if __name__=='__main__':unittest.main()
