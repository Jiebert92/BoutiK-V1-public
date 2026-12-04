from pathlib import Path
import unittest

D=Path(__file__).resolve().parents[1]/'android-client/app/src/main/java/cm/multicommerce/client'

class ReportChargesTest(unittest.TestCase):
    def test_ui_uses_the_export_snapshot(self):
        s=(D/'MainActivity.kt').read_text(encoding='utf-8')
        self.assertIn('operatingActual=if(report.isNull("operatingActual"))null else report.getLong("operatingActual")',s)
        self.assertIn('operatingPartialPeriods=report.optLong("operatingPartialPeriods")',s)
        self.assertIn('ReportDocument.operatingWarning(reportData)',s)

    def test_text_csv_pdf_keep_the_distinction_between_included_and_partial(self):
        formats=(D/'ExchangeFormats.kt').read_text(encoding='utf-8').split('object ReportDocument',1)[1]
        text,csv=formats.split('fun csv',1)
        for section in (text,csv,(D/'ReportPdf.kt').read_text(encoding='utf-8')):
            self.assertIn('data.operatingActual?.let',section)
            self.assertIn('operatingWarning(data)?.let',section)
            self.assertIn('OPERATING_SCOPE',section)
        self.assertIn('data.operatingPartialPeriods>0',text)
        self.assertIn('it.toString()',csv)
