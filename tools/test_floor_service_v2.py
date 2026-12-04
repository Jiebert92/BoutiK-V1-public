from pathlib import Path
import subprocess

SRC=Path(__file__).resolve().parents[1]/'android-client/app/src/main/java/cm/multicommerce/client'


def test_collision_and_mixed_capacity_placement(tmp_path):
    test=tmp_path/'FloorCollisionCheck.java'
    test.write_text('''import java.util.*;
import cm.multicommerce.client.*;
public class FloorCollisionCheck {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        var a=FloorCollisionPolicy.box(0,0,180);
        check(a.overlapArea(FloorCollisionPolicy.box(0.1,0.1,200))>0);
        check(a.overlapArea(FloorCollisionPolicy.box(1,1,200))==0);
        check(a.samePosition(FloorCollisionPolicy.box(-1,-1,180)));
        List<FloorCollisionPolicy.Box> occupied=new ArrayList<>();
        for(double side:new double[]{221,227,260,250,221,227}) {
            var pos=FloorCollisionPolicy.firstFree(side,occupied);
            check(pos!=null);
            var b=FloorCollisionPolicy.box(pos[0],pos[1],side);
            for(var prior:occupied)check(prior.overlapArea(b)==0);
            occupied.add(b);
        }
        check(FloorCollisionPolicy.firstFree(600,List.of(FloorCollisionPolicy.box(0,0,600)))==null);
    }
}
''')
    subprocess.run(['javac','-d',str(tmp_path),str(SRC/'FloorCollisionPolicy.java'),str(SRC/'ViewportPolicy.java'),str(test)],check=True)
    subprocess.run(['java','-cp',str(tmp_path),'FloorCollisionCheck'],check=True)


def test_movement_and_generation_guard_before_writes():
    s=(SRC/'LocalCommerce.kt').read_text()
    assert s.index('if(kind=="TABLE")checkFloorPlacement')<s.index('if(before==null)write("INSERT INTO sector_documents')
    batch=s.split('fun generateFloorTables(',1)[1]
    assert batch.index('FloorCollisionPolicy.firstFree')<batch.index('INSERT INTO sector_documents')
    assert 'floorCollisionZone(other)!=zone' in s


def test_service_controls_are_contextual():
    s=(SRC/'FloorPlanScreens.kt').read_text()
    assert 'if(!ui.floorOrganize && !inSelection)' in s
    assert 'Configurer la salle' in s and 'Retour au service' in s
    assert 'session.optString("opened")' in s
    assert 'SalleCounter("Chaises de cette table",draftCapacity,1,24' in (SRC/'SalleStudio.kt').read_text()
