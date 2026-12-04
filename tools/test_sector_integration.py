from pathlib import Path
import unittest,json,hashlib,re
from command_integrity import commands,normalize_command
ROOT=Path(__file__).resolve().parents[1];K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class SectorIntegrationTests(unittest.TestCase):
 def setUp(self):self.s=(K/'LocalCommerce.kt').read_text();self.m=commands(self.s)
 def test_explicit_v16_migration(self):self.assertIn('EncryptedOpenHelper(ctx,name,25)',self.s);self.assertIn('if(oldVersion<8)add("sector_schema.sql")',self.s)
 def test_commands_permission_transaction_and_audit(self):
  s=self.m['sectorCommand'];self.assertIn('return command(permission,op,',s);self.assertIn('"SECTOR_"+action',s);self.assertIn('val before=',s)
 def test_no_direct_db_from_ui(self):
  s=(K/'SectorScreens.kt').read_text();self.assertNotIn('LocalCommerce(',s);self.assertIn('commerce.execute(work)',s);self.assertIn('CommerceQuery.Sectors',s)
 def test_state_session_owned(self):
  s=(K/'CommerceWorkspaceState.kt').read_text();self.assertIn('val sectors=SectorWorkspace()',s);self.assertIn('sectors.clear()',s)
 def test_serving_consumes_stock_before_payment(self):
  # Le traitement du statut SERVED a été extrait de sectorCommand dans
  # applyOrderTransition (LocalCommerce.kt) : servir consomme toujours le
  # stock avant paiement, via cette fonction.
  s=self.s[self.s.index('    private fun applyOrderTransition('):self.s.index('    // ---- Billing groups')]
  self.assertIn('if(status=="SERVED")',s);self.assertIn('"RESERVED",-qty,reason)',s);self.assertIn('INSERT INTO sector_order_consumptions',s)
 def test_paid_served_lines_do_not_consume_twice(self):self.assertIn('if(served.isEmpty())write("INSERT INTO movements',self.m['sale'])
 def test_served_sale_requires_matching_lines(self):self.assertIn('SECTOR_ORDER_CHANGED',self.m['sale']);self.assertIn("o.status='SERVED' AND o.sale IS NULL",self.m['sale'])
 def test_served_lines_marked_paid_atomically(self):self.assertIn("UPDATE sector_orders SET status='PAID',sale=?",self.m['sale'])
 def test_internal_supply_cannot_be_received_twice(self):self.assertIn('SECTOR_INTERNAL_SUPPLY_ALREADY_STOCKED',self.s)
 def test_serial_quantity_guard_in_sale(self):self.assertIn('SECTOR_UNIT_QUANTITY',self.m['sale'])
 def test_serial_quantity_guard_in_reservation(self):self.assertIn('SECTOR_UNIT_QUANTITY',self.m['reserveCustomerStock'])
 def test_serial_quantity_guard_in_return(self):self.assertIn('SECTOR_UNIT_QUANTITY',self.m['returnSaleLine'])
 def test_unit_identity_and_warranty_in_original_invoice(self):self.assertIn('"physicalUnit" to unitSnapshot',self.m['sale']);self.assertIn('warrantyEnd',self.m['sale'])
 def test_specific_unit_cost_saved(self):self.assertIn('INSERT INTO sector_sale_units',self.m['sale'])
 def test_transfer_keeps_identity_and_batch(self):s=self.m['dispatchStockTransfer'];self.assertIn('INSERT INTO sector_unit_links',s);self.assertIn('INSERT INTO sector_food',s)
 def test_unit_price_does_not_rewrite_catalogue(self):
  s=self.s[self.s.index('    private fun supply(id: String)'):self.s.index('    private fun stock(')];self.assertIn('unit["price"] ?: presentation["price"]',s);self.assertNotIn('write(',s)
 def test_production_no_unknown_cost_invention(self):self.assertIn('var known=recipe!=null',self.m['sectorCommand']);self.assertIn('else known=false',self.m['sectorCommand'])
 def test_production_cost_permission_redaction(self):self.assertIn('if(allowed("cost.read"))array("SELECT * FROM sector_productions',self.m['sectorView'])
 def test_no_fake_pack_stock(self):
  s=self.m['sectorCommand'].split('"PACK_SALE" -> {',1)[1];self.assertNotIn('INSERT INTO supplies',s);self.assertIn('lineTotals=allocation',s)
 def test_batch_expiry_cannot_be_extended(self):self.assertIn('SECTOR_EXPIRY_EXTENSION_FORBIDDEN',self.s)
 def test_fresh_no_date_not_destroyed(self):s=self.m['sectorCommand'];self.assertIn('SectorPolicy.conservation',s);self.assertNotIn('DELETE FROM supplies',s)
 def test_recipe_exact_scaling(self):self.assertIn('SectorPolicy.scaled(',self.m['sectorCommand'])
 def test_old_commands_unchanged_unless_explicitly_reviewed(self):
  before=json.loads((ROOT/'evidence/BLOC07/previous-command-sha256.json').read_text());reviewed=json.loads((ROOT/'evidence/BLOC07/reviewed-command-sha256.json').read_text()) | json.loads((ROOT/'evidence/AUDIT-B56/reviewed-command-sha256.json').read_text()) | json.loads((ROOT/'evidence/B56-TEST-REPAIR/reviewed-command-sha256.json').read_text())
  for n,sha in before.items():self.assertEqual(reviewed.get(n,sha),hashlib.sha256(normalize_command(self.m[n]).encode()).hexdigest(),n)
 def test_native_sector_navigation(self):self.assertIn('SectorScreen(commerce,sector=session.store.sector',(K/'MainActivity.kt').read_text())
 def test_photo_data_is_file_with_db_reference_vf5(self):
  # VF-5 (design livré et audité) : la nouvelle photo part dans un fichier
  # (photos/<boutique>/<id>.jpg) et la base ne garde que la référence dans
  # la table attachments (entité PRODUCT, avec sha256). Les anciennes photos
  # en base64 dans sector_photos restent lisibles via sectorPhoto().
  s=self.m['attachSectorPhoto']
  self.assertIn('return command("catalog.write"',s)
  self.assertIn('photoFile(path)',s)
  self.assertIn('insertAttachment(op,at,id,"PRODUCT",product,supplyId,path,caption,hash)',s)
  self.assertNotIn('INSERT INTO sector_photos',s)
  r=self.m['sectorPhoto']
  self.assertIn('SELECT path,sha256 FROM attachments WHERE store=? AND id=?',r)
  self.assertIn('SELECT image_base64,sha256 FROM sector_photos WHERE store=? AND id=?',r)
  self.assertIn('SECTOR_PHOTO_CORRUPT',r)
 def test_photo_payload_not_in_audit(self):
  self.assertIn('"hash" to hash',self.m['attachSectorPhoto']);self.assertNotIn('"image" to encoded',self.m['attachSectorPhoto'])
 def test_photo_import_is_bounded_and_normalised(self):
  s=(K/'SectorPhotos.kt').read_text();self.assertIn('total<=8*1024*1024',s);self.assertIn('inJustDecodeBounds=true',s);self.assertIn('Bitmap.CompressFormat.JPEG',s)
 def test_photo_state_clears_at_lock(self):self.assertIn('photo=null;photoTarget=null',(K/'SectorScreens.kt').read_text())
 def test_yield_proposal_never_applies_implicitly(self):
  s=self.m['sectorCommand'].split('"YIELD_OBSERVE" -> {',1)[1].split('"YIELD_APPLY" -> {',1)[0];self.assertIn('"applied" to false',s);self.assertNotIn('savePackaging(',s);self.assertIn('conversionConfirmed',s)
 def test_yield_application_checks_revision_and_one_use(self):
  s=self.m['sectorCommand'];self.assertIn('SECTOR_YIELD_ALREADY_APPLIED',s);self.assertIn('pack["revision"]==observation["pack_revision"]',s)
 def test_bulk_tracking_never_erases_known_expiry(self):self.assertIn('source["expiry"]==null,"SECTOR_EXPIRY_EXTENSION_FORBIDDEN"',self.m['sectorCommand'])
 def test_gift_has_no_fake_sale(self):
  s=self.m['sectorCommand'].split('"OFFER" -> {',1)[1].split('"CONTAINER" -> {',1)[0];self.assertNotIn('sale(',s);self.assertIn('"noCashMovement" to true',s)
 def test_forms_paginated_four_fields(self):self.assertIn('page*4 until minOf((page+1)*4,form.fields.size)',(K/'SectorScreens.kt').read_text())
 def test_variants_use_only_existing_supplies(self):self.assertIn('supplies.any {it.getString("product")==p.getString("product")}',(K/'SectorScreens.kt').read_text())
 def test_fefo_uses_whole_basket_and_excludes_expired(self):
  s=self.m['sale'];self.assertIn('SECTOR_FEFO_PRIORITY',s);self.assertIn('(need[id] ?: 0L)>=stock(id)',s);self.assertIn('s.expiry>=?',s)
 def test_piece_orders_can_be_paid_separately(self):self.assertIn('val orderIds=(0 until pieces)',self.m['sectorCommand']);self.assertIn('qty/pieces',self.m['sectorCommand'])
 def test_specific_unit_price_requires_catalogue_permission(self):self.assertIn('if(data.has("price")){auth("catalog.write")',self.m['sectorCommand'])
 def test_yield_observation_requires_stock_read(self):self.assertIn('auth("stock.read");val session',self.m['sectorCommand'])
if __name__=='__main__':unittest.main()
