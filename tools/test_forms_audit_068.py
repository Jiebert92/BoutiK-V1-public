from pathlib import Path
import re,sqlite3
ROOT=Path(__file__).resolve().parents[1]/'android-client/app/src/main'
SRC=ROOT/'java/cm/multicommerce/client'
def text(n):return (SRC/n).read_text(encoding='utf-8')
def test_shared_selector_keeps_action_and_selected_label():
 s=text('CatalogScreens.kt').split('fun CatalogChoice',1)[1].split('fun CatalogPaged',1)[0]
 assert all(x in s for x in ('?: "Choisir"','Text(selectedLabel?.takeIf','if(canCreate)OutlinedButton','onValue(picked.first)'))
def test_discard_sql_is_scoped_and_confirmation_is_journaled_without_payload():
 s=text('LocalCommerce.kt').split('fun discardSupplyDraft',1)[1].split('fun saveSupplyJourney',1)[0]
 assert all(x in s for x in ('discard-supply:$operation','command("buy.write"','SUPPLY_DRAFT_DISCARDED','previous["operation"]==operation','SupplyCheckpoint.clearProof'))
 assert 'SELECT payload' not in s and 'SUPPLY_DRAFT_DISCARD' in text('LicensePolicy.kt')
 sql=re.search(r'"(DELETE FROM supply_journey_drafts[^"\n]+)"',s)[1]
 db=sqlite3.connect(':memory:');schema=(ROOT/'assets/integrity_b12_schema.sql').read_text();db.execute(next(l for l in schema.splitlines() if l.startswith('CREATE TABLE IF NOT EXISTS supply_journey_drafts(')))
 for scope in [('A','u','ORDER','x'),('B','u','ORDER','x'),('A','v','ORDER','x'),('A','u','DIRECT','y')]:db.execute('INSERT INTO supply_journey_drafts VALUES(?,?,?,?,?,?)',(*scope,'{}','date'))
 db.execute(sql,('A','u','ORDER','x'));assert db.execute('SELECT count(*) FROM supply_journey_drafts').fetchone()==(3,)
def test_transfer_display_does_not_change_destination_command():
 s=text('TransferDraft.kt');assert 'JourneyActions' in s and 'draft.destinationLabel' in s and 'STOCK_TRANSFER_UNIT_MISMATCH' in s
 assert 'repo.requestStockTransfer(op,id,destination,fees,entries,reason)' in text('StockScreens.kt')
