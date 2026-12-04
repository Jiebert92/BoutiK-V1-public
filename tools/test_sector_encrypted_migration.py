from pathlib import Path
import unittest,tempfile,sqlite3
from test_encrypted_storage import cipher,export
ROOT=Path(__file__).resolve().parents[1];A=ROOT/'android-client/app/src/main/assets'
@unittest.skipIf(cipher is None,'Native Linux SQLCipher dependency missing; not a passed encryption test')
class SectorEncryptedMigrationTests(unittest.TestCase):
 def migrate(self,version):
  with tempfile.TemporaryDirectory() as tmp:
   old=Path(tmp)/'old';target=Path(tmp)/'encrypted';db=sqlite3.connect(old)
   files=['schema.sql','cash_schema.sql']+(['accounts_schema.sql'] if version>=2 else [])+(['inventory_schema.sql'] if version>=3 else [])+(['catalog_schema.sql'] if version>=4 else [])+(['cost_schema.sql'] if version>=5 else [])+(['stock_schema.sql'] if version>=6 else [])+(['commercial_schema.sql'] if version>=7 else [])
   for name in files:db.executescript((A/name).read_text())
   db.execute("INSERT INTO products VALUES('p','Historique','piece',100)");db.execute("INSERT INTO lots VALUES('lot','store')");db.execute("INSERT INTO supplies VALUES('s','lot','p','F','F','2 cartons + 3 unités','origine',27000,NULL)")
   if version>=4:db.executescript((A/'catalog_backfill.sql').read_text())
   before=db.execute('SELECT * FROM supplies').fetchall();db.execute('PRAGMA user_version='+str(version));db.commit();db.close();export(old,target,'cost-migration-test-key')
   db=cipher.connect(str(target));db.execute("PRAGMA key='cost-migration-test-key'");db.execute('PRAGMA foreign_keys=ON');db.execute('BEGIN EXCLUSIVE')
   missing=(['accounts_schema.sql'] if version<2 else [])+(['inventory_schema.sql'] if version<3 else [])+(['catalog_schema.sql','catalog_backfill.sql'] if version<4 else [])+(['cost_schema.sql'] if version<5 else [])+(['stock_schema.sql'] if version<6 else [])+(['commercial_schema.sql'] if version<7 else [])+['sector_schema.sql']
   try:
    for name in missing:
     for line in (A/name).read_text().splitlines():
      line=line.strip()
      if line and not line.startswith(('--','PRAGMA')):db.execute(line)
    db.execute('PRAGMA user_version=8');db.commit()
   except:db.rollback();raise
   self.assertEqual(before,db.execute('SELECT * FROM supplies').fetchall());self.assertEqual(8,db.execute('PRAGMA user_version').fetchone()[0]);self.assertEqual([],db.execute('PRAGMA foreign_key_check').fetchall());self.assertEqual([('ok',)],db.execute('PRAGMA integrity_check').fetchall());self.assertEqual(0,db.execute('SELECT COUNT(*) FROM cost_sources').fetchone()[0]);db.close()
 def test_v1_to_v8(self):self.migrate(1)
 def test_v2_to_v8(self):self.migrate(2)
 def test_v3_to_v8(self):self.migrate(3)
 def test_v4_to_v8(self):self.migrate(4)
 def test_v5_to_v8(self):self.migrate(5)
 def test_v6_to_v8(self):self.migrate(6)
 def test_v7_to_v8(self):self.migrate(7)
if __name__=='__main__':unittest.main()
