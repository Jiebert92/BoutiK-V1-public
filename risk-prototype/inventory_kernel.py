"""Isolated reference implementation; not Android execution. Uses the shared inventory schema."""
from kernel import Kernel,require,integer,text,canonical,date
from pathlib import Path
import json
class InventoryKernel(Kernel):
 def __init__(self,*args,**kw):
  super().__init__(*args,**kw);self.db.executescript(Path(__file__).with_name('inventory_schema.sql').read_text())
 def revision(self,store,sid):return self.one('SELECT COALESCE(MAX(rowid),0) r FROM movements WHERE store=? AND supply=?',(store,sid))['r']
 def inventory(self,a,store,id):
  self.authorize(a,store,'stock.count');row=self.one('SELECT * FROM inventory_sessions WHERE id=? AND store=? AND actor=?',(id,store,a.id))
  require(row is not None,'INVENTORY_UNKNOWN_OR_FORBIDDEN');result=dict(row);result['lines']=json.loads(result.pop('payload'));return result
 def inventory_review(self,a,store,id):
  # Read-only snapshot for the isolated reference implementation.
  self.db.execute('BEGIN')
  try:
   inv=self.inventory(a,store,id);missing=conflicts=changed=unchanged=expired=0
   for line in inv['lines']:
    sid=line['supply'];current=self.stock(sid);revision=self.revision(store,sid)
    conflict=revision!=line['movementRevision'] or current!=line['expected']
    delta=None if line['counted'] is None else line['counted']-line['expected']
    expiry=self.get_supply(sid,store)['expiry']
    blocked=delta is not None and delta>0 and bool(expiry) and date.fromisoformat(expiry)<self.today()
    line.update(currentAvailable=current,currentMovementRevision=revision,stockChanged=conflict,difference=delta,expiredSurplus=blocked)
    if delta is None:missing+=1
    elif delta==0:unchanged+=1
    else:changed+=1
    conflicts+=int(conflict);expired+=int(blocked)
   inv['review']=dict(missing=missing,conflicts=conflicts,changed=changed,unchanged=unchanged,expiredSurplus=expired,ready=inv['status']=='DRAFT' and bool(inv['lines']) and missing==conflicts==expired==0)
   self.db.execute('COMMIT');return inv
  except BaseException:
   self.db.execute('ROLLBACK');raise
 def start_inventory(self,a,store,op,id,title,ids):
  text(id);text(title);require(1<=len(ids)<=100 and len(set(ids))==len(ids),'INVENTORY_SCOPE_INVALID')
  def work(at):
   lines=[]
   for sid in ids:
    item=self.get_supply(sid,store)
    lines.append(dict(supply=sid,name=item['name'],unit=item['unit'],expected=self.stock(sid),movementRevision=self.revision(store,sid),counted=None,reason=''))
   self.db.execute('INSERT INTO inventory_sessions VALUES(?,?,?,?,?,?,?,?,?,?)',(id,store,a.id,title,'DRAFT',canonical(lines),0,at,at,None))
   self.log(a,store,op,at,id,'INVENTORY_STARTED',title,{},dict(lines=len(lines)));return dict(inventory=id)
  return self.execute(a,store,'stock.count',op,['INVENTORY_START',id,title,ids],work)
 def editable(self,a,store,id,revision):
  inv=self.inventory(a,store,id);require(inv['status']=='DRAFT','INVENTORY_CLOSED');require(inv['revision']==revision,'INVENTORY_DRAFT_CHANGED');return inv
 def save_line(self,a,store,op,id,revision,sid,counted,reason):
  integer(counted);integer(revision);text(reason)
  def work(at):
   inv=self.editable(a,store,id,revision);line=next((x for x in inv['lines'] if x['supply']==sid),None);require(line is not None,'INVENTORY_LINE_UNKNOWN')
   before=dict(counted=line['counted'],reason=line['reason']);line.update(counted=counted,reason=reason)
   self.db.execute('UPDATE inventory_sessions SET payload=?,revision=revision+1,updated=? WHERE id=?',(canonical(inv['lines']),at,id))
   self.log(a,store,op,at,id,'INVENTORY_LINE_SAVED',reason,before,dict(supply=sid,counted=counted));return dict(inventory=id,revision=revision+1)
  return self.execute(a,store,'stock.count',op,['INVENTORY_LINE',id,revision,sid,counted,reason],work)
 def refresh_line(self,a,store,op,id,revision,sid):
  integer(revision)
  def work(at):
   inv=self.editable(a,store,id,revision);self.get_supply(sid,store);line=next((x for x in inv['lines'] if x['supply']==sid),None);require(line is not None,'INVENTORY_LINE_UNKNOWN');before=dict(line)
   line.update(expected=self.stock(sid),movementRevision=self.revision(store,sid),counted=None,reason='')
   self.db.execute('UPDATE inventory_sessions SET payload=?,revision=revision+1,updated=? WHERE id=?',(canonical(inv['lines']),at,id))
   self.log(a,store,op,at,id,'INVENTORY_LINE_REFRESHED','Recomptage requis',before,line);return dict(inventory=id)
  return self.execute(a,store,'stock.count',op,['INVENTORY_REFRESH',id,revision,sid],work)
 def finish_inventory(self,a,store,op,id,revision,cancel,reason,fail_after_move=False):
  integer(revision);text(reason);require(type(cancel) is bool,'INVALID_CANCEL')
  def work(at):
   inv=self.editable(a,store,id,revision);lines=inv['lines']
   if not cancel:
    require(bool(lines),'INVENTORY_SCOPE_INVALID')
    for line in lines:
     require(line['counted'] is not None,'INVENTORY_INCOMPLETE');integer(line['counted']);text(line['reason']);sid=line['supply'];item=self.get_supply(sid,store)
     require(self.revision(store,sid)==line['movementRevision'] and self.stock(sid)==line['expected'],'INVENTORY_STOCK_CHANGED')
     if line['counted']>line['expected']:require(not item['expiry'] or date.fromisoformat(item['expiry'])>=self.today(),'EXPIRED_NOT_SELLABLE')
    for line in lines:
     delta=line['counted']-line['expected']
     if delta:self.move(op,store,line['supply'],'AVAILABLE',delta,line['reason'])
     require(not fail_after_move,'TEST_FAILURE_INVENTORY')
   status='CANCELLED' if cancel else 'VALIDATED'
   self.db.execute('UPDATE inventory_sessions SET status=?,revision=revision+1,updated=?,closed_op=? WHERE id=?',(status,at,op,id))
   result=dict(inventory=id,status=status,lines=len(lines));self.log(a,store,op,at,id,'INVENTORY_CANCELLED' if cancel else 'INVENTORY_VALIDATED',reason,dict(status='DRAFT'),result);return result
  return self.execute(a,store,'stock.count',op,['INVENTORY_FINISH',id,revision,cancel,reason],work)
