from pathlib import Path
import hashlib, re, unittest, xml.etree.ElementTree as ET
ROOT=Path(__file__).resolve().parents[1]
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'
class OpalineSourceTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.main=(K/'MainActivity.kt').read_text()
        cls.components=(K/'OpalineComponents.kt').read_text()
        cls.tokens=(K/'OpalineTokens.kt').read_text()
        cls.css=(ROOT/'design/opaline-frozen.css').read_text()
    def test_twelve_palettes_match_css_exactly(self):
        lines=re.findall(r'\d+ -> OpalinePalette\(([^\n]+)\)',self.tokens)
        self.assertEqual(12,len(lines))
        for i,name in enumerate(['foret','lagon','argile','prune','champagne','graphite']):
            for j,dark in enumerate([False,True]):
                selector='body[data-look='+name+']'+('[data-dark=true]' if dark else '')
                props=dict(re.findall(r'--([a-z]+):\s*(#[0-9a-fA-F]+)',re.search(re.escape(selector)+r'\{([^}]+)\}',self.css)[1]))
                expected=[props[x].lower().lstrip('#') for x in ['bg','surface','ink','muted','line','accent','soft','hero','edge','active','activeink']]
                self.assertEqual(expected,re.findall(r'0xff([a-f0-9]{6})',lines[i*2+j]))
    def test_no_default_secondary_lavender(self):
        self.assertIn('secondaryContainer=p.soft',self.tokens)
        self.assertIn('tertiaryContainer=p.soft',self.tokens)
    def test_main_uses_native_shell(self):self.assertIn('OpalineShell(page=page',self.main)
    def test_main_uses_native_home(self):
        # Refonte : la page 0 branche entre le tableau de bord global
        # propriétaire et l'accueil local, toujours le composable natif
        # OpalineHome (MainActivity.kt:460).
        self.assertIn('OpalineHome(state=state,owner=session.name,',self.main)
    def test_old_horizontal_tab_list_removed(self):self.assertNotIn('FilterChip(selected=page==i',self.main)
    def test_old_full_width_photo_removed(self):self.assertNotIn('height(180.dp)',self.main)
    def test_round_actions(self):
        import re
        branch=self.components.split('private fun OpalineActions(',1)[1].split('private fun OpalineMetrics(',1)[0]
        items=re.findall(r'Bubble\("([^"]+)",(\d+),',branch)
        self.assertEqual(items,[('Vendre','1'),('Achats','16'),('Caisse','3'),('Stock','2')])
        self.assertIn('.clip(CircleShape)',branch)
        self.assertIn('.border(1.dp,colors.outline,CircleShape)',branch)
        self.assertIn('ModePolicy.pageVisible(it.page,rights,mode)',branch)
        self.assertIn('Role.Button) { onPage(item.page) }',branch)
        self.assertIn('bubbles.chunked(columns)',branch)
        self.assertIn('Arrangement.spacedBy(gap)',branch)
    def test_actions_before_metrics_on_phone(self):
        branch=self.components.split('if(phone) {',1)[1].split('} else {',1)[0]
        self.assertLess(branch.index('OpalineActions'),branch.index('OpalineMetrics'))
    def test_tablet_rail(self):
        self.assertIn('ViewportPolicy.railWidth(maxWidth.value.toDouble()',self.components)
        self.assertIn('testTag("tablet-rail").width(railWidth).fillMaxHeight()',self.components)
        self.assertIn('Arrangement.spacedBy(12.dp)',self.components)
    def test_phone_dock(self):
        # Refonte : plus de barre de navigation basse permanente sur
        # téléphone (décision du propriétaire, OpalineComponents.kt:185-186
        # « no permanent bottom bar eats screen space ») — la navigation
        # téléphone vit dans un volet latéral coulissant, ouvert par le
        # bouton menu de l'en-tête.
        self.assertIn('testTag("phone-menu-button")',self.components)
        self.assertIn('AnimatedVisibility(visible=drawerOpen',self.components)
        self.assertNotIn('testTag("phone-dock")',self.components)
    def test_hero_photo_integrated(self):
        # Refonte, modification n° 5 du propriétaire : l'image couvre
        # désormais 62 % de la largeur (démarre à 38 %), contre 48 %
        # avant ; le dégradé de la couleur hero part toujours de 0f.
        self.assertIn('.fillMaxWidth(0.62f).align(Alignment.CenterEnd)',self.components)
        self.assertIn('0f to p.hero',self.components)
    def test_sector_photo_order(self):
        self.assertIn('val sectorImages=listOf(R.drawable.sector_1,R.drawable.sector_2,R.drawable.sector_3,R.drawable.sector_4,R.drawable.sector_0)',self.main)
    def test_drawable_references_exist(self):
        folder=ROOT/'android-client/app/src/main/res/drawable'
        names={p.stem for p in folder.iterdir()}
        for name in re.findall(r'R\.drawable\.(\w+)',self.main+self.components):self.assertIn(name,names)
    def test_android_xml_parses(self):
        for f in (ROOT/'android-client/app/src/main').rglob('*.xml'):ET.parse(f)
    def test_no_webview(self):
        for f in K.glob('*.kt'):self.assertNotRegex(f.read_text(),r'\b(?:WebView\(|loadDataWithBaseURL\()')
    def test_ui_test_is_provided(self):
        s=(ROOT/'android-client/app/src/androidTest/java/cm/multicommerce/client/OpalineVisualTest.kt').read_text()
        self.assertIn('assertIsDisplayed()',s);self.assertIn('captureToImage()',s)
if __name__=='__main__':unittest.main()
