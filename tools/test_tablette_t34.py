from pathlib import Path
import subprocess

K=next(Path('android-client').rglob('ViewportPolicy.java')).parent

def test_phone_portrait_landscape_and_tablet_thresholds(tmp_path):
    p=tmp_path/'Probe.java'
    p.write_text('''import cm.multicommerce.client.ViewportPolicy;
public class Probe {
 static void check(int e,double w,double h,double f,double s) {
  int result=ViewportPolicy.workbench(w,h,f,s);
  if(result!=e)throw new AssertionError(w+" x "+h+" mode "+result+" expected "+e);
 }
 public static void main(String[] args) {
  check(0,390,780,1,390); check(0,920,450,1,450); check(0,1000,600,1,599);
  check(0,559,750,1,600); check(1,560,750,1,600); check(1,704,1000,1,800);
  check(1,899,700,1,800); check(2,900,700,1,800); check(2,1072,620,1.4,800);
  check(0,1072,410,1,800); check(1,1072,460,1,800); check(0,1072,650,1.8,800);
  check(0,Double.NaN,600,1,800);
 }
}''')
    subprocess.run(['javac','--release','17','-d',str(tmp_path),str(K/'ViewportPolicy.java'),str(p)],check=True)
    subprocess.run(['java','-cp',str(tmp_path),'Probe'],check=True)

def test_existing_editor_submissions_have_single_implementation():
    v=(K/'VariantVisualBuilder.kt').read_text();s=(K/'SupplyJourney.kt').read_text()
    assert v.count('onVariants(combinations.map(::VisualVariantDraft))')==1
    assert 'confirmButton=confirm,dismissButton=dismiss' in v and 'actions={dismiss();confirm()}' in v
    assert 'if(!split) combinationRows()' in v and 'height(IntrinsicSize.Min)' in v
    assert s.count('repo.saveSupplyJourney(')==1 and s.count('articleFields()')==2
    assert 'if(!inlineArticle && d.lineEditor' in s and '!d.lineEditor && !proofBusy && !proofPicking' in s

def test_list_details_reuse_existing_actions_and_fallback():
    s=(K/'CatalogScreens.kt').read_text();t=(K/'StockScreens.kt').read_text();a=(K/'TabletWorkbench.kt').read_text()
    assert s.count('TabletListDetail(workbench,')==3
    assert 'tab=2;ui.purchaseSelected=lineId' in s
    assert 'TabletListDetail(transferMode,' in t and 'TabletListDetail(inventoryMode,' in t
    assert 'else {transferList();transferDetail()}' in t
    assert 'else if(selected)detail() else list()' in a
