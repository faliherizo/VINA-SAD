package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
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

    private final UUID identifiant;
    private final IdentifiantUsager usager;
    private final IdentifiantEtablissement etablissement;
    private final String substance;
    private final CategorieAllergie categorie;
    private final Instant consigneeA;
    private final String consigneePar;

    private Criticite criticite;
    private String reaction;
    private StatutAllergie statut;
    private Instant reviseeA;
    private String reviseePar;
    private String motifDeRevision;

    private AllergieOuIntolerance(UUID identifiant, Declaration declaration, String auteur,
                                  Instant maintenant) {
        this.identifiant = Objects.requireNonNull(identifiant, "L'identifiant est obligatoire.");
        if (declaration.usager() == null || declaration.etablissement() == null) {
            throw new RegleMetierViolee("Une allergie porte toujours son usager et son établissement.");
        }
        if (declaration.substance() == null || declaration.substance().isBlank()) {
            throw new RegleMetierViolee("La substance en cause est obligatoire.");
        }
        if (declaration.substance().length() > LONGUEUR_MAXIMALE_DE_LA_SUBSTANCE) {
            throw new RegleMetierViolee("Le nom de la substance ne dépasse pas %d caractères."
                    .formatted(LONGUEUR_MAXIMALE_DE_LA_SUBSTANCE));
        }
        if (declaration.categorie() == null || declaration.criticite() == null) {
            throw new RegleMetierViolee("La catégorie et la criticité sont obligatoires.");
        }
        if (declaration.criticite().exigeLaDescriptionDeLaReaction()
                && (declaration.reaction() == null || declaration.reaction().isBlank())) {
            throw new RegleMetierViolee(
                    "Une allergie potentiellement fatale se consigne avec la réaction observée : "
                            + "« potentiellement fatale » seul n'aide personne à juger.");
        }
        if (declaration.reaction() != null
                && declaration.reaction().length() > LONGUEUR_MAXIMALE_DE_LA_REACTION) {
            throw new RegleMetierViolee("La description de la réaction ne dépasse pas %d caractères."
                    .formatted(LONGUEUR_MAXIMALE_DE_LA_REACTION));
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("La consignation d'une allergie est toujours imputable.");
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
                              String substance, CategorieAllergie categorie, Criticite criticite,
                              String reaction) {
    }

    public static AllergieOuIntolerance consigner(Declaration declaration, String auteur,
                                                  Instant maintenant) {
        return new AllergieOuIntolerance(UUID.randomUUID(),
                Objects.requireNonNull(declaration, "La déclaration est obligatoire."), auteur,
                maintenant);
    }

    /** État persisté, réservé aux adaptateurs d'infrastructure. */
    public record EtatPersiste(Criticite criticite, String reaction, StatutAllergie statut,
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
     */
    public void reviser(StatutAllergie nouveauStatut, Criticite nouvelleCriticite,
                        String nouvelleReaction, String motif, String auteur, Instant maintenant) {
        if (nouveauStatut == null || nouveauStatut == StatutAllergie.CONFIRMEE) {
            throw new RegleMetierViolee(
                    "Une révision infirme ou requalifie ; confirmer à nouveau ne change rien.");
        }
        if (statut != StatutAllergie.CONFIRMEE) {
            throw new RegleMetierViolee(
                    "Cette allergie a déjà été révisée (%s)."
                            .formatted(statut.libelle().toLowerCase(Locale.FRENCH)));
        }
        if (motif == null || motif.isBlank()) {
            throw new RegleMetierViolee("Réviser une allergie demande de dire sur quoi l'on se fonde.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("La révision d'une allergie est toujours imputable.");
        }
        Criticite retenue = nouvelleCriticite == null ? criticite : nouvelleCriticite;
        String reactionRetenue = nouvelleReaction == null || nouvelleReaction.isBlank()
                ? reaction : nouvelleReaction.strip();
        // `reactionRetenue` est soit la réaction d'origine — déjà validée non vide lorsque la
        // criticité l'exigeait —, soit une nouvelle réaction non vide : seule l'absence complète
        // reste possible ici.
        if (nouveauStatut == StatutAllergie.REQUALIFIEE
                && retenue.exigeLaDescriptionDeLaReaction()
                && reactionRetenue == null) {
            throw new RegleMetierViolee(
                    "Requalifier en « potentiellement fatale » exige la réaction observée.");
        }
        this.statut = nouveauStatut;
        this.criticite = retenue;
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
     */
    public boolean sOpposeA(String denominationDuProduit) {
        if (categorie != CategorieAllergie.MEDICAMENT || !statut.estOpposable()) {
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

    public CategorieAllergie categorie() {
        return categorie;
    }

    public Criticite criticite() {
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
