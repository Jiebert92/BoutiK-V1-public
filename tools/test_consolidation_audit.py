import re
import subprocess
import tempfile
import unittest
from pathlib import Path

K = Path(__file__).resolve().parents[1] / 'android-client/app/src/main/java/cm/multicommerce/client'

class ConsolidationAudit(unittest.TestCase):
    def test_orphaned_order_flow_removed(self):
        self.assertFalse((K/'PurchaseOrderWizard.kt').exists())
        for file in K.glob('*.kt'):
            self.assertNotRegex(file.read_text(encoding='utf-8'), r'\b(PurchaseOrderWizardDialog|createSupplyLot|orderWizard)\b')

    def test_proof_and_cost_actions_are_wired(self):
        ui=(K/'SupplyJourney.kt').read_text(encoding='utf-8')
        store=(K/'SupplyCheckpoint.kt').read_text(encoding='utf-8')
        repo=(K/'LocalCommerce.kt').read_text(encoding='utf-8')
        self.assertIn('SupplyCheckpoint.loadProof',ui)
        self.assertIn('SupplyCheckpoint.saveProof',ui)
        self.assertIn('AES/GCM/NoPadding',store)
        self.assertIn(':$operation:proof',store)
        self.assertIn('repo.withdrawLotCharge',ui)
        block=repo.split('fun withdrawLotCharge',1)[1].split('private fun lotHasReceipts',1)[0]
        self.assertIn('cost_source_voids',block)
        self.assertIn('LOT_CHARGE_WITHDRAWN',block)
        self.assertNotIn('INSERT INTO movements',block)

    def test_java_business_rules_with_awkward_price_and_packages(self):
        code='''package cm.multicommerce.client;
import java.util.List;
public class AuditHarness {
 public static void main(String[] args) {
  var targets=List.of(new CostEngine.AllocationTarget("a","kg",new CostEngine.Exact(2,1)),
    new CostEngine.AllocationTarget("b","kg",new CostEngine.Exact(1,1)));
  var allocation=CostEngine.allocate(101,CostEngine.AllocationBasis.WEIGHT,targets);
  if(allocation.shares.get("a")!=67 || allocation.shares.get("b")!=34)throw new AssertionError(allocation.shares);
  var pack=new CatalogPolicy.Packaging("pack","sku","piece",12,1,CatalogPolicy.ConversionKind.DETERMINISTIC);
  long count=CatalogPolicy.convert("sku","piece",List.of(new CatalogPolicy.NativePart("2","pack",pack))).stockQuantityMilli();
  if(count+3000!=27000)throw new AssertionError(count);
  CatalogPolicy.receipt(100000,0,60000,60000,0,0);
  CatalogPolicy.receipt(100000,60000,40000,39000,1000,0);
  try {CatalogPolicy.receipt(100000,60000,41000,41000,0,0);throw new AssertionError("over-receipt accepted");}
  catch(IllegalArgumentException expected) { }
 }
}'''
        with tempfile.TemporaryDirectory() as tmp:
            main=Path(tmp)/'AuditHarness.java';main.write_text(code)
            subprocess.run(['javac','-d',tmp,str(K/'CostEngine.java'),str(K/'CatalogPolicy.java'),str(main)],check=True,capture_output=True)
            subprocess.run(['java','-cp',tmp,'cm.multicommerce.client.AuditHarness'],check=True,capture_output=True)
