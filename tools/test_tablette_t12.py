from pathlib import Path
import subprocess
import xml.etree.ElementTree as ET

ROOT=Path(__file__).resolve().parents[1]
MAIN=ROOT/'android-client/app/src/main'
SRC=MAIN/'java/cm/multicommerce/client'


def test_adaptive_geometry_on_jvm(tmp_path):
    p=tmp_path/'TabletT12Probe.java'
    p.write_text('''import cm.multicommerce.client.ViewportPolicy;
public class TabletT12Probe {
 static void eq(int a,int b){if(a!=b)throw new AssertionError(a+" != "+b);}
 public static void main(String[] args){
  eq(ViewportPolicy.railWidth(390,800,1),0);
  eq(ViewportPolicy.railWidth(800,1200,1),96);
  eq(ViewportPolicy.railWidth(1280,800,1),208);
  eq(ViewportPolicy.railWidth(1280,800,1.8),96);
  eq(ViewportPolicy.railWidth(700,900,1.8),0);
  eq(ViewportPolicy.railWidth(1280,350,1),0);
  eq(ViewportPolicy.railWidth(599,800,1),0);
  eq(ViewportPolicy.railWidth(600,800,1),96);
  eq(ViewportPolicy.railWidth(Double.NaN,800,1),0);
  eq(ViewportPolicy.metricColumns(290,1,2),1);
  eq(ViewportPolicy.metricColumns(316,1,2),2);
  eq(ViewportPolicy.metricColumns(708,1,2),2);
  eq(ViewportPolicy.metricColumns(900,1,4),4);
  eq(ViewportPolicy.metricColumns(594,1.8,4),2);
  eq(ViewportPolicy.metricColumns(300,2,4),1);
  if(!ViewportPolicy.twoPanels(1280-208,660,1))throw new AssertionError("wide");
  if(ViewportPolicy.twoPanels(1100-208,660,1))throw new AssertionError("rail counted as content");
  if(ViewportPolicy.twoPanels(1200,370,1))throw new AssertionError("keyboard height");
  if(ViewportPolicy.twoPanels(1200,600,1.8))throw new AssertionError("large text");
 }
}''')
    subprocess.run(['javac','--release','17','-d',str(tmp_path),str(SRC/'ViewportPolicy.java'),str(p)],check=True)
    subprocess.run(['java','-cp',str(tmp_path),'TabletT12Probe'],check=True)


def test_shell_and_manifest_preserve_rotation_path():
    a='{http://schemas.android.com/apk/res/android}'
    activity=next(x for x in ET.parse(MAIN/'AndroidManifest.xml').iter('activity') if x.get(a+'name')=='.MainActivity')
    assert set(activity.get(a+'configChanges').split('|'))=={'orientation','screenSize','smallestScreenSize','screenLayout'}
    assert not activity.get(a+'screenOrientation')
    s=(SRC/'OpalineComponents.kt').read_text()
    assert 'labelled=labelledRail' in s and '.width(railWidth)' in s
    assert 'BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().imePadding())' in s
    assert 'LocalOpalineWindowWidth provides maxWidth,LocalOpalineWindowHeight provides maxHeight' in s
    assert 'content=content' in s and 'ModePolicy.pageVisible(item.page' in s


def test_grid_equalizes_untruncated_labels():
    s=(SRC/'OpalineComponents.kt').read_text();g=(SRC/'DashboardScreens.kt').read_text()
    assert s.count('height(IntrinsicSize.Min)')>=2 and 'height(IntrinsicSize.Min)' in g
    assert 'Modifier.weight(1f).fillMaxHeight().heightIn' in s
    assert 'DashboardMetric(value, label, icon, Modifier.weight(1f).fillMaxHeight())' in g
    assert 'metrics.chunked(columns)' in g and 'ViewportPolicy.metricColumns(width,font' in g
