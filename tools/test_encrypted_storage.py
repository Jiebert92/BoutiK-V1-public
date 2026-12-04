"""Real SQLCipher Linux tests of export SQL and file properties, NOT Android execution.
Install the optional test dependency from tools/requirements-encryption-tests.txt.
"""
from pathlib import Path
import unittest,tempfile,sqlite3,hashlib,struct,base64,secrets
try:
 import sqlcipher3 as cipher
except ImportError:
 cipher=None
ROOT=Path(__file__).resolve().parents[1]
ASSETS=ROOT/'android-client/app/src/main/assets'
K=ROOT/'android-client/app/src/main/java/cm/multicommerce/client'

def fingerprint(db):
 h=hashlib.sha256()
 def part(data):h.update(struct.pack('>i',len(data)));h.update(data)
 part(str(db.execute('PRAGMA user_version').fetchone()[0]).encode())
 tables=[]
 for row in db.execute("SELECT type,name,tbl_name,sql FROM sqlite_master WHERE name NOT LIKE 'sqlite_%' ORDER BY type,name"):
  for value in row:part(('<NULL>' if value is None else value).encode())
  if row[0]=='table':tables.append(row[1])
 if db.execute("SELECT count(*) FROM sqlite_master WHERE name='sqlite_sequence'").fetchone()[0]:tables.append('sqlite_sequence')
 for table in sorted(tables):
  part(table.encode());quoted='"'+table.replace('"','""')+'"'
  columns=len(db.execute('PRAGMA table_info('+quoted+')').fetchall())
  for row in db.execute('SELECT * FROM '+quoted+' ORDER BY '+','.join(str(i) for i in range(1,columns+1))):
   h.update(b'\x7f')
   for value in row:
    kind=0 if value is None else 4 if isinstance(value,bytes) else 1 if isinstance(value,int) else 2 if isinstance(value,float) else 3
    h.update(bytes([kind]));part(b'' if value is None else value if isinstance(value,bytes) else str(value).encode())
 return h.digest()

def export(source,target,key):
 db=cipher.connect(str(source))
 try:
  checkpoint=db.execute('PRAGMA wal_checkpoint(TRUNCATE)').fetchone()
  if checkpoint[0]!=0:raise RuntimeError('DATABASE_BUSY')
  if db.execute('PRAGMA journal_mode=DELETE').fetchone()[0].lower()!='delete':raise RuntimeError('DATABASE_BUSY')
  version=db.execute('PRAGMA user_version').fetchone()[0]
  vacuum=db.execute('PRAGMA auto_vacuum').fetchone()[0]
  db.execute('ATTACH DATABASE ? AS encrypted KEY ?',(str(target),key))
  db.execute('PRAGMA encrypted.auto_vacuum='+str(vacuum))
  db.execute('BEGIN EXCLUSIVE')
  expected=fingerprint(db)
  db.execute("SELECT sqlcipher_export('encrypted')").fetchall()
  db.execute('PRAGMA encrypted.user_version='+str(version));db.commit()
  db.execute('DETACH DATABASE encrypted')
 finally:db.close()
 copy=cipher.connect(str(target))
 try:
  copy.execute("PRAGMA key='"+key+"'")
  if copy.execute('PRAGMA integrity_check').fetchall()!=[('ok',)]:raise RuntimeError('INTEGRITY')
  if copy.execute('PRAGMA cipher_integrity_check').fetchall():raise RuntimeError('CIPHER_INTEGRITY')
  if copy.execute('PRAGMA foreign_key_check').fetchall():raise RuntimeError('FOREIGN_KEY')
  if fingerprint(copy)!=expected:raise RuntimeError('DATABASE_COPY_MISMATCH')
 finally:copy.close()
 return expected

@unittest.skipIf(cipher is None,'Optional native Linux SQLCipher dependency unavailable; not a passed encryption test')
class RealSqlCipherTests(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory();self.root=Path(self.tmp.name)
  self.old=self.root/'old.db';self.target=self.root/'old.db.enc'
  self.key=base64.b64encode(secrets.token_bytes(32)).decode()
 def tearDown(self):self.tmp.cleanup()
 def create(self,schemas,version):
  db=sqlite3.connect(self.old)
  for schema in schemas:db.executescript((ASSETS/schema).read_text())
  db.execute('PRAGMA user_version='+str(version));db.commit();return db
 def opened(self):
  db=cipher.connect(str(self.target));db.execute("PRAGMA key='"+self.key+"'");return db
 def test_access_schema_and_owner_data_preserved(self):
  db=self.create(['access_schema.sql'],4)
  db.execute("INSERT INTO companies VALUES('co','Boutique test')")
  db.execute("INSERT INTO stores VALUES('s','co','Magasin test','TST',0)")
  db.execute("INSERT INTO roles VALUES('OWNER','Propriétaire','[]')")
  db.execute("INSERT INTO users(id,login,name,enabled,salt,verifier,iterations) VALUES('u','owner','Test',1,'salt-test','verifier-test',600000)")
  db.execute("INSERT INTO memberships VALUES('u','s','OWNER')")
  db.execute("INSERT INTO settings VALUES('owner','u')")
  db.execute("INSERT INTO owner_recovery VALUES('u','digest-test',100,1000,NULL,0,0)")
  db.commit();before=fingerprint(db);db.close()
  self.assertEqual(before,export(self.old,self.target,self.key))
  db=self.opened();self.assertEqual(('owner','verifier-test'),db.execute('SELECT login,verifier FROM users').fetchone());db.close()
 def test_all_commercial_schema_objects_preserved(self):
  db=self.create(['schema.sql','cash_schema.sql','accounts_schema.sql','inventory_schema.sql'],3)
  before=fingerprint(db);db.close();self.assertEqual(before,export(self.old,self.target,self.key))
 def test_plain_sqlite_cannot_read_encrypted_file(self):
  db=self.create(['access_schema.sql'],4);db.close();export(self.old,self.target,self.key)
  db=sqlite3.connect(self.target)
  try:
   with self.assertRaises(sqlite3.DatabaseError):db.execute('SELECT * FROM sqlite_master').fetchall()
  finally:db.close()
  self.assertNotEqual(b'SQLite format 3\x00',self.target.read_bytes()[:16])
 def test_wrong_key_fails_without_altering_file(self):
  db=self.create(['access_schema.sql'],4);db.close();export(self.old,self.target,self.key)
  before=self.target.read_bytes();db=cipher.connect(str(self.target));db.execute("PRAGMA key='wrong-test-key'")
  try:
   with self.assertRaises(cipher.DatabaseError):db.execute('SELECT * FROM sqlite_master').fetchall()
  finally:db.close()
  self.assertEqual(before,self.target.read_bytes())
 def test_export_preserves_original_until_explicit_commit(self):
  db=self.create(['access_schema.sql'],4);db.close();export(self.old,self.target,self.key)
  self.assertTrue(self.old.exists());self.assertTrue(self.target.exists())
 def test_export_copies_trigger_index_blob_and_sequence(self):
  db=sqlite3.connect(self.old);db.executescript("CREATE TABLE sample(id INTEGER PRIMARY KEY AUTOINCREMENT,v TEXT,b BLOB); CREATE INDEX ix ON sample(v); CREATE TABLE audit(v TEXT); CREATE TRIGGER tr AFTER INSERT ON sample BEGIN INSERT INTO audit VALUES(new.v); END; INSERT INTO sample(v,b) VALUES('Échantillon',X'0001FF'); PRAGMA user_version=7;")
  before=fingerprint(db);db.close();self.assertEqual(before,export(self.old,self.target,self.key))
  db=self.opened();self.assertEqual((b'\x00\x01\xff',),db.execute('SELECT b FROM sample').fetchone());db.close()
 def test_committed_wal_data_is_included(self):
  db=self.create(['access_schema.sql'],4);db.execute('PRAGMA journal_mode=WAL')
  db.execute("INSERT INTO companies VALUES('co','Données WAL test')");db.commit()
  export(self.old,self.target,self.key)
  copy=self.opened();self.assertEqual(('Données WAL test',),copy.execute('SELECT name FROM companies').fetchone());copy.close();db.close()
 def test_version_is_explicitly_preserved(self):
  db=self.create(['access_schema.sql'],2);db.close();export(self.old,self.target,self.key)
  db=self.opened();self.assertEqual(2,db.execute('PRAGMA user_version').fetchone()[0]);db.close()
 def test_independent_databases_use_different_ciphertext(self):
  db=self.create(['access_schema.sql'],4);db.close();export(self.old,self.target,self.key)
  other=self.root/'other.enc';export(self.old,other,base64.b64encode(secrets.token_bytes(32)).decode())
  self.assertNotEqual(self.target.read_bytes(),other.read_bytes())
 def test_corruption_is_detected(self):
  db=self.create(['access_schema.sql'],4);db.close();export(self.old,self.target,self.key)
  data=bytearray(self.target.read_bytes());data[-50]^=0x40;self.target.write_bytes(data)
  db=self.opened()
  try:self.assertTrue(db.execute('PRAGMA cipher_integrity_check').fetchall())
  finally:db.close()

class EncryptedStorageWiringTests(unittest.TestCase):
 def test_both_databases_use_encrypted_helper(self):
  for name in ['LocalCommerce.kt','SecurityRepository.kt']:
   text=(K/name).read_text();self.assertIn('EncryptedOpenHelper(',text)
   self.assertNotIn('import android.database.sqlite.SQLiteDatabase',text)
 def test_no_destructive_default_handler(self):
  text=(K/'EncryptedStorage.kt').read_text();self.assertIn('DATABASE_CORRUPT_PRESERVED',text)
  self.assertIn('EncryptedStorage.preserveOnCorruption',text)
 def test_verify_precedes_commit_and_legacy_cleanup(self):
  text=(K/'EncryptedStorage.kt').read_text().split('} else if(legacy.exists())',1)[1]
  self.assertLess(text.index('DATABASE_COPY_MISMATCH'),text.index('atomicWrite(marker.baseFile'))
  self.assertLess(text.index('atomicWrite(marker.baseFile'),text.index('removeLegacy(legacy)'))
 def test_missing_key_or_file_never_regenerated(self):
  text=(K/'EncryptedStorage.kt').read_text()
  self.assertIn('check(!targetExists) {"DATABASE_KEY_MISSING"}',text)
  self.assertIn('check(!committed || target.exists()) {"DATABASE_FILE_MISSING"}',text)
 def test_no_backup_for_key_envelopes(self):
  self.assertIn('context.noBackupFilesDir',(K/'EncryptedStorage.kt').read_text())
  self.assertIn('android:allowBackup="false"',(ROOT/'android-client/app/src/main/AndroidManifest.xml').read_text())
if __name__=='__main__':unittest.main()
