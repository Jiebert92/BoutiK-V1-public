from pathlib import Path
import unittest

class ActivityPresentationTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        root=Path(__file__).resolve().parents[1]
        text=(root/'android-client/app/src/main/java/cm/multicommerce/client/MainActivity.kt').read_text(encoding='utf-8')
        cls.screen=text.split('var reportLoadTried',1)[1].split('8 -> CatalogScreen',1)[0]

    def test_quick_periods_and_custom_dates(self):
        for item in ('loadReportPeriod(day,day)','day.withDayOfMonth(1).toString(),day.toString()', 'loadReportPeriod("","")', 'loadReportPeriod(from,to)'):
            self.assertIn(item,self.screen)

    def test_period_is_taken_from_loaded_result(self):
        self.assertIn('val loaded=activity',self.screen)
        self.assertIn('reportStart=result.getString("start");reportEnd=result.getString("end");activity=result',self.screen)

    def test_visible_totals_and_exports_use_same_snapshot(self):
        self.assertEqual(self.screen.count('=ReportData('),1)
        for item in ('reportData.salesTotal','reportData.dueNow','ReportDocument.lines(reportData)','"rapport-activite.pdf",reportData','ReportDocument.csv(reportData)','"PDF",reportData.start,reportData.end','"CSV",reportData.start,reportData.end'):
            self.assertIn(item,self.screen)
