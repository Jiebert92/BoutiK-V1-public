ALTER TABLE employee_profiles ADD COLUMN job_title TEXT NOT NULL DEFAULT '';
ALTER TABLE employee_profiles ADD COLUMN trial_end TEXT NOT NULL DEFAULT '';
ALTER TABLE employee_profiles ADD COLUMN phone TEXT NOT NULL DEFAULT '';
CREATE TABLE IF NOT EXISTS employee_id_documents(id TEXT PRIMARY KEY,user TEXT NOT NULL REFERENCES users(id),type TEXT NOT NULL,type_label TEXT NOT NULL DEFAULT '',number TEXT NOT NULL DEFAULT '',issue_date TEXT NOT NULL DEFAULT '',expiry_date TEXT NOT NULL DEFAULT '',document_id TEXT NOT NULL DEFAULT '',mime TEXT NOT NULL DEFAULT '',added_at TEXT NOT NULL DEFAULT '');
CREATE TABLE IF NOT EXISTS employee_emergency_contacts(id TEXT PRIMARY KEY,user TEXT NOT NULL REFERENCES users(id),name TEXT NOT NULL,relation TEXT NOT NULL DEFAULT '',phone TEXT NOT NULL DEFAULT '',sort_order INTEGER NOT NULL DEFAULT 0);
INSERT OR IGNORE INTO employee_id_documents(id,user,type,type_label,number,issue_date,expiry_date,document_id,mime,added_at) SELECT user||':doc1',user,id_type,id_type,id_number,'',id_expiry,'','', '' FROM employee_profiles WHERE id_type<>'' OR id_number<>'' OR id_expiry<>'';
INSERT OR IGNORE INTO employee_emergency_contacts(id,user,name,relation,phone,sort_order) SELECT user||':ec1',user,emergency_name,'',emergency_phone,0 FROM employee_profiles WHERE emergency_name<>'' OR emergency_phone<>'';
