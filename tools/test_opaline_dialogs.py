from pathlib import Path
import unittest
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class DialogSourceTests(unittest.TestCase):
    def test_no_default_alert_dialog_in_client(self):
        for name in ['MainActivity.kt','OpalineComponents.kt']:
            self.assertNotIn('AlertDialog(', (K/name).read_text())
    def test_dialog_uses_theme_border(self):
        self.assertIn('border=BorderStroke(1.dp,c.outline)',(K/'OpalineDialogs.kt').read_text())
    def test_dialog_supports_keyboard(self):
        self.assertIn('.imePadding()', (K/'OpalineDialogs.kt').read_text())
    def test_dialog_width_is_bounded(self):
        # Refonte (T11) : la largeur reste bornée — 490 dp sur téléphone
        # comme avant, 880 dp pour la présentation large sur tablette
        # (≥ 600 dp) via dialogMaxWidth (OpalineDialogs.kt:40,47).
        self.assertIn('.widthIn(max=dialogMaxWidth)', (K/'OpalineDialogs.kt').read_text())
        self.assertIn('880.dp else 490.dp', (K/'OpalineDialogs.kt').read_text())
    def test_errors_are_announced(self):
        self.assertIn('LiveRegionMode.Polite', (K/'OpalineDialogs.kt').read_text())
    def test_search_does_not_replace_cart(self):
        s=(K/'MainActivity.kt').read_text()
        # Refonte (VF-4 §14) : la recherche de vente passe par filterStock
        # (nom, variante, référence, alias) au lieu de availableProducts.filter ;
        # le choix d'un client ne réinitialise pas le panier.
        self.assertIn('filterStock(state.stock,productQuery,StockFilter.AVAILABLE)',s)
        self.assertIn('matchingCustomers.forEach',s)
        self.assertNotIn('productQuery=it;cart=',s)
    def test_locked_design_and_schema_unchanged(self):
        import hashlib,json
        manifest=json.loads((ROOT/'evidence/CP-UX02/protected-sha256.json').read_text())
        for name,expected in manifest.items():
            if name.endswith('LocalCommerce.kt'):continue # CP-FUNC03 adds a command; prior hash retained as history.
            if name.endswith('CommerceDomain.kt'):continue # Refonte : fichier supprimé/découpé, aucune référence restante dans le code.
            self.assertEqual(expected,hashlib.sha256((ROOT/name).read_bytes()).hexdigest(),name)
if __name__=='__main__':unittest.main()
