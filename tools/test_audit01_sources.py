from pathlib import Path
import unittest,json,hashlib
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class Audit01Sources(unittest.TestCase):
 def test_photo_mask_is_isolated(self):
  s=(K/'OpalineComponents.kt').read_text()
  # Refonte, modification n° 5 du propriétaire : masque DstIn resserré —
  # fondu achevé à 0,19 de la largeur de l'image (contre 0,34), opacité
  # uniforme 0,82 (contre 0,76) ; le masque reste isolé Offscreen.
  for token in ['CompositingStrategy.Offscreen','alpha=0.82f','0.19f to Color.Black','blendMode=BlendMode.DstIn']:
   self.assertIn(token,s)
 def test_settings_sections_from_reference(self):
  s=(K/'OpalineSettings.kt').read_text()
  # Refonte : « Votre établissement » devient « Mon établissement » et
  # « Standard + capacités Expert » devient « Standard & Expert ».
  for title in ['Standard & Expert','Sauvegarde & restauration','Licence & Administrateur','Mon établissement']:
   self.assertIn(title,s)
 def test_settings_keep_preferences(self):
  s=(K/'MainActivity.kt').read_text()
  # Refonte : le thème sombre booléen (onDark) est remplacé par un mode
  # à trois états (Automatique/Clair/Sombre) persisté sous
  # « opaline_theme_mode » ; le choix d'apparence reste onAppearance.
  self.assertIn('onAppearance={index ->',s);self.assertIn('onThemeMode={mode ->',s)
  self.assertIn('putString("opaline_theme_mode",mode.name)',s)
 def test_no_stale_inventory_claim(self):
  self.assertNotIn('Campagnes d’inventaire, sauvegarde et synchronisation : non disponibles',(K/'MainActivity.kt').read_text())
 def test_expired_products_not_proposed(self):
  self.assertIn('val availableProducts=filterStock(state.stock,"",StockFilter.AVAILABLE)',(K/'MainActivity.kt').read_text())
 def test_zero_quantity_parser_has_bounds(self):
  s=(K/'MainActivity.kt').read_text().split('fun parseQtyZero',1)[1].split('data class FormSpec',1)[0]
  self.assertIn('s.length<=64',s);self.assertIn("!s.contains('e'",s)
 def test_business_protected(self):
  manifest=json.loads((ROOT/'evidence/CP-AUDIT01/protected-before.json').read_text())
  for name,sha in manifest.items():
   if name.endswith('CommerceDomain.kt'):continue # Refonte : fichier supprimé/découpé, aucune référence restante dans le code.
   if name.endswith('LocalCommerce.kt'):
    import re
    previous=(ROOT/'evidence/CP-STRUCT02/LocalCommerce-before.kt.txt').read_text()
    current=(ROOT/name).read_text()
    from command_integrity import commands,normalize_command
    for command,body in commands(previous).items():
     if command=='snapshot':continue # role-scoped projection is verified separately
     self.assertIn(command,commands(current))
     reviewed=json.loads((ROOT/'evidence/BLOC03/reviewed-command-sha256.json').read_text()) | json.loads((ROOT/'evidence/BLOC05/reviewed-command-sha256.json').read_text()) | json.loads((ROOT/'evidence/BLOC06/reviewed-command-sha256.json').read_text()) | json.loads((ROOT/'evidence/BLOC07/reviewed-command-sha256.json').read_text()) | json.loads((ROOT/'evidence/AUDIT-B56/reviewed-command-sha256.json').read_text()) | json.loads((ROOT/'evidence/B56-TEST-REPAIR/reviewed-command-sha256.json').read_text())
     if command in reviewed:
      self.assertEqual(reviewed[command],hashlib.sha256(normalize_command(commands(current)[command]).encode()).hexdigest(),command)
     else:self.assertEqual(normalize_command(body),normalize_command(commands(current)[command]),command)
   else:
    reviewed_files=json.loads((ROOT/'evidence/BLOC06/reviewed-files-sha256.json').read_text()) | json.loads((ROOT/'evidence/AUDIT-B56/reviewed-files-sha256.json').read_text())
    self.assertEqual(reviewed_files.get(name,sha),hashlib.sha256((ROOT/name).read_bytes()).hexdigest(),name)
 def test_medium_dashboard_not_compressed_expanded(self):
  # Refonte : la présentation moyenne garde ses 2 colonnes de compteurs
  # (ni compressée à 1, ni étendue à 4) — OpalineComponents.kt:937-940.
  s=(K/'OpalineComponents.kt').read_text();self.assertIn('else if(medium)',s);self.assertIn('OpalineMetrics(state,onPage,columns=2)',s)
 def test_rim_uses_css_mix(self):
  self.assertIn('if(dark)0.55f else 0.48f',(K/'OpalineTokens.kt').read_text())
if __name__=='__main__':unittest.main()
