from pathlib import Path
import re
import unittest

class OrderBrowseStateTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        root = Path(__file__).resolve().parents[1]
        text = next((root / 'android-client/app/src/main').rglob('CatalogScreens.kt')).read_text(encoding='utf-8')
        prefix, suffix = text.split('TabletListDetail(workbench,selectedOrder!=null',1)
        cls.state = prefix.rsplit('1 -> {', 1)[1]
        cls.browse, cls.detail = suffix.split('},detail={selectedOrder?.let {OrderDetail',1)

    def test_criteria_and_panel_outlive_detail(self):
        for name in ('filter', 'receptionFilter', 'filtersOpen', 'supplierFilter', 'lotFilter', 'articleFilter', 'dateFilter'):
            self.assertRegex(self.state, rf'var {name} by rememberSaveable')
        self.assertNotIn('rememberSaveable', self.browse)
        self.assertIn('ui.orderSelected=null', self.detail.splitlines()[0])

    def test_reset_still_clears_the_six_search_values(self):
        reset = self.browse.split('if(filter.isNotBlank() || activeCount>0)TextButton(onClick={',1)[1].split('})',1)[0]
        for name in ('filter','supplierFilter','lotFilter','articleFilter','dateFilter','receptionFilter'):
            self.assertIn(name+'=""', reset)
