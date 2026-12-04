from pathlib import Path
import re
import sqlite3
import unittest

R=Path(__file__).resolve().parents[1]/'android-client/app/src/main'
S=R/'java/cm/multicommerce/client'

class JournalPeriodTest(unittest.TestCase):
    def setUp(self):
        source=(S/'LocalCommerce.kt').read_text(encoding='utf-8').split('fun changeLog(',1)[1].split('\n    }',1)[0]
        clause=re.search(r'"EXPORT" -> "([^"]+)"',source)[1]
        self.sql=re.search(r'"(SELECT rowid cursor[^"\n]+LIMIT 51)"',source)[1].replace('$eventFilter',clause)
        self.db=sqlite3.connect(':memory:')
        self.addCleanup(self.db.close)
        self.db.executescript((R/'assets/schema.sql').read_text())
        self.db.execute('PRAGMA foreign_keys=OFF')
        for i in range(1,54):
            self.add(i,'shop','2026-11-25' if i < 53 else '2026-11-26')
        self.add(54,'other','2026-11-25')
        self.add(55,'shop','2026-11-24')
        self.add(56,'shop','2026-11-25','CASH_CLOSED')

    def add(self,i,store,date,event='REPORT_EXPORTED'):
        fields=[row[1] for row in self.db.execute('PRAGMA table_info(audit)')]
        values={'store':store,'at':date+'T23:59:59Z','event':event}
        if getattr(self,'author_fixture',False):
            values['actor']='acct' if i in (1,53,54,55,56) else 'acct-extra'
        if getattr(self,'search_fixture',False) and i in (1,53,54,55,56):
            values.update(object_id='LOT-482',reason='Ecart 5% sur A_B')
        if getattr(self,'object_fixture',False) and i==2:
            values.update(object_id='LOT-482-B',reason='Ecart 5% sur A_B')
        self.db.execute('INSERT INTO audit VALUES('+','.join('?'*len(fields))+')',[values.get(key,str(i)) for key in fields])

    def run_query(self,start,end,cursor=100,term="",author="",object_id=""):
        return [row[0] for row in self.db.execute(self.sql,('shop',str(cursor),start,start,end,end,term,term,term,author,author,object_id,object_id))]

    def test_inclusive_dates_event_and_store(self):
        self.assertEqual(self.run_query('2026-11-25','2026-11-26')[0],53)
        self.assertEqual(self.run_query('2026-11-26','2026-11-26'),[53])
        self.assertEqual(self.run_query('2026-11-25',''),self.run_query('2026-11-25','2026-11-26'))
        self.assertEqual(self.run_query('','2026-11-24'),[55])

    def test_cursor_uses_last_visible_not_lookahead(self):
        results=self.run_query('2026-11-25','2026-11-25')
        self.assertEqual(len(results),51)
        self.assertEqual(self.run_query('2026-11-25','2026-11-25',results[49]),[2,1])
        self.assertEqual(len(self.run_query('2026-11-25','2026-11-25',51)),50)
