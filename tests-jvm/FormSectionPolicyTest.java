package cm.multicommerce.client;
import java.util.*;
public final class FormSectionPolicyTest {
 static int assertions=0;
 static void check(boolean ok) {assertions++;if(!ok)throw new AssertionError("section assertion "+assertions);}
 public static void main(String[] args) {
  check(FormSectionPolicy.section("Téléphone").equals("Coordonnées et localisation"));
  check(FormSectionPolicy.section("Quantité").equals("Quantités et conditionnements"));
  check(FormSectionPolicy.section("Montant payé").equals("Montants et règlement"));
  check(FormSectionPolicy.section("Date de livraison").equals("Dates et suivi"));
  check(FormSectionPolicy.section("Motif").equals("Notes et traçabilité"));
  check(FormSectionPolicy.section("Mot de passe").equals("Accès et sécurité"));
  check(FormSectionPolicy.groups(Collections.emptyList(),Collections.emptyList()).isEmpty());
  List<String> labels=Arrays.asList("Produit A","Quantité A","Péremption A","Produit B","Quantité B","Péremption B");
  List<Integer> ids=Arrays.asList(0,1,2,3,4,5);
  List<Integer> flattened=new ArrayList<>();
  for(FormSectionPolicy.Section section:FormSectionPolicy.groups(labels,ids))flattened.addAll(section.indices);
  check(flattened.equals(ids));
  boolean denied=false;try {FormSectionPolicy.groups(labels,Arrays.asList(0,0));}catch(IllegalArgumentException e){denied=true;}check(denied);
  denied=false;try {FormSectionPolicy.groups(labels,Arrays.asList(6));}catch(IllegalArgumentException e){denied=true;}check(denied);
  Random random=new Random(42);
  String[] names={"Nom","Montant","Quantité","Date","Motif","Téléphone"};
  for(int n=0;n<2000;n++) {
   List<String> fields=new ArrayList<>();List<Integer> visible=new ArrayList<>();
   int size=random.nextInt(31);
   for(int i=0;i<size;i++){fields.add(names[random.nextInt(names.length)]);if(random.nextBoolean())visible.add(i);}
   List<Integer> actual=new ArrayList<>();
   for(FormSectionPolicy.Section section:FormSectionPolicy.groups(fields,visible)) {
    check(!section.indices.isEmpty());for(int i:section.indices){check(section.title.equals(FormSectionPolicy.section(fields.get(i))));actual.add(i);}
   }
   check(actual.equals(visible));
  }
  System.out.println("PASS "+assertions+" production form section assertions");
 }
}
