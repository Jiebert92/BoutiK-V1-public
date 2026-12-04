import unittest
import test_journal_period_080 as base

class JournalAuthorTest(unittest.TestCase):
    def setUp(self):
        fixture=base.JournalPeriodTest()
        fixture.author_fixture=True
        fixture.search_fixture=True
        fixture.setUp()
        self.addCleanup(fixture.doCleanups)
        self.fixture=fixture

    def test_exact_author_and_scope(self):
        run=self.fixture.run_query
        self.assertEqual(run('2026-11-25','2026-11-26',author='acct'),[53,1])
        self.assertEqual(run('2026-11-25','2026-11-26',author='acc'),[])
        self.assertNotIn(1,run('2026-11-25','2026-11-26',author='acct-extra'))

    def test_author_combines_with_search_date_and_cursor(self):
        run=self.fixture.run_query
        self.assertEqual(run('2026-11-25','2026-11-26',53,'lot-482','acct'),[1])
        self.assertEqual(run('2026-11-25','2026-11-26',53,'lot-482','acct-extra'),[])
        self.assertEqual(run('2026-11-26','2026-11-26',53,'lot-482','acct'),[])

    def test_detail_shortcut_keeps_applied_criteria_and_reset_clears_author(self):
        screen=(base.S/'ChangeLogPanel.kt').read_text(encoding='utf-8')
        self.assertIn('author: String=appliedAuthorId',screen)
        self.assertIn('load(listOf(Long.MAX_VALUE),author=entryAuthor)',screen)
        self.assertIn('appliedAuthorId=author;loading=false',screen)
        self.assertIn('authorId="";load(listOf(Long.MAX_VALUE),kind="ALL",from="",to="",term="",author="",objectId="")',screen)
