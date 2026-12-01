package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Consultation consignée au dossier : qui a vu la personne, pourquoi, ce qui a été constaté, ce qui a
 * été décidé.
 *
 * <p>Trois traits repris de la fiche d'appel du socle Info-Santé, parce qu'ils y sont justes :
 *
 * <ul>
 *   <li>elle cite le <strong>référentiel appliqué avec sa version</strong> — un protocole révisé ne
 *       réécrit pas les consultations passées ;</li>
 *   <li>elle <strong>fige le contexte clinique</strong> à la clôture (décision AD-34) : les problèmes
 *       actifs et la médication tels qu'ils étaient connus, non tels qu'ils sont aujourd'hui ;</li>
 *   <li>elle conserve les <strong>signes vitaux avec leur unité et leur voie</strong>.</li>
 * </ul>
 *
 * <p>Une consultation close ne se modifie plus. Une correction produit une consultation
 * <em>rectificative</em> qui désigne la précédente — même règle que {@code NoteIntervention}
 * (AD-24), et pour la même raison : effacer détruit la trace de ce qui était su au moment de la
 * décision.
 */
public final class Consultation {

    public static final int LONGUEUR_MAXIMALE_DU_MOTIF = 500;
    public static final int LONGUEUR_MAXIMALE_DU_CONSTAT = 4_000;
    public static final int LONGUEUR_MAXIMALE_DE_LA_SUITE = 1_000;

    /**
     * Antériorité maximale d'une saisie différée.
     *
     * <p>La saisie différée existe — le socle la prévoit explicitement — et refuser une consultation
     * d'hier soir consignée ce matin serait absurde. Au-delà de trois mois, en revanche, il s'agit
     * presque toujours d'une année mal frappée, et la consultation se rangerait au mauvais endroit
     * dans une chronologie que personne ne relit.
     */
    public static final Duration ANTERIORITE_MAXIMALE = Duration.ofDays(90);

    private final UUID identifiant;
    private final IdentifiantUsager usager;
    private final IdentifiantEtablissement etablissement;
    /** Référentiel des types de consultation (ex-énumération, FONC-T03). */
    public static final String REFERENTIEL_DU_TYPE = "type-de-consultation";

    /**
     * Référentiel des niveaux d'urgence retenus à la clôture (ex-énumération {@code NiveauDUrgence},
     * FONC-T03). Distinct des niveaux d'alerte : une alerte est produite par une règle sur un seuil,
     * ce niveau-ci est le <strong>jugement d'une personne</strong> — une liste que l'établissement
     * administre, non la sortie d'un algorithme.
     */
    public static final String REFERENTIEL_DU_NIVEAU_D_URGENCE = "niveau-d-urgence";

    /**
     * Attribut booléen d'un niveau d'urgence : une suite doit être décidée. Conclure « consultation
     * immédiate » et laisser la suite vide produit une consultation qui alarme sans rien engager.
     */
    public static final String EXIGE_UNE_SUITE = "exigeUneSuite";

    private final IdentifiantValeur type;
    private final String motif;
    private final Instant realiseeA;
    private final Instant consigneeA;
    private final String auteur;
    private final SignesVitaux signesVitaux;
    private final ReferentielApplique referentiel;
    private final UUID consultationRectifiee;

    private StatutConsultation statut;
    private String constat;
    private IdentifiantValeur niveauDUrgence;
    private String suite;
    private Instant closeA;
    private ContexteFige contexteFige;
    private UUID rectifieePar;

    private Consultation(UUID identifiant, Ouverture ouverture, Instant consigneeA) {
        this.identifiant = Objects.requireNonNull(identifiant, "L'identifiant est obligatoire.");
        if (ouverture.usager() == null || ouverture.etablissement() == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.consultation-porte-toujours-son-usager-son", "Une consultation porte toujours son usager et son établissement.");
        }
        if (ouverture.type() == null) {
            throw new RegleMetierViolee("refus.domaine.sante.type-consultation-obligatoire",
                    "Le type de consultation est obligatoire.");
        }
        if (ouverture.motif() == null || ouverture.motif().isBlank()) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.motif-obligatoire-consultation-sans-motif", "Le motif est obligatoire : une consultation sans motif ne raconte rien.");
        }
        if (ouverture.motif().length() > LONGUEUR_MAXIMALE_DU_MOTIF) {
            throw new RegleMetierViolee("refus.domaine.sante.motif-depasse-caracteres",
                    "Le motif ne dépasse pas {{longueurMaximaleDuMotif}} caractères.",
                    ParametreDeRefus.texte("longueurMaximaleDuMotif", String.valueOf(LONGUEUR_MAXIMALE_DU_MOTIF)));
        }
        if (ouverture.realiseeA() == null) {
            throw new RegleMetierViolee("refus.domaine.sante.date-realisation-obligatoire",
                    "La date de réalisation est obligatoire.");
        }
        if (ouverture.auteur() == null || ouverture.auteur().isBlank()) {
            throw new RegleMetierViolee("refus.domaine.sante.consultation-toujours-imputable",
                    "Une consultation est toujours imputable.");
        }
        Objects.requireNonNull(consigneeA, "L'horodatage de consignation est obligatoire.");

        this.usager = ouverture.usager();
        this.etablissement = ouverture.etablissement();
        this.type = ouverture.type();
        this.motif = ouverture.motif().strip();
        this.realiseeA = ouverture.realiseeA();
        this.auteur = ouverture.auteur().strip();
        this.consigneeA = consigneeA;
        this.signesVitaux = ouverture.signesVitaux() == null
                ? SignesVitaux.aucun() : ouverture.signesVitaux();
        this.referentiel = ouverture.referentiel();
        this.consultationRectifiee = ouverture.consultationRectifiee();
        this.statut = StatutConsultation.EN_COURS;
    }

    public record Ouverture(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                            IdentifiantValeur type, String motif, Instant realiseeA, String auteur,
                            SignesVitaux signesVitaux, ReferentielApplique referentiel,
                            UUID consultationRectifiee) {
    }

    /** Référentiel clinique appliqué, avec la version en vigueur au moment de l'application. */
    public record ReferentielApplique(String code, String titre, int version) {

        public ReferentielApplique {
            if (code == null || code.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.sante.referentiel-applique-porte-son-code",
                        "Un référentiel appliqué porte son code.");
            }
            if (version <= 0) {
                throw new RegleMetierViolee(
                        "refus.domaine.sante.referentiel-applique-porte-sa-version-sans", "Un référentiel appliqué porte sa version : sans elle, une révision "
                                + "ultérieure rendrait la consultation incompréhensible.");
            }
            code = code.strip();
            titre = titre == null || titre.isBlank() ? code : titre.strip();
        }
    }

    /**
     * Instantané du dossier au moment de la clôture (AD-34).
     *
     * <p>Copie assumée : sans elle, résoudre un problème aujourd'hui ferait disparaître de la
     * consultation de mars le problème sur lequel la décision reposait.
     */
    public record ContexteFige(List<String> problemesActifs, List<String> medicationActive,
                               List<String> allergies) {

        public ContexteFige {
            problemesActifs = problemesActifs == null ? List.of() : List.copyOf(problemesActifs);
            medicationActive = medicationActive == null ? List.of() : List.copyOf(medicationActive);
            allergies = allergies == null ? List.of() : List.copyOf(allergies);
        }
    }

    public static Consultation consigner(Ouverture ouverture, Instant maintenant) {
        Objects.requireNonNull(ouverture, "L'ouverture est obligatoire.");
        if (ouverture.realiseeA() != null) {
            if (ouverture.realiseeA().isAfter(maintenant)) {
                throw new RegleMetierViolee(
                        "refus.domaine.sante.date-realisation-peut-etre-futur", "La date de réalisation ne peut pas être dans le futur.");
            }
            if (ouverture.realiseeA().isBefore(maintenant.minus(ANTERIORITE_MAXIMALE))) {
                throw new RegleMetierViolee("refus.domaine.sante.consultation-plus-jours-consigne-plus-verifiez-annee",
                        "Une consultation de plus de {{anterioriteMaximale}} jours ne se consigne plus : vérifiez l'année.",
                        ParametreDeRefus.texte("anterioriteMaximale", String.valueOf(ANTERIORITE_MAXIMALE.toDays())));
            }
        }
        return new Consultation(UUID.randomUUID(), ouverture, maintenant);
    }

    /** État persisté, réservé aux adaptateurs d'infrastructure. */
    public record EtatPersiste(StatutConsultation statut, String constat,
                               IdentifiantValeur niveauDUrgence, String suite, Instant closeA,
                               ContexteFige contexteFige, UUID rectifieePar) {
    }

    public static Consultation reconstituer(UUID identifiant, Ouverture ouverture,
                                            Instant consigneeA, EtatPersiste persiste) {
        Consultation consultation = new Consultation(identifiant, ouverture, consigneeA);
        consultation.statut = persiste.statut() == null
                ? StatutConsultation.EN_COURS : persiste.statut();
        consultation.constat = persiste.constat();
        consultation.niveauDUrgence = persiste.niveauDUrgence();
        consultation.suite = persiste.suite();
        consultation.closeA = persiste.closeA();
        consultation.contexteFige = persiste.contexteFige();
        consultation.rectifieePar = persiste.rectifieePar();
        return consultation;
    }

    /**
     * Conclut la consultation et fige le contexte clinique.
     *
     * <p>Le contexte est figé <strong>à la clôture</strong> et non à l'ouverture : entre les deux,
     * l'intervenante consigne souvent un problème ou un médicament qu'elle vient d'apprendre, et le
     * figer trop tôt manquerait précisément ce que la consultation a découvert.
     */
    public void clore(Conclusion conclusion, ContexteFige contexte, Instant maintenant) {
        if (statut != StatutConsultation.EN_COURS) {
            throw new RegleMetierViolee("refus.domaine.sante.consultation-deja-close",
                    "Cette consultation est déjà close.");
        }
        Objects.requireNonNull(conclusion, "La conclusion est obligatoire.");
        if (conclusion.constat() == null || conclusion.constat().isBlank()) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.conclure-consultation-demande-enoncer-constat", "Conclure une consultation demande d'énoncer le constat.");
        }
        if (conclusion.constat().length() > LONGUEUR_MAXIMALE_DU_CONSTAT) {
            throw new RegleMetierViolee("refus.domaine.sante.constat-depasse-caracteres",
                    "Le constat ne dépasse pas {{longueurMaximaleDuConstat}} caractères.",
                    ParametreDeRefus.texte("longueurMaximaleDuConstat", String.valueOf(LONGUEUR_MAXIMALE_DU_CONSTAT)));
        }
        if (conclusion.niveauDUrgence() == null) {
            throw new RegleMetierViolee("refus.domaine.sante.niveau-urgence-retenu-obligatoire",
                    "Le niveau d'urgence retenu est obligatoire.");
        }
        boolean suiteFournie = conclusion.suite() != null && !conclusion.suite().isBlank();
        if (conclusion.niveauDUrgence().attributVrai(EXIGE_UNE_SUITE) && !suiteFournie) {
            throw new RegleMetierViolee("refus.domaine.sante.sans-suite-decidee-alarme-sans-rien-engager",
                    "« {{conclusion}} » sans suite décidée alarme sans rien engager.",
                    ParametreDeRefus.texte("conclusion", String.valueOf(conclusion.niveauDUrgence().libelles().francais())));
        }
        if (suiteFournie && conclusion.suite().length() > LONGUEUR_MAXIMALE_DE_LA_SUITE) {
            throw new RegleMetierViolee("refus.domaine.sante.suite-decidee-depasse-caracteres",
                    "La suite décidée ne dépasse pas {{longueurMaximaleDeLaSuite}} caractères.",
                    ParametreDeRefus.texte("longueurMaximaleDeLaSuite", String.valueOf(LONGUEUR_MAXIMALE_DE_LA_SUITE)));
        }
        this.constat = conclusion.constat().strip();
        this.niveauDUrgence = conclusion.niveauDUrgence().id();
        this.suite = suiteFournie ? conclusion.suite().strip() : null;
        this.contexteFige = contexte == null ? new ContexteFige(List.of(), List.of(), List.of())
                : contexte;
        this.closeA = Objects.requireNonNull(maintenant, "L'horodatage est obligatoire.");
        this.statut = StatutConsultation.CLOSE;
    }

    /**
     * Ce que la personne conclut. Le niveau d'urgence est la valeur <em>lue</em> du référentiel :
     * son attribut {@link #EXIGE_UNE_SUITE} décide, et seul son identifiant est conservé.
     */
    public record Conclusion(String constat, ValeurDeReferentiel niveauDUrgence, String suite) {
    }

    /**
     * Désigne la consultation qui rectifie celle-ci.
     *
     * <p>Une consultation ne se rectifie qu'une fois : rectifier la rectification est le chemin
     * normal, et il conserve l'ordre des corrections. Autoriser plusieurs rectifications d'une même
     * consultation produirait un dossier où l'on ne saurait plus laquelle fait foi.
     */
    public void marquerRectifieePar(UUID rectification) {
        Objects.requireNonNull(rectification, "La rectification est obligatoire.");
        // L'ordre des vérifications porte le message : une consultation déjà rectifiée est aussi
        // « pas close », et l'annoncer ainsi enverrait chercher une clôture qui a bien eu lieu.
        if (rectifieePar != null) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.consultation-deja-ete-rectifiee-rectifiez-plutot", "Cette consultation a déjà été rectifiée. Rectifiez plutôt sa rectification.");
        }
        if (statut != StatutConsultation.CLOSE) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.seule-consultation-close-rectifie-celle-ci", "Seule une consultation close se rectifie : celle-ci est encore en cours.");
        }
        if (rectification.equals(identifiant)) {
            throw new RegleMetierViolee("refus.domaine.sante.consultation-rectifie-meme",
                    "Une consultation ne se rectifie pas elle-même.");
        }
        this.rectifieePar = rectification;
        this.statut = StatutConsultation.RECTIFIEE;
    }

    public boolean estClose() {
        return statut == StatutConsultation.CLOSE || statut == StatutConsultation.RECTIFIEE;
    }

    public boolean faitFoi() {
        return statut == StatutConsultation.CLOSE;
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

    public IdentifiantValeur type() {
        return type;
    }

    public String motif() {
        return motif;
    }

    public Instant realiseeA() {
        return realiseeA;
    }

    public Instant consigneeA() {
        return consigneeA;
    }

    public String auteur() {
        return auteur;
    }

    public SignesVitaux signesVitaux() {
        return signesVitaux;
    }

    public Optional<ReferentielApplique> referentiel() {
        return Optional.ofNullable(referentiel);
    }

    public StatutConsultation statut() {
        return statut;
    }

    public Optional<String> constat() {
        return Optional.ofNullable(constat);
    }

    public Optional<IdentifiantValeur> niveauDUrgence() {
        return Optional.ofNullable(niveauDUrgence);
    }

    public Optional<String> suite() {
        return Optional.ofNullable(suite);
    }

    public Optional<Instant> closeA() {
        return Optional.ofNullable(closeA);
    }

    public Optional<ContexteFige> contexteFige() {
        return Optional.ofNullable(contexteFige);
    }

    public Optional<UUID> consultationRectifiee() {
        return Optional.ofNullable(consultationRectifiee);
    }

    public Optional<UUID> rectifieePar() {
        return Optional.ofNullable(rectifieePar);
    }
}
