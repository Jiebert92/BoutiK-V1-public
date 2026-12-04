package cm.multicommerce.client

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Référentiels pré-chargés de la zone Catalogue & achats (R2).
 * Source unique des listes proposées dans les sélecteurs : l'utilisateur
 * sélectionne, il ne tape que le minimum (spec REFONTE_CATALOGUE_ACHATS §1).
 * Les unités, formats, types de charges et attributs sont des listes de
 * l'application (constantes versionnées) ; les catégories sont des données
 * d'établissement amorcées via saveCategory avec des identifiants stables.
 */
object CatalogPresets {
    /**
     * §1.2 — Unités de BASE : code stocké -> libellé affiché. Mesures et
     * comptages seulement (modification n° 13 : les CONDITIONNEMENTS —
     * casier, bouteille, carton… — ne sont PAS des unités de base ; ils
     * vivent dans [formats] et dans les présentations du produit).
     * Liste complétée (quintal, millimètre, centilitre) ; la douzaine
     * est un conditionnement (voir [formats]). Les unités créées par
     * l'utilisateur s'y ajoutent : elles persistent par boutique
     * (table catalog_custom_units, LocalCommerce.saveCustomUnit) en plus
     * de la session en cours. Un produit existant dont l'unité de base
     * serait un ancien libellé de conditionnement garde sa valeur
     * affichée telle quelle (l'éditeur conserve l'unité stockée).
     */
    val units: List<Pair<String,String>> = listOf(
        "pièce" to "Pièce",
        "portion" to "Portion",
        "paire" to "Paire",
        "unité" to "Unité",
        "kg" to "Kilogramme (kg)",
        "g" to "Gramme (g)",
        "tonne" to "Tonne",
        "quintal" to "Quintal (100 kg)",
        "mètre" to "Mètre (m)",
        "cm" to "Centimètre (cm)",
        "mm" to "Millimètre (mm)",
        "m²" to "Mètre carré (m²)",
        "m³" to "Mètre cube (m³)",
        "litre" to "Litre (L)",
        "cL" to "Centilitre (cL)",
        "mL" to "Millilitre (mL)"
    )

    /** §1.3 — CONDITIONNEMENTS courants (Master §22 + usages locaux) :
     * le champ séparé demandé par Steve (modification n° 13) — casier,
     * bouteille, carton, sac, paquet, bidon, fût, douzaine, caisse…
     * Cette liste alimente le sélecteur de conditionnement (fiche
     * produit et création pendant l'achat) ; un nom créé sur place
     * devient la présentation du produit (catalog_packaging). */
    val formats: List<String> = listOf(
        "bouteille","canette","brique","sachet","pot","flacon","bidon","tube",
        "barquette","fût","boîte","sac","paquet","vrac","rouleau","couronne","botte",
        "palette","carton","casier","caisse","douzaine"
    )

    /** §1.3 — Un modèle de conditionnement : libellé, équivalence suggérée, nature. */
    data class PackagingPreset(val label: String,val numerator: Long,val denominator: Long,val kind: String)

    /** Équivalences suggérées, à confirmer par produit (PKG-001). */
    fun packagingPresets(baseUnit: String): List<PackagingPreset> = buildList {
        add(PackagingPreset("À l'unité",1,1,"DETERMINISTIC"))
        if(baseUnit in listOf("pièce","unité","paire","portion","")) {
            listOf(2,3,4,6,10,12,24,30,48,50,100).forEach {n ->add(PackagingPreset("Pack de $n",n.toLong(),1,"DETERMINISTIC"))}
            listOf(6,12,24,48,100).forEach {n ->add(PackagingPreset("Carton de $n",n.toLong(),1,"DETERMINISTIC"))}
            add(PackagingPreset("Casier de 12 bouteilles",12,1,"DETERMINISTIC"))
            add(PackagingPreset("Casier de 24 bouteilles",24,1,"DETERMINISTIC"))
            add(PackagingPreset("Douzaine",12,1,"DETERMINISTIC"))
        }
        if(baseUnit=="kg")listOf(1,5,10,25,50,100).forEach {n ->add(PackagingPreset("Sac de $n kg",n.toLong(),1,"DETERMINISTIC"))}
        if(baseUnit=="g")listOf(100,250,500,1000).forEach {n ->add(PackagingPreset("Paquet de $n g",n.toLong(),1,"DETERMINISTIC"))}
        if(baseUnit=="mètre")listOf(5,10,25,50,100).forEach {n ->add(PackagingPreset("Rouleau de $n m",n.toLong(),1,"DETERMINISTIC"))}
        if(baseUnit=="litre") {
            add(PackagingPreset("Bouteille de 0,5 L",1,2,"DETERMINISTIC"))
            listOf(1,5,10,20,25,50,200).forEach {n ->add(PackagingPreset("Bidon de $n L",n.toLong(),1,"DETERMINISTIC"))}
        }
    }

    /** §1.3 — Natures d'équivalence en langage clair (codes inchangés). */
    val conversionKinds: List<Pair<String,String>> = listOf(
        "DETERMINISTIC" to "Exacte",
        "ESTIMATED" to "À vérifier",
        "OBSERVED" to "Mesurée sur place"
    )

    /** §1.5 — Mode & Shopping. */
    val segments: List<String> = listOf("Homme","Femme","Enfant","Bébé","Unisexe")
    val clothingSizes: List<String> = listOf("XS","S","M","L","XL","XXL","XXXL")+(36..50).map {it.toString()}
    val shoeSizes: List<String> = ((17..35).map {"Enfant $it"})+((35..48).map {"Adulte $it"})
    val colors: List<String> = listOf("Noir","Blanc","Rouge","Bleu","Bleu marine","Vert","Jaune","Orange","Rose","Violet","Gris","Marron","Beige","Kaki","Multicolore","Imprimé")
    val materials: List<String> = listOf("Coton","Polyester","Lin","Jean/Denim","Cuir","Synthétique","Pagne/Wax","Bazin","Dentelle")

    /**
     * VF-4 (§1.5) — Valeurs pré-chargées proposées pour un attribut de variante.
     * L'attribut est reconnu par sa clé de recherche (accents et casse ignorés) :
     * pointure/chaussure → [shoeSizes], couleur → [colors], matière/tissu →
     * [materials], taille → [clothingSizes]. « Pointure » est testé avant
     * « taille » pour qu'une pointure ne tombe jamais dans les tailles de
     * vêtements. Renvoie null quand l'attribut n'a pas de liste pré-chargée :
     * la valeur reste alors en saisie libre.
     */
    fun variantValueChoices(attribute: String): List<String>? {
        val key=runCatching {CatalogPolicy.searchKey(attribute)}.getOrDefault(attribute.trim().lowercase())
        return when {
            key.contains("pointure") || key.contains("chaussure") -> shoeSizes
            key.contains("couleur") || key.contains("color") -> colors
            key.contains("matiere") || key.contains("tissu") -> materials
            key.contains("taille") -> clothingSizes
            else -> null
        }
    }

    /** §1.5 — High-Tech : états déjà codés côté dépôt, exposés en sélections. */
    val commercialStates: List<String> = listOf("Neuf","Reconditionné","Occasion","Boîte ouverte","Démonstration","Autre")
    val physicalStates: List<String> = listOf("Excellent","Très bon","Bon","Acceptable","Endommagé")
    val warrantyTypes: List<String> = listOf("Magasin","Fournisseur","Constructeur","Aucune","Autre")

    /** §1.5 — Alimentation : modes de conservation (FOD-001). */
    val conservationModes: List<String> = listOf("Date connue","Contrôle physique","Aucun suivi")
    val shelfTemperatures: List<String> = listOf("Frais","Réfrigéré","Surgelé","Sec")

    /** §1.6 — Types de charges pré-chargés.
     * Modification n° 4 — salaires : libellés canoniques de la ligne
     * automatique. [salaryOperatingLabel] est la ligne des charges
     * d'exploitation (coûts & prix) ; [salaryRuleCategory] est la catégorie
     * des anciennes règles de charges prévues (gouvernance). Les deux
     * désignent la même ligne, calculée depuis les fiches employés, jamais
     * saisie à la main — LocalCommerce les utilise comme garde-fous. */
    val salaryOperatingLabel: String = "Salaires & charges de personnel"
    val salaryRuleCategory: String = "Salaires"
    val directChargeTypes: List<String> = listOf(
        "Transport / livraison","Dédouanement","Manutention & magasinage",
        "Emballage","Commission d'intermédiaire","Autre frais direct"
    )
    val operatingChargeTypes: List<String> = listOf(
        "Loyer",salaryOperatingLabel,"Électricité","Eau",
        "Internet & téléphone","Assurances","Marketing & publicité",
        "Entretien & réparations","Logiciels & abonnements",
        "Carburant & transport d'exploitation","Taxes & patentes réellement payées",
        "Autre charge d'exploitation"
    )

    /** §2.2 — Marge souhaitée et arrondi commercial de l'écran « Votre prix de vente ». */
    val marginPercents: List<Int> = listOf(10,15,20,25,30,40,50)
    val roundingSteps: List<Long> = listOf(1,10,25,50,100)

    /** Motifs d'écart à la réception (§3.3) : la remarque porte le motif typé. */
    val receiptGapTypes: List<String> = listOf("Endommagé","Manquant","Non conforme","Autre écart")

    /** §19 — Fiche internationale du fournisseur : types proposés en sélection (code stocké -> libellé). */
    val supplierKinds: List<Pair<String,String>> = listOf(
        "GROSSISTE" to "Grossiste",
        "FABRICANT" to "Fabricant",
        "DISTRIBUTEUR" to "Distributeur",
        "DETAILLANT" to "Détaillant",
        "AUTRE" to "Autre type"
    )

    /** §19 — Devises proposées en sélection (code stocké -> libellé). */
    val supplierCurrencies: List<Pair<String,String>> = CountryPresets.currencies.map {it.code to "${it.label} (${it.code})"}

    /** §19 — Pays proposés en sélection (création libre possible dans le sélecteur). */
    val supplierCountries: List<String> = listOf(
        "Cameroun","Chine","France","Nigéria","Côte d'Ivoire","Sénégal","Mali",
        "Gabon","Congo","RD Congo","Bénin","Togo","Burkina Faso","Guinée",
        "Turquie","Émirats arabes unis","Inde","Vietnam","Belgique","Espagne","Italie"
    )
}

/** §1.4 — Une catégorie d'amorçage : identifiant stable, nom, parent éventuel. */
data class SeedCategory(val id: String,val name: String,val parent: String?=null)

/**
 * Jeux de catégories par métier (Master §§31–35), créés à plat avec
 * sous-catégories. Identifiants stables « seed:<métier>:<slug> » : un second
 * amorçage ne crée aucun doublon et n'écrase jamais l'existant.
 */
object CategorySeeds {
    private fun top(sector: String,slug: String,name: String)=SeedCategory("seed:$sector:$slug",name)
    private fun sub(sector: String,parentSlug: String,slug: String,name: String)=
        SeedCategory("seed:$sector:$slug",name,"seed:$sector:$parentSlug")

    fun forSector(sector: Int): List<SeedCategory> = when(sector.coerceIn(0,4)) {
        0 -> listOf(
            top("bar","boissons-alcoolees","Boissons alcoolisées"),
            sub("bar","boissons-alcoolees","bieres","Bières"),
            sub("bar","boissons-alcoolees","vins-spiritueux","Vins & spiritueux"),
            sub("bar","boissons-alcoolees","aperitifs-liqueurs","Apéritifs & liqueurs"),
            top("bar","boissons-fraiches","Boissons fraîches"),
            sub("bar","boissons-fraiches","sodas","Sodas"),
            sub("bar","boissons-fraiches","jus","Jus"),
            sub("bar","boissons-fraiches","eaux","Eaux"),
            sub("bar","boissons-fraiches","boissons-energisantes","Boissons énergisantes"),
            top("bar","boissons-chaudes","Boissons chaudes"),
            sub("bar","boissons-chaudes","cafes","Cafés"),
            sub("bar","boissons-chaudes","thes-infusions","Thés & infusions"),
            sub("bar","boissons-chaudes","chocolats","Chocolats"),
            top("bar","cuisine","Cuisine"),
            sub("bar","cuisine","plats-du-jour","Plats du jour"),
            sub("bar","cuisine","grillades","Grillades"),
            sub("bar","cuisine","entrees","Entrées"),
            sub("bar","cuisine","accompagnements","Accompagnements"),
            sub("bar","cuisine","desserts","Desserts"),
            top("bar","matieres-premieres","Matières premières"),
            sub("bar","matieres-premieres","viandes-poissons","Viandes & poissons"),
            sub("bar","matieres-premieres","legumes-condiments","Légumes & condiments"),
            sub("bar","matieres-premieres","feculents-cereales","Féculents & céréales"),
            sub("bar","matieres-premieres","epices-sauces","Épices & sauces"),
            sub("bar","matieres-premieres","huiles-matieres-grasses","Huiles & matières grasses"),
            top("bar","emballages-jetables","Emballages & jetables"),
            top("bar","divers","Divers bar & restaurant")
        )
        1 -> listOf(
            top("quincaillerie","electricite","Électricité"),
            sub("quincaillerie","electricite","cables-fils","Câbles & fils"),
            sub("quincaillerie","electricite","appareillage","Appareillage (prises, interrupteurs)"),
            sub("quincaillerie","electricite","eclairage","Éclairage"),
            sub("quincaillerie","electricite","protection-electrique","Protection électrique"),
            top("quincaillerie","plomberie","Plomberie"),
            sub("quincaillerie","plomberie","tuyauterie","Tuyauterie"),
            sub("quincaillerie","plomberie","robinetterie","Robinetterie"),
            sub("quincaillerie","plomberie","sanitaires","Sanitaires"),
            sub("quincaillerie","plomberie","raccords","Raccords"),
            top("quincaillerie","visserie-fixation","Visserie & fixation"),
            sub("quincaillerie","visserie-fixation","vis-boulons","Vis & boulons"),
            sub("quincaillerie","visserie-fixation","clous-pointes","Clous & pointes"),
            sub("quincaillerie","visserie-fixation","chevilles-fixations","Chevilles & fixations"),
            top("quincaillerie","construction-maconnerie","Construction & maçonnerie"),
            sub("quincaillerie","construction-maconnerie","ciment-liants","Ciment & liants"),
            sub("quincaillerie","construction-maconnerie","fer-acier","Fer & acier"),
            sub("quincaillerie","construction-maconnerie","toles-couverture","Tôles & couverture"),
            sub("quincaillerie","construction-maconnerie","bois-coffrage","Bois & coffrage"),
            top("quincaillerie","peinture","Peinture"),
            sub("quincaillerie","peinture","peintures","Peintures"),
            sub("quincaillerie","peinture","enduits-preparation","Enduits & préparation"),
            sub("quincaillerie","peinture","pinceaux-rouleaux","Pinceaux & rouleaux"),
            top("quincaillerie","outillage","Outillage"),
            sub("quincaillerie","outillage","outils-a-main","Outils à main"),
            sub("quincaillerie","outillage","electroportatif","Électroportatif"),
            sub("quincaillerie","outillage","mesure-tracage","Mesure & traçage"),
            top("quincaillerie","serrurerie","Serrurerie"),
            sub("quincaillerie","serrurerie","serrures-verrous","Serrures & verrous"),
            sub("quincaillerie","serrurerie","cadenas","Cadenas"),
            sub("quincaillerie","serrurerie","cles-cylindres","Clés & cylindres"),
            top("quincaillerie","protection-securite","Protection & sécurité"),
            sub("quincaillerie","protection-securite","equipement-de-protection","Équipement de protection"),
            sub("quincaillerie","protection-securite","securite-chantier","Sécurité chantier")
        )
        2 -> listOf(
            top("mode","vetements","Vêtements"),
            sub("mode","vetements","hauts","Hauts (chemises, tee-shirts, blouses)"),
            sub("mode","vetements","bas","Bas (pantalons, jupes, shorts)"),
            sub("mode","vetements","robes-ensembles","Robes & ensembles"),
            sub("mode","vetements","vestes-manteaux","Vestes & manteaux"),
            sub("mode","vetements","tenues-traditionnelles","Tenues traditionnelles"),
            top("mode","chaussures","Chaussures"),
            sub("mode","chaussures","ville","Ville"),
            sub("mode","chaussures","sport","Sport"),
            sub("mode","chaussures","sandales-claquettes","Sandales & claquettes"),
            sub("mode","chaussures","enfant","Enfant"),
            top("mode","pagnes-tissus","Pagnes & tissus"),
            sub("mode","pagnes-tissus","pagnes","Pagnes"),
            sub("mode","pagnes-tissus","tissus-au-metre","Tissus au mètre"),
            sub("mode","pagnes-tissus","dentelles-broderies","Dentelles & broderies"),
            top("mode","sacs-maroquinerie","Sacs & maroquinerie"),
            sub("mode","sacs-maroquinerie","sacs-a-main","Sacs à main"),
            sub("mode","sacs-maroquinerie","sacs-a-dos","Sacs à dos"),
            sub("mode","sacs-maroquinerie","portefeuilles-ceintures","Portefeuilles & ceintures"),
            top("mode","accessoires","Accessoires"),
            sub("mode","accessoires","bijoux-montres","Bijoux & montres"),
            sub("mode","accessoires","lunettes","Lunettes"),
            sub("mode","accessoires","chapeaux-foulards","Chapeaux & foulards"),
            sub("mode","accessoires","beaute-cosmetiques","Beauté & cosmétiques"),
            top("mode","lingerie","Lingerie & sous-vêtements"),
            top("mode","enfant-bebe","Enfant & bébé"),
            sub("mode","enfant-bebe","vetements-enfant","Vêtements"),
            sub("mode","enfant-bebe","chaussures-enfant","Chaussures"),
            sub("mode","enfant-bebe","puericulture","Puériculture")
        )
        3 -> listOf(
            top("hightech","telephones","Téléphones"),
            sub("hightech","telephones","smartphones","Smartphones"),
            sub("hightech","telephones","telephones-basiques","Téléphones basiques"),
            sub("hightech","telephones","telephones-fixes","Téléphones fixes"),
            top("hightech","tablettes-ordinateurs","Tablettes & ordinateurs"),
            sub("hightech","tablettes-ordinateurs","tablettes","Tablettes"),
            sub("hightech","tablettes-ordinateurs","ordinateurs-portables","Ordinateurs portables"),
            sub("hightech","tablettes-ordinateurs","ordinateurs-de-bureau","Ordinateurs de bureau"),
            sub("hightech","tablettes-ordinateurs","peripheriques","Périphériques"),
            top("hightech","accessoires","Accessoires"),
            sub("hightech","accessoires","coques-protections","Coques & protections"),
            sub("hightech","accessoires","chargeurs-cables","Chargeurs & câbles"),
            sub("hightech","accessoires","ecouteurs-casques","Écouteurs & casques"),
            sub("hightech","accessoires","batteries-powerbanks","Batteries & powerbanks"),
            sub("hightech","accessoires","cartes-memoire-cles-usb","Cartes mémoire & clés USB"),
            top("hightech","credit-cartes","Crédit & cartes"),
            sub("hightech","credit-cartes","cartes-de-recharge","Cartes de recharge"),
            sub("hightech","credit-cartes","cartes-sim","Cartes SIM"),
            sub("hightech","credit-cartes","forfaits-codes","Forfaits & codes"),
            top("hightech","audio-image","Audio & image"),
            sub("hightech","audio-image","televiseurs","Téléviseurs"),
            sub("hightech","audio-image","enceintes-barres-de-son","Enceintes & barres de son"),
            sub("hightech","audio-image","radios","Radios"),
            sub("hightech","audio-image","videoprojecteurs","Vidéoprojecteurs"),
            top("hightech","jeux","Jeux"),
            sub("hightech","jeux","consoles","Consoles"),
            sub("hightech","jeux","jeux-manettes","Jeux & manettes"),
            top("hightech","pieces-reparation","Pièces & réparation"),
            sub("hightech","pieces-reparation","ecrans","Écrans"),
            sub("hightech","pieces-reparation","batteries","Batteries"),
            sub("hightech","pieces-reparation","composants","Composants")
        )
        else -> listOf(
            top("alimentation","produits-frais","Produits frais"),
            sub("alimentation","produits-frais","viandes","Viandes"),
            sub("alimentation","produits-frais","poissons-fruits-de-mer","Poissons & fruits de mer"),
            sub("alimentation","produits-frais","fruits-legumes","Fruits & légumes"),
            sub("alimentation","produits-frais","produits-laitiers-oeufs","Produits laitiers & œufs"),
            sub("alimentation","produits-frais","charcuterie","Charcuterie"),
            top("alimentation","epicerie","Épicerie"),
            sub("alimentation","epicerie","riz-cereales","Riz & céréales"),
            sub("alimentation","epicerie","pates-farines","Pâtes & farines"),
            sub("alimentation","epicerie","huiles-vinaigres","Huiles & vinaigres"),
            sub("alimentation","epicerie","conserves","Conserves"),
            sub("alimentation","epicerie","condiments-sauces","Condiments & sauces"),
            sub("alimentation","epicerie","sucre-cafe-the","Sucre, café, thé"),
            top("alimentation","boissons","Boissons"),
            sub("alimentation","boissons","eaux","Eaux"),
            sub("alimentation","boissons","sodas-jus","Sodas & jus"),
            sub("alimentation","boissons","boissons-alcoolees","Boissons alcoolisées"),
            sub("alimentation","boissons","boissons-chaudes","Boissons chaudes"),
            top("alimentation","boulangerie-patisserie","Boulangerie & pâtisserie"),
            sub("alimentation","boulangerie-patisserie","pains","Pains"),
            sub("alimentation","boulangerie-patisserie","viennoiseries","Viennoiseries"),
            sub("alimentation","boulangerie-patisserie","gateaux-biscuits","Gâteaux & biscuits"),
            top("alimentation","surgeles","Surgelés"),
            sub("alimentation","surgeles","viandes-poissons-surgeles","Viandes & poissons surgelés"),
            sub("alimentation","surgeles","legumes-surgeles","Légumes surgelés"),
            sub("alimentation","surgeles","glaces-desserts-glaces","Glaces & desserts glacés"),
            top("alimentation","hygiene-entretien","Hygiène & entretien"),
            sub("alimentation","hygiene-entretien","hygiene-corporelle","Hygiène corporelle"),
            sub("alimentation","hygiene-entretien","entretien-de-la-maison","Entretien de la maison"),
            sub("alimentation","hygiene-entretien","lessive","Lessive"),
            top("alimentation","bebe","Bébé"),
            sub("alimentation","bebe","laits-alimentation-bebe","Laits & alimentation bébé"),
            sub("alimentation","bebe","couches-soins-bebe","Couches & soins bébé"),
            top("alimentation","divers","Divers alimentation")
        )
    }
}

/** Amorçage des catégories d'un établissement neuf, via la commande existante. */
fun seedCategoryWork(repo: LocalCommerce,sector: Int): ()->Unit = {
    CategorySeeds.forSector(sector).forEach {seed ->
        // Chantier 2 ter : chaque catégorie de départ reçoit d'emblée
        // la miniature de son type (CategoryThumbs) — persistée avec
        // elle, le commerçant peut la changer dans la fiche catégorie.
        repo.saveCategory(newId(),seed.id,seed.name,seed.parent,"Catégories de départ du métier",CategoryThumbs.forSeed(seed.id))
    }
}

/** Mois proposés dans les sélecteurs de période (mois courant + 12 mois en arrière). */
fun monthChoices(count: Int=13): List<Pair<String,String>> {
    val now=YearMonth.now()
    return (0 until count).map {offset ->
        val ym=now.minusMonths(offset.toLong())
        val label=ym.month.getDisplayName(TextStyle.FULL,Locale.FRANCE).replaceFirstChar {it.uppercase()}+" "+ym.year
        ym.toString() to label
    }
}

/** Bornes ISO (premier et dernier jour) d'un mois « yyyy-MM ». */
fun monthRange(value: String): Pair<String,String> {
    val ym=YearMonth.parse(value)
    return ym.atDay(1).toString() to ym.atEndOfMonth().toString()
}

/** Date du jour au format ISO, pour les frais saisis pendant un achat. */
fun todayIso(): String=LocalDate.now().toString()
