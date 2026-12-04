package cm.multicommerce.client

import org.json.JSONObject

/**
 * Refonte, Chantier 2 ter (demande de Steve, 22 nov. 2026) —
 * « AUCUN PRODUIT SANS IMAGE ». Bibliothèque de miniatures pré-chargées
 * par TYPE de produit : les objets du quotidien des 5 métiers (pantalon,
 * chemise, verre, cuillère, fourchette, cuir, plats…), quel que soit le
 * niveau de rangement dans l'application (catégorie, sous-catégorie —
 * le modèle de données range les produits par famille → catégorie en
 * arbre). Chaque image vit dans res/drawable-nodpi/thumb_<slug>.webp,
 * style cartoon plat de la maison, un seul objet, aucun texte.
 *
 * CHAÎNE DE REPLI des emplacements photo, partout où l'image d'un
 * produit s'affiche : (1) la vraie photo du produit (VF-5) ; (2) la
 * miniature du niveau le plus fin du produit — sa catégorie, sinon sa
 * catégorie parente, etc. ; (3) le repère BoutiK, en dernier recours
 * seulement. Jamais un emplacement blanc.
 *
 * L'association d'un niveau de rangement à une miniature vient, par
 * ordre : du CHOIX EXPLICITE du commerçant, persisté avec la catégorie
 * (colonne « thumb », base commerce v16 — voir LocalCommerce.saveCategory) ;
 * sinon du DÉFAUT ci-dessous pour les catégories de départ (seed:…) ;
 * sinon du niveau parent. Le sélecteur de miniature des formulaires de
 * catégorie propose toute la bibliothèque, plus « Automatique » (aucun
 * choix explicite).
 */
data class ThumbEntry(val slug: String,val label: String,val resId: Int)

object ProductThumbs {
    val entries: List<ThumbEntry> = listOf(
        // Bar & restaurant — boissons et table
        ThumbEntry("biere","Bière",R.drawable.thumb_biere),
        ThumbEntry("vin","Vin",R.drawable.thumb_vin),
        ThumbEntry("bouteille","Bouteille",R.drawable.thumb_bouteille),
        ThumbEntry("soda","Soda · canette",R.drawable.thumb_soda),
        ThumbEntry("jus","Jus",R.drawable.thumb_jus),
        ThumbEntry("eau","Eau",R.drawable.thumb_eau),
        ThumbEntry("cafe","Café · thé",R.drawable.thumb_cafe),
        ThumbEntry("plat","Plat cuisiné",R.drawable.thumb_plat),
        ThumbEntry("grillade","Grillade",R.drawable.thumb_grillade),
        ThumbEntry("gateau","Gâteau · dessert",R.drawable.thumb_gateau),
        ThumbEntry("verre","Verre",R.drawable.thumb_verre),
        ThumbEntry("couverts","Couverts",R.drawable.thumb_couverts),
        ThumbEntry("emballage","Emballage · jetable",R.drawable.thumb_emballage),
        // Matières et épicerie (bar & alimentation)
        ThumbEntry("viande","Viande",R.drawable.thumb_viande),
        ThumbEntry("poisson","Poisson",R.drawable.thumb_poisson),
        ThumbEntry("legumes","Légumes · fruits",R.drawable.thumb_legumes),
        ThumbEntry("riz","Riz · céréales",R.drawable.thumb_riz),
        ThumbEntry("epices","Épices",R.drawable.thumb_epices),
        ThumbEntry("huile","Huile",R.drawable.thumb_huile),
        ThumbEntry("conserve","Conserve",R.drawable.thumb_conserve),
        ThumbEntry("sauce","Sauce · condiment",R.drawable.thumb_sauce),
        ThumbEntry("lait","Lait · œufs",R.drawable.thumb_lait),
        ThumbEntry("pain","Pain",R.drawable.thumb_pain),
        ThumbEntry("glace","Glace · surgelé",R.drawable.thumb_glace),
        ThumbEntry("savon","Savon · hygiène",R.drawable.thumb_savon),
        ThumbEntry("lessive","Lessive · entretien",R.drawable.thumb_lessive),
        ThumbEntry("couches","Couches bébé",R.drawable.thumb_couches),
        // Quincaillerie
        ThumbEntry("cable","Câble",R.drawable.thumb_cable),
        ThumbEntry("ampoule","Ampoule",R.drawable.thumb_ampoule),
        ThumbEntry("prise","Prise · interrupteur",R.drawable.thumb_prise),
        ThumbEntry("tuyau","Tuyau",R.drawable.thumb_tuyau),
        ThumbEntry("robinet","Robinet",R.drawable.thumb_robinet),
        ThumbEntry("sanitaire","Sanitaire",R.drawable.thumb_sanitaire),
        ThumbEntry("vis","Vis · fixation",R.drawable.thumb_vis),
        ThumbEntry("ciment","Ciment",R.drawable.thumb_ciment),
        ThumbEntry("acier","Fer · acier",R.drawable.thumb_acier),
        ThumbEntry("tole","Tôle",R.drawable.thumb_tole),
        ThumbEntry("bois","Bois",R.drawable.thumb_bois),
        ThumbEntry("peinture","Peinture",R.drawable.thumb_peinture),
        ThumbEntry("pinceau","Pinceau",R.drawable.thumb_pinceau),
        ThumbEntry("marteau","Outils à main",R.drawable.thumb_marteau),
        ThumbEntry("perceuse","Perceuse",R.drawable.thumb_perceuse),
        ThumbEntry("serrure","Serrure · cadenas",R.drawable.thumb_serrure),
        ThumbEntry("gants","Protection",R.drawable.thumb_gants),
        // Mode & shopping
        ThumbEntry("chemise","Chemise · haut",R.drawable.thumb_chemise),
        ThumbEntry("pantalon","Pantalon",R.drawable.thumb_pantalon),
        ThumbEntry("robe","Robe",R.drawable.thumb_robe),
        ThumbEntry("veste","Veste · manteau",R.drawable.thumb_veste),
        ThumbEntry("traditionnel","Tenue traditionnelle",R.drawable.thumb_traditionnel),
        ThumbEntry("chaussure","Chaussure",R.drawable.thumb_chaussure),
        ThumbEntry("basket","Chaussure de sport",R.drawable.thumb_basket),
        ThumbEntry("sandale","Sandale",R.drawable.thumb_sandale),
        ThumbEntry("tissu","Tissu · pagne",R.drawable.thumb_tissu),
        ThumbEntry("sac","Sac",R.drawable.thumb_sac),
        ThumbEntry("ceinture","Portefeuille · ceinture",R.drawable.thumb_ceinture),
        ThumbEntry("bijou","Bijou",R.drawable.thumb_bijou),
        ThumbEntry("lunettes","Lunettes",R.drawable.thumb_lunettes),
        ThumbEntry("chapeau","Chapeau",R.drawable.thumb_chapeau),
        ThumbEntry("cosmetique","Cosmétique",R.drawable.thumb_cosmetique),
        ThumbEntry("biberon","Bébé",R.drawable.thumb_biberon),
        // High-tech
        ThumbEntry("smartphone","Smartphone",R.drawable.thumb_smartphone),
        ThumbEntry("telephone-fixe","Téléphone fixe",R.drawable.thumb_telephone_fixe),
        ThumbEntry("tablette","Tablette",R.drawable.thumb_tablette),
        ThumbEntry("ordinateur","Ordinateur",R.drawable.thumb_ordinateur),
        ThumbEntry("coque","Coque",R.drawable.thumb_coque),
        ThumbEntry("chargeur","Chargeur · câble",R.drawable.thumb_chargeur),
        ThumbEntry("ecouteurs","Écouteurs · casque",R.drawable.thumb_ecouteurs),
        ThumbEntry("powerbank","Batterie externe",R.drawable.thumb_powerbank),
        ThumbEntry("cle-usb","Clé USB · carte mémoire",R.drawable.thumb_cle_usb),
        ThumbEntry("carte-sim","Carte SIM · recharge",R.drawable.thumb_carte_sim),
        ThumbEntry("televiseur","Téléviseur",R.drawable.thumb_televiseur),
        ThumbEntry("enceinte","Enceinte · radio",R.drawable.thumb_enceinte),
        ThumbEntry("manette","Console · manette",R.drawable.thumb_manette),
        ThumbEntry("ecran","Écran",R.drawable.thumb_ecran),
        ThumbEntry("batterie","Batterie",R.drawable.thumb_batterie)
    )
    val slugs: Set<String> = entries.map {it.slug}.toSet()
    private val bySlug: Map<String,ThumbEntry> = entries.associateBy {it.slug}
    /** Ressource drawable d'un slug, ou null si le slug est vide/inconnu. */
    fun resId(slug: String?): Int? = slug?.takeIf {it.isNotBlank()}?.let {bySlug[it]?.resId}
    fun label(slug: String?): String? = slug?.takeIf {it.isNotBlank()}?.let {bySlug[it]?.label}
}

/**
 * Association des catégories de départ (CategorySeeds) à leur miniature
 * par défaut, et résolution « au plus fin » sur les lignes de catégories
 * d'une vue catalogue (chaque ligne : id, parent, thumb).
 */
object CategoryThumbs {
    /** Défauts par identifiant complet de catégorie de départ. */
    val seedDefaults: Map<String,String> = mapOf(
        // Bar & restaurant
        "seed:bar:boissons-alcoolees" to "bouteille","seed:bar:bieres" to "biere","seed:bar:vins-spiritueux" to "vin","seed:bar:aperitifs-liqueurs" to "vin",
        "seed:bar:boissons-fraiches" to "soda","seed:bar:sodas" to "soda","seed:bar:jus" to "jus","seed:bar:eaux" to "eau","seed:bar:boissons-energisantes" to "soda",
        "seed:bar:boissons-chaudes" to "cafe","seed:bar:cafes" to "cafe","seed:bar:thes-infusions" to "cafe","seed:bar:chocolats" to "cafe",
        "seed:bar:cuisine" to "plat","seed:bar:plats-du-jour" to "plat","seed:bar:grillades" to "grillade","seed:bar:entrees" to "plat","seed:bar:accompagnements" to "plat","seed:bar:desserts" to "gateau",
        "seed:bar:matieres-premieres" to "legumes","seed:bar:viandes-poissons" to "viande","seed:bar:legumes-condiments" to "legumes","seed:bar:feculents-cereales" to "riz","seed:bar:epices-sauces" to "epices","seed:bar:huiles-matieres-grasses" to "huile",
        "seed:bar:emballages-jetables" to "emballage","seed:bar:divers" to "plat",
        // Quincaillerie
        "seed:quincaillerie:electricite" to "cable","seed:quincaillerie:cables-fils" to "cable","seed:quincaillerie:appareillage" to "prise","seed:quincaillerie:eclairage" to "ampoule","seed:quincaillerie:protection-electrique" to "prise",
        "seed:quincaillerie:plomberie" to "tuyau","seed:quincaillerie:tuyauterie" to "tuyau","seed:quincaillerie:robinetterie" to "robinet","seed:quincaillerie:sanitaires" to "sanitaire","seed:quincaillerie:raccords" to "tuyau",
        "seed:quincaillerie:visserie-fixation" to "vis","seed:quincaillerie:vis-boulons" to "vis","seed:quincaillerie:clous-pointes" to "vis","seed:quincaillerie:chevilles-fixations" to "vis",
        "seed:quincaillerie:construction-maconnerie" to "ciment","seed:quincaillerie:ciment-liants" to "ciment","seed:quincaillerie:fer-acier" to "acier","seed:quincaillerie:toles-couverture" to "tole","seed:quincaillerie:bois-coffrage" to "bois",
        "seed:quincaillerie:peinture" to "peinture","seed:quincaillerie:peintures" to "peinture","seed:quincaillerie:enduits-preparation" to "peinture","seed:quincaillerie:pinceaux-rouleaux" to "pinceau",
        "seed:quincaillerie:outillage" to "marteau","seed:quincaillerie:outils-a-main" to "marteau","seed:quincaillerie:electroportatif" to "perceuse","seed:quincaillerie:mesure-tracage" to "marteau",
        "seed:quincaillerie:serrurerie" to "serrure","seed:quincaillerie:serrures-verrous" to "serrure","seed:quincaillerie:cadenas" to "serrure","seed:quincaillerie:cles-cylindres" to "serrure",
        "seed:quincaillerie:protection-securite" to "gants","seed:quincaillerie:equipement-de-protection" to "gants","seed:quincaillerie:securite-chantier" to "gants",
        // Mode & shopping
        "seed:mode:vetements" to "chemise","seed:mode:hauts" to "chemise","seed:mode:bas" to "pantalon","seed:mode:robes-ensembles" to "robe","seed:mode:vestes-manteaux" to "veste","seed:mode:tenues-traditionnelles" to "traditionnel",
        "seed:mode:chaussures" to "chaussure","seed:mode:ville" to "chaussure","seed:mode:sport" to "basket","seed:mode:sandales-claquettes" to "sandale","seed:mode:enfant" to "chaussure",
        "seed:mode:pagnes-tissus" to "tissu","seed:mode:pagnes" to "tissu","seed:mode:tissus-au-metre" to "tissu","seed:mode:dentelles-broderies" to "tissu",
        "seed:mode:sacs-maroquinerie" to "sac","seed:mode:sacs-a-main" to "sac","seed:mode:sacs-a-dos" to "sac","seed:mode:portefeuilles-ceintures" to "ceinture",
        "seed:mode:accessoires" to "bijou","seed:mode:bijoux-montres" to "bijou","seed:mode:lunettes" to "lunettes","seed:mode:chapeaux-foulards" to "chapeau","seed:mode:beaute-cosmetiques" to "cosmetique",
        "seed:mode:lingerie" to "chemise",
        "seed:mode:enfant-bebe" to "biberon","seed:mode:vetements-enfant" to "chemise","seed:mode:chaussures-enfant" to "chaussure","seed:mode:puericulture" to "biberon",
        // High-tech
        "seed:hightech:telephones" to "smartphone","seed:hightech:smartphones" to "smartphone","seed:hightech:telephones-basiques" to "smartphone","seed:hightech:telephones-fixes" to "telephone-fixe",
        "seed:hightech:tablettes-ordinateurs" to "ordinateur","seed:hightech:tablettes" to "tablette","seed:hightech:ordinateurs-portables" to "ordinateur","seed:hightech:ordinateurs-de-bureau" to "ordinateur","seed:hightech:peripheriques" to "ordinateur",
        "seed:hightech:accessoires" to "chargeur","seed:hightech:coques-protections" to "coque","seed:hightech:chargeurs-cables" to "chargeur","seed:hightech:ecouteurs-casques" to "ecouteurs","seed:hightech:batteries-powerbanks" to "powerbank","seed:hightech:cartes-memoire-cles-usb" to "cle-usb",
        "seed:hightech:credit-cartes" to "carte-sim","seed:hightech:cartes-de-recharge" to "carte-sim","seed:hightech:cartes-sim" to "carte-sim","seed:hightech:forfaits-codes" to "carte-sim",
        "seed:hightech:audio-image" to "televiseur","seed:hightech:televiseurs" to "televiseur","seed:hightech:enceintes-barres-de-son" to "enceinte","seed:hightech:radios" to "enceinte","seed:hightech:videoprojecteurs" to "ecran",
        "seed:hightech:jeux" to "manette","seed:hightech:consoles" to "manette","seed:hightech:jeux-manettes" to "manette",
        "seed:hightech:pieces-reparation" to "ecran","seed:hightech:ecrans" to "ecran","seed:hightech:batteries" to "batterie","seed:hightech:composants" to "ecran",
        // Alimentation
        "seed:alimentation:produits-frais" to "legumes","seed:alimentation:viandes" to "viande","seed:alimentation:poissons-fruits-de-mer" to "poisson","seed:alimentation:fruits-legumes" to "legumes","seed:alimentation:produits-laitiers-oeufs" to "lait","seed:alimentation:charcuterie" to "viande",
        "seed:alimentation:epicerie" to "conserve","seed:alimentation:riz-cereales" to "riz","seed:alimentation:pates-farines" to "riz","seed:alimentation:huiles-vinaigres" to "huile","seed:alimentation:conserves" to "conserve","seed:alimentation:condiments-sauces" to "sauce","seed:alimentation:sucre-cafe-the" to "cafe",
        "seed:alimentation:boissons" to "soda","seed:alimentation:eaux" to "eau","seed:alimentation:sodas-jus" to "soda","seed:alimentation:boissons-alcoolees" to "bouteille","seed:alimentation:boissons-chaudes" to "cafe",
        "seed:alimentation:boulangerie-patisserie" to "pain","seed:alimentation:pains" to "pain","seed:alimentation:viennoiseries" to "gateau","seed:alimentation:gateaux-biscuits" to "gateau",
        "seed:alimentation:surgeles" to "glace","seed:alimentation:viandes-poissons-surgeles" to "poisson","seed:alimentation:legumes-surgeles" to "legumes","seed:alimentation:glaces-desserts-glaces" to "glace",
        "seed:alimentation:hygiene-entretien" to "savon","seed:alimentation:hygiene-corporelle" to "savon","seed:alimentation:entretien-de-la-maison" to "lessive","seed:alimentation:lessive" to "lessive",
        "seed:alimentation:bebe" to "biberon","seed:alimentation:laits-alimentation-bebe" to "biberon","seed:alimentation:couches-soins-bebe" to "couches",
        "seed:alimentation:divers" to "conserve"
    )

    /** Défaut d'une catégorie de départ (par son identifiant), ou null. */
    fun forSeed(categoryId: String?): String? = categoryId?.let {seedDefaults[it]}

    /**
     * Miniature d'un niveau de rangement, résolue AU PLUS FIN sur les
     * lignes de catégories fournies : choix explicite de la catégorie,
     * sinon son défaut de départ, sinon on remonte aux parentes (même
     * règle). Null si aucun niveau de la chaîne n'en porte.
     */
    fun resolve(categories: List<JSONObject>,categoryId: String?): String? {
        if(categoryId.isNullOrBlank())return null
        val byId=categories.associateBy {it.getString("id")}
        var current=byId[categoryId] ?: return forSeed(categoryId)
        val seen=HashSet<String>()
        while(seen.add(current.getString("id"))) {
            current.catalogText("thumb").takeIf {it.isNotBlank()}?.let {return it}
            forSeed(current.getString("id"))?.let {return it}
            val parent=current.catalogText("parent")
            current=byId[parent] ?: return null
        }
        return null
    }

    /** Chemin complet d'une catégorie (« Vêtements › Hauts »), racine d'abord. */
    fun path(categories: List<JSONObject>,categoryId: String?): String? {
        if(categoryId.isNullOrBlank())return null
        val byId=categories.associateBy {it.getString("id")}
        var current=byId[categoryId] ?: return null
        val names=mutableListOf<String>()
        val seen=HashSet<String>()
        while(seen.add(current.getString("id"))) {
            names+=current.getString("name")
            val parent=current.catalogText("parent")
            current=byId[parent] ?: break
        }
        return names.asReversed().joinToString(" › ")
    }
}
