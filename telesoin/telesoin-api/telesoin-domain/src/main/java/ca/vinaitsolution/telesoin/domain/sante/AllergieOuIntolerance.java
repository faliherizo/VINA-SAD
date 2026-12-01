package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Allergie ou intolérance consignée au dossier.
 *
 * <p>C'est l'information dont l'absence coûte le plus cher : elle ne sert qu'une fois, mais ce
 * jour-là elle vaut une vie. D'où deux exigences que le champ de texte libre du socle ne pouvait pas
 * porter — une <strong>criticité ordonnée</strong>, qui permet d'afficher la plus grave en premier
 * et de rapprocher une allergie d'un médicament qu'on s'apprête à consigner, et une
 * <strong>description de la réaction</strong> obligatoire dès que la criticité est potentiellement
 * fatale.
 *
 * <p>Comme un problème de santé, une allergie ne s'efface pas : elle se <em>révise</em>. Une allergie
 * infirmée par un allergologue reste un fait du dossier, et l'effacer ferait reconsigner la même
 * suspicion au prochain épisode.
 */
public final class AllergieOuIntolerance {

    public static final int LONGUEUR_MAXIMALE_DE_LA_SUBSTANCE = 160;
    public static final int LONGUEUR_MAXIMALE_DE_LA_REACTION = 1_000;

    /** Référentiel des catégories de substance (ex-énumération {@code CategorieAllergie}, FONC-T03). */
    public static final String REFERENTIEL_DE_LA_CATEGORIE = "categorie-d-allergie";

    /**
     * Attribut booléen d'une catégorie : la substance est un médicament. C'est lui qui permet de
     * rapprocher l'allergie d'une ligne de médication qu'on s'apprête à consigner (règle M6); sans
     * lui, il faudrait comparer « arachide » à chaque produit du répertoire.
     */
    public static final String EST_MEDICAMENTEUSE = "estMedicamenteuse";

    /** Référentiel des criticités (ex-énumération {@code Criticite}, FONC-T03). */
    public static final String REFERENTIEL_DE_LA_CRITICITE = "criticite-d-allergie";

    /**
     * Attribut entier d'une criticité : son rang de gravité, le plus grand étant le plus grave. Il
     * ordonne le volet — la plus grave d'abord —, ce qu'aucun texte libre ne permettrait.
     */
    public static final String RANG_DE_GRAVITE = "rangDeGravite";

    /**
     * Attribut booléen d'une criticité : la réaction observée doit être décrite. « Potentiellement
     * fatale » sans description n'aide personne à juger : c'est l'anaphylaxie constatée, l'œdème,
     * le choc, qui permettent à un soignant de décider.
     */
    public static final String EXIGE_LA_REACTION = "exigeLaReaction";

    private final UUID identifiant;
    private final IdentifiantUsager usager;
    private final IdentifiantEtablissement etablissement;
    private final String substance;
    private final IdentifiantValeur categorie;
    private final Instant consigneeA;
    private final String consigneePar;

    private IdentifiantValeur criticite;
    private String reaction;
    private StatutAllergie statut;
    private Instant reviseeA;
    private String reviseePar;
    private String motifDeRevision;

    private AllergieOuIntolerance(UUID identifiant, Declaration declaration, String auteur,
                                  Instant maintenant) {
        this.identifiant = Objects.requireNonNull(identifiant, "L'identifiant est obligatoire.");
        if (declaration.usager() == null || declaration.etablissement() == null) {
            throw new RegleMetierViolee("refus.domaine.sante.allergie-porte-toujours-son-usager-son",
                    "Une allergie porte toujours son usager et son établissement.");
        }
        if (declaration.substance() == null || declaration.substance().isBlank()) {
            throw new RegleMetierViolee("refus.domaine.sante.substance-cause-obligatoire",
                    "La substance en cause est obligatoire.");
        }
        if (declaration.substance().length() > LONGUEUR_MAXIMALE_DE_LA_SUBSTANCE) {
            throw new RegleMetierViolee("refus.domaine.sante.nom-substance-depasse-caracteres",
                    "Le nom de la substance ne dépasse pas {{longueurMaximaleDeLaSubstance}} caractères.",
                    ParametreDeRefus.texte("longueurMaximaleDeLaSubstance", String.valueOf(LONGUEUR_MAXIMALE_DE_LA_SUBSTANCE)));
        }
        if (declaration.categorie() == null || declaration.criticite() == null) {
            throw new RegleMetierViolee("refus.domaine.sante.categorie-criticite-obligatoires",
                    "La catégorie et la criticité sont obligatoires.");
        }
        if (declaration.reaction() != null
                && declaration.reaction().length() > LONGUEUR_MAXIMALE_DE_LA_REACTION) {
            throw new RegleMetierViolee("refus.domaine.sante.description-reaction-depasse-caracteres",
                    "La description de la réaction ne dépasse pas {{longueurMaximaleDeLaReaction}} caractères.",
                    ParametreDeRefus.texte("longueurMaximaleDeLaReaction", String.valueOf(LONGUEUR_MAXIMALE_DE_LA_REACTION)));
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.sante.consignation-allergie-toujours-imputable",
                    "La consignation d'une allergie est toujours imputable.");
        }
        Objects.requireNonNull(maintenant, "L'horodatage est obligatoire.");

        this.usager = declaration.usager();
        this.etablissement = declaration.etablissement();
        this.substance = declaration.substance().strip();
        this.categorie = declaration.categorie();
        this.criticite = declaration.criticite();
        this.reaction = declaration.reaction() == null || declaration.reaction().isBlank()
                ? null : declaration.reaction().strip();
        this.consigneeA = maintenant;
        this.consigneePar = auteur.strip();
        this.statut = StatutAllergie.CONFIRMEE;
    }

    public record Declaration(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                              String substance, IdentifiantValeur categorie,
                              IdentifiantValeur criticite, String reaction) {
    }

    /**
     * Consigne une allergie nouvelle.
     *
     * <p>La criticité <em>lue</em> accompagne la déclaration : son attribut
     * {@link #EXIGE_LA_REACTION} décide à la saisie. Une allergie relue n'est pas rejugée — changer
     * l'attribut d'une criticité ne rend pas illisibles les allergies déjà consignées.
     */
    public static AllergieOuIntolerance consigner(Declaration declaration, ValeurDeReferentiel criticite,
                                                  String auteur, Instant maintenant) {
        AllergieOuIntolerance allergie = new AllergieOuIntolerance(UUID.randomUUID(),
                Objects.requireNonNull(declaration, "La déclaration est obligatoire."), auteur,
                maintenant);
        if (ValeurLue.exiger(criticite, allergie.criticite).attributVrai(EXIGE_LA_REACTION)
                && allergie.reaction == null) {
            throw new RegleMetierViolee("refus.domaine.sante.allergie-consigne-avec-reaction-observee-criticite-seule",
                    "Une allergie « {{criticite}} » se consigne avec la réaction observée : la criticité seule n'aide personne à juger.",
                    ParametreDeRefus.texte("criticite", String.valueOf(enMinuscules(criticite))));
        }
        return allergie;
    }

    /** Rang de gravité d'une criticité, lu dans son attribut; 0 si l'établissement n'en a fixé aucun. */
    public static int gravite(ValeurDeReferentiel criticite) {
        return criticite.attribut(RANG_DE_GRAVITE).map(Integer::parseInt).orElse(0);
    }

    private static String enMinuscules(ValeurDeReferentiel valeur) {
        return valeur.libelles().francais().toLowerCase(Locale.FRENCH);
    }

    /** État persisté, réservé aux adaptateurs d'infrastructure. */
    public record EtatPersiste(IdentifiantValeur criticite, String reaction, StatutAllergie statut,
                               Instant reviseeA, String reviseePar, String motifDeRevision) {
    }

    public static AllergieOuIntolerance reconstituer(UUID identifiant, Declaration declaration,
                                                     String consigneePar, Instant consigneeA,
                                                     EtatPersiste persiste) {
        AllergieOuIntolerance allergie = new AllergieOuIntolerance(identifiant,
                new Declaration(declaration.usager(), declaration.etablissement(),
                        declaration.substance(), declaration.categorie(), persiste.criticite(),
                        persiste.reaction()),
                consigneePar, consigneeA);
        allergie.statut = persiste.statut() == null ? StatutAllergie.CONFIRMEE : persiste.statut();
        allergie.reviseeA = persiste.reviseeA();
        allergie.reviseePar = persiste.reviseePar();
        allergie.motifDeRevision = persiste.motifDeRevision();
        return allergie;
    }

    /**
     * Révise l'allergie après investigation : l'infirmer, ou la requalifier.
     *
     * <p>Le motif est obligatoire dans les deux cas. Infirmer une allergie sévère sans dire sur quoi
     * l'on se fonde demanderait au soignant suivant de faire confiance à une ligne barrée.
     *
     * <p>{@code criticiteRetenue} est la criticité après révision, lue dans le référentiel : la
     * nouvelle si elle change, l'actuelle sinon — c'est son attribut {@link #EXIGE_LA_REACTION} qui
     * décide d'une requalification.
     */
    public void reviser(StatutAllergie nouveauStatut, ValeurDeReferentiel criticiteRetenue,
                        String nouvelleReaction, String motif, String auteur, Instant maintenant) {
        if (nouveauStatut == null || nouveauStatut == StatutAllergie.CONFIRMEE) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.revision-infirme-requalifie-confirmer-nouveau", "Une révision infirme ou requalifie ; confirmer à nouveau ne change rien.");
        }
        if (statut != StatutAllergie.CONFIRMEE) {
            throw new RegleMetierViolee("refus.domaine.sante.allergie-deja-ete-revisee",
                    "Cette allergie a déjà été révisée ({{french}}).",
                    ParametreDeRefus.texte("french", String.valueOf(statut.libelle().toLowerCase(Locale.FRENCH))));
        }
        if (motif == null || motif.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.sante.reviser-allergie-demande-dire-quoi-fonde",
                    "Réviser une allergie demande de dire sur quoi l'on se fonde.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.sante.revision-allergie-toujours-imputable",
                    "La révision d'une allergie est toujours imputable.");
        }
        Objects.requireNonNull(criticiteRetenue, "La criticité retenue est obligatoire.");
        String reactionRetenue = nouvelleReaction == null || nouvelleReaction.isBlank()
                ? reaction : nouvelleReaction.strip();
        // `reactionRetenue` est soit la réaction d'origine — déjà validée non vide lorsque la
        // criticité l'exigeait —, soit une nouvelle réaction non vide : seule l'absence complète
        // reste possible ici.
        if (nouveauStatut == StatutAllergie.REQUALIFIEE
                && criticiteRetenue.attributVrai(EXIGE_LA_REACTION)
                && reactionRetenue == null) {
            throw new RegleMetierViolee("refus.domaine.sante.requalifier-exige-reaction-observee",
                    "Requalifier en « {{criticiteRetenue}} » exige la réaction observée.",
                    ParametreDeRefus.texte("criticiteRetenue", String.valueOf(enMinuscules(criticiteRetenue))));
        }
        this.statut = nouveauStatut;
        this.criticite = criticiteRetenue.id();
        this.reaction = reactionRetenue;
        this.motifDeRevision = motif.strip();
        this.reviseePar = auteur.strip();
        this.reviseeA = Objects.requireNonNull(maintenant, "L'horodatage est obligatoire.");
    }

    /**
     * Cette allergie s'oppose-t-elle à l'administration de ce produit ?
     *
     * <p>Rapprochement volontairement grossier — sur la racine du nom, sans accent ni casse — et
     * limité aux allergies <em>médicamenteuses</em> encore opposables. Il ne remplace pas une base
     * d'interactions : il attrape le cas que le dossier peut trancher seul, celui où l'on
     * s'apprête à consigner exactement ce à quoi la personne a réagi.
     *
     * <p>{@code categorie} est la catégorie de l'allergie, lue dans le référentiel : c'est son
     * attribut {@link #EST_MEDICAMENTEUSE} qui décide, jamais son code.
     */
    public boolean sOpposeA(String denominationDuProduit, ValeurDeReferentiel categorie) {
        if (!ValeurLue.exiger(categorie, this.categorie).attributVrai(EST_MEDICAMENTEUSE)
                || !statut.estOpposable()) {
            return false;
        }
        String produit = normaliser(denominationDuProduit);
        // La substance est validée non vide à la construction : seule la dénomination reçue peut
        // l'être, et une chaîne vide est contenue dans tout — sans ce garde-fou, chaque allergie
        // s'opposerait à un produit sans nom.
        if (produit.isBlank()) {
            return false;
        }
        String cause = normaliser(substance);
        return produit.contains(cause) || cause.contains(produit);
    }

    /**
     * Vrai si cette allergie, encore opposable, désigne la même substance que celle observée — sans accent, casse ni
     * blancs. Sert à verser une réaction observée au volet sans doubler ni écraser l'allergie déjà connue (ADR-0176).
     */
    public boolean designeLaMemeSubstance(String substanceObservee) {
        return statut.estOpposable() && normaliser(substance).equals(normaliser(substanceObservee));
    }

    private static String normaliser(String texte) {
        if (texte == null) {
            return "";
        }
        return Normalizer.normalize(texte.toLowerCase(Locale.FRENCH), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .strip();
    }

    public UUID identifiant() {
        return identifiant;
    }

    public IdentifiantUsager usager() {
        return usager;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public String substance() {
        return substance;
    }

    public IdentifiantValeur categorie() {
        return categorie;
    }

    public IdentifiantValeur criticite() {
        return criticite;
    }

    public Optional<String> reaction() {
        return Optional.ofNullable(reaction);
    }

    public StatutAllergie statut() {
        return statut;
    }

    public Instant consigneeA() {
        return consigneeA;
    }

    public String consigneePar() {
        return consigneePar;
    }

    public Optional<Instant> reviseeA() {
        return Optional.ofNullable(reviseeA);
    }

    public Optional<String> reviseePar() {
        return Optional.ofNullable(reviseePar);
    }

    public Optional<String> motifDeRevision() {
        return Optional.ofNullable(motifDeRevision);
    }
}
