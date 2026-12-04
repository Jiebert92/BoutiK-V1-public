import re
import unittest
import test_journal_period_080 as base

class WithdrawalTest(unittest.TestCase):
    def setUp(self):
        fixture=base.JournalPeriodTest()
        fixture.setUp()
        self.addCleanup(fixture.doCleanups)
        self.fixture=fixture
        src=(base.S/'LocalCommerce.kt').read_text(encoding='utf-8')
        clause=re.search(r'"ARCHIVE" -> "([^"]+)"',src)[1]
        selects=re.findall(r'"(SELECT rowid cursor[^"\n]+LIMIT 5[01])"',src.split('fun changeLog(',1)[1].split('\n    }',1)[0])
        self.assertGreaterEqual(len(selects),2)
        self.queries=[s.replace('$eventFilter',clause) for s in selects]
        fixture.sql=self.queries[0]
        for i,store,date,event in [(60,'shop','2026-11-25','PHOTO_REMOVED'),(61,'shop','2026-11-25','DOCUMENT_REMOVED'),(62,'other','2026-11-25','PHOTO_REMOVED'),(63,'shop','2026-11-24','DOCUMENT_REMOVED'),(64,'shop','2026-11-25','LOT_CHARGE_WITHDRAWN'),(65,'shop','2026-11-25','PHOTO_ADDED')]:
            fixture.add(i,store,date,event)

    def test_scoped_removals_with_period_and_cursor(self):
        run=self.fixture.run_query
        self.assertEqual(run('2026-11-25','2026-11-25'),[61,58,57])
        self.assertEqual(run('2026-11-25','2026-11-25',58),[57])
        self.assertEqual(run('2026-11-25','2026-11-25',object_id='61'),[58])

    def test_default_route_uses_same_category(self):
        sql=self.queries[1]
        args=('shop','100')+('',)*(sql.count('?')-2)
        self.assertEqual([x[0] for x in self.fixture.db.execute(sql,args)],[61,60,58,57])
