from pathlib import Path
import unittest,tempfile,sqlite3
from test_encrypted_storage import cipher,export
ROOT=Path(__file__).resolve().parents[1]
A=ROOT/'android-client/app/src/main/assets'
@unittest.skipIf(cipher is None,'Native Linux SQLCipher dependency unavailable; not a passed encryption test')
class CatalogEncryptedMigrationTests(unittest.TestCase):
 def migrate(self,version):
  with tempfile.TemporaryDirectory() as tmp:
   old=Path(tmp)/'old.db';target=Path(tmp)/'encrypted.db'
   db=sqlite3.connect(old)
   names=['schema.sql','cash_schema.sql']+(['accounts_schema.sql'] if version>=2 else [])+(['inventory_schema.sql'] if version>=3 else [])
   for name in names:db.executescript((A/name).read_text())
   db.execute("INSERT INTO products VALUES('p','Produit historique','piece',125)")
   db.execute("INSERT INTO lots VALUES('lot','store')")
   db.execute("INSERT INTO supplies VALUES('s','lot','p','Fournisseur libre','FACT','2 cartons + 3 unités','origine',27000,NULL)")
   db.execute('PRAGMA user_version='+str(version));db.commit()
   original=db.execute('SELECT * FROM supplies').fetchall();db.close()
   export(old,target,'migration-test-key')
   db=cipher.connect(str(target));db.execute("PRAGMA key='migration-test-key'");db.execute('PRAGMA foreign_keys=ON')
   missing=(['accounts_schema.sql'] if version<2 else [])+(['inventory_schema.sql'] if version<3 else [])+['catalog_schema.sql','catalog_backfill.sql']
   db.execute('BEGIN EXCLUSIVE')
   try:
    for name in missing:
     for line in (A/name).read_text().splitlines():
      line=line.strip()
      if line and not line.startswith('--') and not line.startswith('PRAGMA'):db.execute(line)
    db.execute('PRAGMA user_version=4');db.commit()
   except:db.rollback();raise
   self.assertEqual(original,db.execute('SELECT * FROM supplies').fetchall())
   self.assertEqual([('p','','{}')],db.execute('SELECT product,variant_key,attributes FROM catalog_items').fetchall())
   self.assertEqual([('piece',1,1)],db.execute('SELECT label,numerator,denominator FROM catalog_packaging').fetchall())
   self.assertEqual(0,db.execute('SELECT count(*) FROM supplier_directory').fetchone()[0])
   self.assertEqual(4,db.execute('PRAGMA user_version').fetchone()[0])
   self.assertEqual([('ok',)],db.execute('PRAGMA integrity_check').fetchall())
   self.assertEqual([],db.execute('PRAGMA foreign_key_check').fetchall());db.close()
   self.assertNotEqual(b'SQLite format 3\x00',target.read_bytes()[:16])
 def test_v1_encrypted_upgrade_to_v4(self):self.migrate(1)
 def test_v2_encrypted_upgrade_to_v4(self):self.migrate(2)
 def test_v3_encrypted_upgrade_to_v4(self):self.migrate(3)
 def test_new_v4_schema_is_sqlcipher_compatible(self):
  db=cipher.connect(':memory:');db.execute("PRAGMA key='fresh-test-key'");db.execute('PRAGMA foreign_keys=ON')
  try:
   for name in ['schema.sql','cash_schema.sql','accounts_schema.sql','inventory_schema.sql','catalog_schema.sql']:db.executescript((A/name).read_text())
   self.assertEqual([('ok',)],db.execute('PRAGMA integrity_check').fetchall())
  finally:db.close()
if __name__=='__main__':unittest.main()
