from pathlib import Path
import subprocess
import tempfile
import unittest
ROOT = Path(__file__).resolve().parents[1]
K = ROOT / "android-client/app/src/main/java/cm/multicommerce/client"

class B12Checks(unittest.TestCase):
    def test_exact_conversions_use_production_code(self):
        with tempfile.TemporaryDirectory() as output:
            subprocess.run(["javac", "--release", "17", "-encoding", "UTF-8", "-d", output, str(K / "CatalogPolicy.java"), str(ROOT / "tests-jvm/B12Checks.java")], check=True, timeout=30)
            result = subprocess.run(["java", "-cp", output, "B12Checks"], check=True, text=True, capture_output=True, timeout=30)
            self.assertIn("B12 production policy scenarios passed", result.stdout)

    def test_entry_points_share_component_and_atomic_command(self):
        catalog = (K / "CatalogScreens.kt").read_text(encoding="utf-8")
        supply = (K / "SupplyJourney.kt").read_text(encoding="utf-8")
        product = (K / "ProductQuickJourney.kt").read_text(encoding="utf-8")
        variants = (K / "VariantVisualBuilder.kt").read_text(encoding="utf-8")
        repo = (K / "LocalCommerce.kt").read_text(encoding="utf-8")
        for entry in (catalog, supply):
            for call in ("ProductQuickJourney(", "VariantQuickDialog(", "NewPackagingDialog(", "SaleFormatCard("):
                self.assertIn(call, entry)
        self.assertIn("createCatalogVariants(op,", product)
        self.assertIn("combination", variants)
        self.assertNotIn("cartesian()", variants)
        self.assertIn("skus.drop(1)", supply)
        batch = repo.split("fun createCatalogVariants(", 1)[1].split("fun setVariantPrice", 1)[0]
        self.assertIn('command("catalog.write",op', batch)
        self.assertIn("insertVariantWithReferences", batch)
        self.assertIn("db.endTransaction()", repo)
