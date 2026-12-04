from pathlib import Path
import unittest,re
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class WorkspaceLifecycleTests(unittest.TestCase):
 def test_all_session_fields_are_hoisted(self):
  source=(K/'MainActivity.kt').read_text().split('} else key(session.token)',1)[1].split('fun parseQtyZero',1)[0]
  # Refonte : la région de session garde des états locaux ÉPHÉMÈRES
  # (visibilité recherche/fiche produit, brouillons Réglages, gardes de
  # chargement unique, modèle de facture dérivé des prefs) — la liste
  # exacte est assertée : aucun champ de session ne doit s'y rajouter
  # en local, et aucun nouvel état local ne doit y apparaître sans revue.
  self.assertEqual(['closeReview','coveredSectors','createInternationalCustomer','invoiceLoadTried','invoiceTemplateName','openingDialog','previewSale',
   'reportLoadTried','saleSheetCatalog','saleSheetError','saleSheetItem',
   'saleSheetPack','saleSheetQty','searchOpen','settingsCountry','settingsCurrency'],
   sorted(set(re.findall(r'var (\w+) by remember(?:Saveable)?',source))))
  workspace=(K/'CommerceWorkspaceState.kt').read_text()
  fields=re.findall(r'^    val (\w+) = mutable',workspace,re.M)
  # Refonte : 45 champs hissés (33 avant — dashboardGlobal, storeMode,
  # ownerDashboard, alertsView, stocktake… ajoutés par les chantiers).
  self.assertEqual(45,len(fields))
  for field in fields:
   if field=='pageStack':
    # Liste d'historique de navigation : mutée par clear/add/removeAt,
    # jamais réassignée par .value — voir CommerceWorkspaceState.kt:23-28.
    self.assertIn('pageStack.add(page.value)',workspace)
   else:self.assertIn(field+'.value =',workspace)
 def test_store_owned_by_long_lived_controller(self):
  main=(K/'MainActivity.kt').read_text();security=(K/'SecurityViewModel.kt').read_text()
  self.assertIn('ViewModelProvider(security.commerceStore',main)
  self.assertNotIn('DisposableEffect(commerceStore)',main)
  self.assertIn('val commerceStore=androidx.lifecycle.ViewModelStore()',security)
 def test_lock_clears_session_store_after_token(self):
  source=(K/'SecurityViewModel.kt').read_text().split('fun lock()',1)[1].split('fun refresh',1)[0]
  self.assertLess(source.index('activeToken=null'),source.index('commerceStore.clear()'))
 def test_lazy_factory_avoids_unused_repository_on_rotation(self):
  source=(K/'CommerceViewModel.kt').read_text()
  self.assertIn('Factory(private val repository: ()->LocalCommerce',source)
  self.assertIn('return CommerceViewModel(repository(),sessionActive)',source)
 def test_draft_is_not_reloaded_over_live_cart_on_rotation(self):
  source=(K/'MainActivity.kt').read_text()
  self.assertIn('if(!loaded && !commerce.state.busy)act({}, {',source)
 def test_form_values_not_recreated_by_composition(self):
  source=(K/'MainActivity.kt').read_text().split('@Composable fun EntryDialog',1)[1].split('@Composable fun InfoCard',1)[0]
  self.assertIn('val values=spec.values',source)
  self.assertNotIn('remember(spec)',source)
  self.assertIn('enabled=enabled && !spec.pending',source)
 def test_async_failure_keeps_form_and_error(self):
  source=(K/'MainActivity.kt').read_text().split('fun act(',1)[1].split('fun <T> read',1)[0]
  failure=source.split('if(!result.commandSucceeded)',1)[1].split('} else {',1)[0]
  self.assertIn('submitted?.error=message',failure)
  self.assertNotIn('dialog=null',failure)
 def test_no_android_context_in_workspace_or_form_model(self):
  for name in ['CommerceWorkspaceState.kt','CommerceForms.kt']:
   source=(K/name).read_text()
   self.assertNotIn('android.app.',source)
   self.assertNotIn('android.content.',source)
 def test_form_values_cleared_on_session_end(self):
  self.assertIn('dialog.value?.clear()',(K/'CommerceWorkspaceState.kt').read_text())
  self.assertIn('values.indices.forEach {values[it]=""}',(K/'CommerceForms.kt').read_text())
if __name__=='__main__':unittest.main()
