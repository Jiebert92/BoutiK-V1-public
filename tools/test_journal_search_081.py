import unittest
import test_journal_period_080 as base

class JournalSearchTest(unittest.TestCase):
    def setUp(self):
        fixture=base.JournalPeriodTest()
        fixture.search_fixture=True
        fixture.setUp()
        self.addCleanup(fixture.doCleanups)
        self.fixture=fixture

    def test_literal_search_in_combination_with_other_filters(self):
        for term in ('lot-482','ECART','%','A_B'):
            self.assertEqual(self.fixture.run_query('2026-11-25','2026-11-25',term=term),[1])
        self.assertEqual(self.fixture.run_query('2026-11-25','2026-11-25',term='A%B'),[])

    def test_page_boundary_is_applied_to_filtered_results(self):
        self.assertEqual(self.fixture.run_query('2026-11-25','2026-11-26',term='482'),[53,1])
        self.assertEqual(self.fixture.run_query('2026-11-25','2026-11-26',53,'482'),[1])
