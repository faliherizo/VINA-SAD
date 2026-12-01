package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Problème de santé consigné au dossier d'un usager — la « fiche maladie » du langage courant.
 *
 * <p>Il remplace le champ de texte libre {@code diagnostic} du socle existant (décision AD-32). Le
 * texte demeure, comme <em>précision</em>, mais il n'est plus seul à porter l'information : un
 * problème est daté, imputable, éventuellement codé, et il a un cycle de vie. C'est ce qui permet de
 * répondre à « depuis quand ? » et à « combien de personnes de la cohorte ? », que sept champs de
 * texte ne permettaient pas.
 *
 * <p><strong>Rien ne s'efface.</strong> Une saisie erronée se marque comme telle, avec un motif :
 * effacer un diagnostic rendrait incompréhensible la décision qui s'y appuyait, ce qu'une revue
 * d'incident cherche précisément à reconstituer (même raison qu'AD-24 pour les notes d'intervention).
 */
public final class ProblemeDeSante {

    /** Au-delà, ce n'est plus un libellé de problème mais une note clinique. */
    public static final int LONGUEUR_MAXIMALE_DU_LIBELLE = 200;
    public static final int LONGUEUR_MAXIMALE_DE_LA_PRECISION = 2_000;

    private final UUID identifiant;
    private final IdentifiantUsager usager;
    private final IdentifiantEtablissement etablissement;
    private final String libelle;
    private final Codification codification;
    private final Instant constateA;
    private final Instant consigneA;
    private final String consignePar;
    private final String precision;

    private StatutProbleme statut;
    private Instant resoluA;
    private String resoluPar;
    private String motifDErreur;
    private String marqueErronePar;

    private ProblemeDeSante(UUID identifiant, Description description, Consignation consignation) {
        this.identifiant = Objects.requireNonNull(identifiant, "L'identifiant est obligatoire.");
        if (description.usager() == null || description.etablissement() == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.probleme-sante-porte-toujours-son-usager-son", "Un problème de santé porte toujours son usager et son établissement.");
        }
        if (description.libelle() == null || description.libelle().isBlank()) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.probleme-sans-libelle-dit-quoi-personne-souffre", "Un problème sans libellé ne dit pas de quoi la personne souffre.");
        }
        if (description.libelle().length() > LONGUEUR_MAXIMALE_DU_LIBELLE) {
            throw new RegleMetierViolee("refus.domaine.sante.libelle-probleme-depasse-caracteres-dela-c-note",
                    "Le libellé d'un problème ne dépasse pas {{longueurMaximaleDuLibelle}} caractères ; au-delà, c'est une note.",
                    ParametreDeRefus.texte("longueurMaximaleDuLibelle", String.valueOf(LONGUEUR_MAXIMALE_DU_LIBELLE)));
        }
        if (description.precision() != null
                && description.precision().length() > LONGUEUR_MAXIMALE_DE_LA_PRECISION) {
            throw new RegleMetierViolee("refus.domaine.sante.precision-depasse-caracteres",
                    "La précision ne dépasse pas {{longueurMaximaleDeLaPrecision}} caractères.",
                    ParametreDeRefus.texte("longueurMaximaleDeLaPrecision", String.valueOf(LONGUEUR_MAXIMALE_DE_LA_PRECISION)));
        }
        if (description.constateA() == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.date-constatation-obligatoire-probleme-sans-date", "La date de constatation est obligatoire : un problème sans date ne se situe pas "
                            + "dans l'histoire de la personne.");
        }
        if (consignation.consignePar() == null || consignation.consignePar().isBlank()) {
            throw new RegleMetierViolee("refus.domaine.sante.consignation-probleme-toujours-imputable",
                    "La consignation d'un problème est toujours imputable.");
        }
        if (consignation.consigneA() == null) {
            throw new RegleMetierViolee("refus.domaine.sante.horodatage-consignation-obligatoire",
                    "L'horodatage de la consignation est obligatoire.");
        }
        this.usager = description.usager();
        this.etablissement = description.etablissement();
        this.libelle = description.libelle().strip();
        this.codification = description.codification();
        this.constateA = description.constateA();
        this.precision = description.precision() == null || description.precision().isBlank()
                ? null : description.precision().strip();
        this.consigneA = consignation.consigneA();
        this.consignePar = consignation.consignePar().strip();
        this.statut = StatutProbleme.ACTIF;
    }

    /** Ce que le problème énonce. */
    public record Description(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                              String libelle, Codification codification, Instant constateA,
                              String precision) {
    }

    /** Qui l'a consigné, et quand. */
    public record Consignation(String consignePar, Instant consigneA) {
    }

    /**
     * Consigne un problème.
     *
     * <p>La date de constatation ne peut pas être postérieure au moment de la saisie : un problème
     * constaté « demain » se range au mauvais endroit dans la chronologie, et personne ne l'y
     * cherche.
     */
    public static ProblemeDeSante consigner(Description description, String auteur,
                                            Instant maintenant) {
        if (description != null && description.constateA() != null
                && description.constateA().isAfter(maintenant)) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.date-constatation-peut-etre-futur", "La date de constatation ne peut pas être dans le futur.");
        }
        return new ProblemeDeSante(UUID.randomUUID(),
                Objects.requireNonNull(description, "La description est obligatoire."),
                new Consignation(auteur, maintenant));
    }

    /** État persisté, réservé aux adaptateurs d'infrastructure. */
    public record EtatPersiste(StatutProbleme statut, Instant resoluA, String resoluPar,
                               String motifDErreur, String marqueErronePar) {
    }

    public static ProblemeDeSante reconstituer(UUID identifiant, Description description,
                                               Consignation consignation, EtatPersiste persiste) {
        ProblemeDeSante probleme = new ProblemeDeSante(identifiant, description, consignation);
        probleme.statut = persiste.statut() == null ? StatutProbleme.ACTIF : persiste.statut();
        probleme.resoluA = persiste.resoluA();
        probleme.resoluPar = persiste.resoluPar();
        probleme.motifDErreur = persiste.motifDErreur();
        probleme.marqueErronePar = persiste.marqueErronePar();
        return probleme;
    }

    /**
     * Marque le problème résolu.
     *
     * <p>La date est exigée : « résolu, on ne sait quand » ne permet pas de dire si l'épisode couvre
     * la période qu'on analyse, ce qui est la seule question qu'on pose à une date de résolution.
     */
    public void resoudre(Instant resolutionA, String auteur, Instant maintenant) {
        exigerStatut(StatutProbleme.ACTIF, "Seul un problème actif se résout.");
        if (resolutionA == null) {
            throw new RegleMetierViolee("refus.domaine.sante.date-resolution-obligatoire",
                    "La date de résolution est obligatoire.");
        }
        if (resolutionA.isBefore(constateA)) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.probleme-resout-avant-avoir-ete-constate", "Un problème ne se résout pas avant d'avoir été constaté.");
        }
        if (resolutionA.isAfter(maintenant)) {
            throw new RegleMetierViolee("refus.domaine.sante.date-resolution-peut-etre-futur",
                    "La date de résolution ne peut pas être dans le futur.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.sante.resolution-probleme-toujours-imputable",
                    "La résolution d'un problème est toujours imputable.");
        }
        this.statut = StatutProbleme.RESOLU;
        this.resoluA = resolutionA;
        this.resoluPar = auteur.strip();
    }

    /**
     * Signale que le problème a été consigné par erreur.
     *
     * <p>Le motif est obligatoire, et c'est ce qui distingue cette opération d'une suppression : sans
     * motif, la personne suivante voit une ligne barrée sans savoir si c'était une faute de frappe ou
     * une confusion de dossier.
     */
    public void marquerErrone(String motif, String auteur, Instant maintenant) {
        if (statut == StatutProbleme.ERRONE) {
            throw new RegleMetierViolee("refus.domaine.sante.probleme-deja-signale-comme-consigne-erreur",
                    "Ce problème est déjà signalé comme consigné par erreur.");
        }
        if (motif == null || motif.isBlank()) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.signaler-erreur-consignation-demande-dire", "Signaler une erreur de consignation demande de dire laquelle.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.sante.signalement-toujours-imputable",
                    "Ce signalement est toujours imputable.");
        }
        Objects.requireNonNull(maintenant, "L'horodatage est obligatoire.");
        this.statut = StatutProbleme.ERRONE;
        this.motifDErreur = motif.strip();
        this.marqueErronePar = auteur.strip();
    }

    private void exigerStatut(StatutProbleme attendu, String message) {
        if (statut != attendu) {
            throw new RegleMetierViolee(
                    message + " Celui-ci est : " + statut.libelle().toLowerCase(java.util.Locale.FRENCH) + ".");
        }
    }

    public boolean estActif() {
        return statut.compteDansLaSituationCourante();
    }

    /** Clé de doublon : la codification, quand elle existe. Un libellé libre n'est pas une identité. */
    public Optional<String> cleDeDoublon() {
        return Optional.ofNullable(codification).map(Codification::cle);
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

    public String libelle() {
        return libelle;
    }

    public Optional<Codification> codification() {
        return Optional.ofNullable(codification);
    }

    public Instant constateA() {
        return constateA;
    }

    public Instant consigneA() {
        return consigneA;
    }

    public String consignePar() {
        return consignePar;
    }

    public Optional<String> precision() {
        return Optional.ofNullable(precision);
    }

    public StatutProbleme statut() {
        return statut;
    }

    public Optional<Instant> resoluA() {
        return Optional.ofNullable(resoluA);
    }

    public Optional<String> resoluPar() {
        return Optional.ofNullable(resoluPar);
    }

    public Optional<String> motifDErreur() {
        return Optional.ofNullable(motifDErreur);
    }

    public Optional<String> marqueErronePar() {
        return Optional.ofNullable(marqueErronePar);
    }
}
