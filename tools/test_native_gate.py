import importlib.util,pathlib,tempfile,unittest
spec=importlib.util.spec_from_file_location('native_gate',pathlib.Path(__file__).with_name('native_gate.py'))
gate=importlib.util.module_from_spec(spec);spec.loader.exec_module(gate)
class GateTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.old=gate.PROJECT;gate.PROJECT=pathlib.Path(self.tmp.name)
    def tearDown(self):gate.PROJECT=self.old;self.tmp.cleanup()
    def test_missing_xml_is_zero_not_success(self):self.assertEqual(0,gate.xml_summary('*.xml')['tests'])
    def test_empty_xml_is_zero(self):
        (gate.PROJECT/'test.xml').write_text('<testsuite tests="99"/>');self.assertEqual(0,gate.xml_summary('*.xml')['tests'])
    def test_counts_real_cases_not_declared_total(self):
        (gate.PROJECT/'test.xml').write_text('<testsuite tests="99"><testcase name="a"/><testcase name="b"><failure/></testcase><testcase name="c"><error/></testcase><testcase name="d"><skipped/></testcase></testsuite>')
        self.assertEqual(dict(files=1,tests=4,failures=1,errors=1,skipped=1),gate.xml_summary('*.xml'))
    def test_source_change_changes_fingerprint(self):
        p=gate.PROJECT/'Main.kt';p.write_text('a');before=gate.source_hash();p.write_text('b');self.assertNotEqual(before,gate.source_hash())
    def test_build_outputs_do_not_change_source_fingerprint(self):
        before=gate.source_hash();(gate.PROJECT/'build').mkdir();(gate.PROJECT/'build/a').write_text('x');self.assertEqual(before,gate.source_hash())
    def test_malformed_xml_raises(self):
        (gate.PROJECT/'test.xml').write_text('<broken>')
        with self.assertRaises(Exception):gate.xml_summary('*.xml')
if __name__=='__main__':unittest.main()
