import unittest
import test_journal_period_080 as base

class JournalObjectTest(unittest.TestCase):
    def setUp(self):
        fixture=base.JournalPeriodTest()
        fixture.author_fixture=True
        fixture.search_fixture=True
        fixture.object_fixture=True
        fixture.setUp()
        self.addCleanup(fixture.doCleanups)
        self.fixture=fixture

    def test_exact_dossier_and_scope(self):
        run=self.fixture.run_query
        self.assertEqual(run('2026-11-25','2026-11-26',object_id='LOT-482'),[53,1])
        self.assertEqual(run('2026-11-25','2026-11-26',object_id='LOT-482-B'),[2])
        self.assertEqual(run('2026-11-25','2026-11-26',object_id='LOT-48'),[])

    def test_exact_dossier_with_existing_filters_and_cursor(self):
        run=self.fixture.run_query
        self.assertEqual(run('2026-11-25','2026-11-26',53,'ECART','acct','LOT-482'),[1])
        self.assertEqual(run('2026-11-25','2026-11-26',53,'ECART','acct-extra','LOT-482'),[])
        self.assertEqual(run('2026-11-26','2026-11-26',53,'ECART','acct','LOT-482'),[])

    def test_shortcut_and_clear_keep_applied_filters(self):
        ui=(base.S/'ChangeLogPanel.kt').read_text(encoding='utf-8')
        self.assertIn('objectId: String=focusedObjectId',ui)
        self.assertIn('load(listOf(Long.MAX_VALUE),objectId=entryObjectId)',ui)
        self.assertIn('load(listOf(Long.MAX_VALUE),objectId="")',ui)
        self.assertIn('focusedObjectId=objectId;appliedAuthorId=author;loading=false',ui)
