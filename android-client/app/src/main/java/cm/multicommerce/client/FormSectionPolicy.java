package cm.multicommerce.client;

import java.text.Normalizer;
import java.util.*;

/** Presentation only: original field indices, validators and persistence callbacks remain unchanged. */
public final class FormSectionPolicy {
    private FormSectionPolicy() {}
    public static String section(String label) {
        String s=Normalizer.normalize(label==null?"":label,Normalizer.Form.NFD)
            .replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);
        if(has(s,"motif","raison","remarque","note","commentaire","justification"))return "Notes et traçabilité";
        if(has(s,"telephone","courriel","email","adresse","pays","ville","contact","personne-ressource"))return "Coordonnées et localisation";
        if(has(s,"date","periode","horizon","debut","fin de","echeance","livraison","peremption","delai","mois","annee"))return "Dates et suivi";
        if(has(s,"montant","prix","cout","taux","monnaie","devise","paiement","reglement","acompte","remise","marge","charge","frais","solde","budget","taxe"))return "Montants et règlement";
        if(has(s,"quantite","unite","conditionnement","numerateur","denominateur","poids","volume","capacite","stock","mesure","format"))return "Quantités et conditionnements";
        if(has(s,"permission","role","profil","mot de passe","phrase de passe","confirmation","code pin"))return "Accès et sécurité";
        return "Identification et choix";
    }
    private static boolean has(String text,String... words) {
        for(String word:words)if(java.util.regex.Pattern.compile("(^|[^a-z0-9])"+java.util.regex.Pattern.quote(word)+"s?($|[^a-z0-9])").matcher(text).find())return true;
        return false;
    }
    public static final class Section {
        public final String title;
        public final List<Integer> indices=new ArrayList<>();
        Section(String title) {this.title=title;}
    }
    /** Contiguous groups preserve product/quantity/date adjacency and all original indices. */
    public static List<Section> groups(List<String> labels,List<Integer> visible) {
        Objects.requireNonNull(labels);Objects.requireNonNull(visible);
        List<Section> result=new ArrayList<>();Set<Integer> seen=new HashSet<>();
        for(Integer index:visible) {
            if(index==null || index<0 || index>=labels.size() || !seen.add(index))throw new IllegalArgumentException("FORM_INDEX_INVALID");
            String title=section(labels.get(index));
            if(result.isEmpty() || !result.get(result.size()-1).title.equals(title))result.add(new Section(title));
            result.get(result.size()-1).indices.add(index);
        }
        return result;
    }
}
