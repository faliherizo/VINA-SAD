package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Autorisation donnée par un usager à un tiers d'accéder à son suivi.
 *
 * <p>Position tenue au document 6 de la réponse à l'avis : <strong>le consentement est un objet du
 * système, pas une case à cocher</strong>. Il est daté, versionné par remplacement, révocable, et sa
 * révocation produit un effet technique immédiat — un accès révoqué cesse d'exister, il n'est pas
 * seulement marqué comme tel.
 *
 * <p>Fait en écriture seule : une révocation n'efface pas le consentement, elle l'horodate. Il reste
 * ainsi possible d'établir a posteriori qui avait accès à quoi, et quand.
 */
public final class Consentement {

    /**
     * Référentiel des types de bénéficiaire, administré par l'établissement (FONC-T03, ex-énumération
     * {@code TypeBeneficiaire}) : à quel titre un tiers reçoit l'accès. La distinction n'est pas
     * cosmétique : le personnel d'une ressource intermédiaire ou d'une résidence privée pour aînés
     * n'est ni employé de l'établissement ni professionnel de la santé, et sa rotation est élevée — la
     * traçabilité par catégorie d'utilisateur est demandée à la section 10.5 de l'avis. Un
     * établissement peut y ajouter ses propres catégories (mandataire, ressource de type familial…).
     */
    public static final String REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE = "type-de-beneficiaire";

    /**
     * Attribut « choix » d'un type de bénéficiaire : le titre sous lequel le tiers figure parmi les
     * correspondants de l'usager, {@link #TITRE_PROCHE_AIDANT} ou {@link #TITRE_MILIEU_DE_VIE}. C'est
     * la seule décision que le code tire du type : il ne lit jamais le code de la valeur.
     */
    public static final String TITRE_DU_CORRESPONDANT = "titreDuCorrespondant";

    /** Le tiers est une personne de l'entourage de l'usager. Défaut de l'attribut. */
    public static final String TITRE_PROCHE_AIDANT = "PROCHE_AIDANT";

    /** Le tiers est du personnel d'un milieu de vie (RI, RPA, RTF…), non un proche. */
    public static final String TITRE_MILIEU_DE_VIE = "MILIEU_DE_VIE";

    private final UUID identifiant;
    private final IdentifiantUsager usager;
    private final IdentifiantEtablissement etablissement;
    private final String beneficiaire;
    private final IdentifiantValeur typeBeneficiaire;
    private final PorteeConsentement portee;
    private final Instant accordeA;
    private final String recueilliPar;

    private Instant revoqueA;
    private String motifRevocation;

    private Consentement(UUID identifiant, IdentifiantUsager usager,
                         IdentifiantEtablissement etablissement, String beneficiaire,
                         IdentifiantValeur typeBeneficiaire, PorteeConsentement portee,
                         Instant accordeA, String recueilliPar) {
        this.identifiant = Objects.requireNonNull(identifiant);
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.consentement.consentement-porte-toujours-son-usager-son",
                    "Un consentement porte toujours son usager et son établissement.");
        }
        if (beneficiaire == null || beneficiaire.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.consentement.beneficiaire-consentement-doit-etre-identifie",
                    "Le bénéficiaire d'un consentement doit être identifié.");
        }
        if (typeBeneficiaire == null || portee == null) {
            throw new RegleMetierViolee("refus.domaine.consentement.type-beneficiaire-portee-obligatoires",
                    "Le type de bénéficiaire et la portée sont obligatoires.");
        }
        if (accordeA == null) {
            throw new RegleMetierViolee("refus.domaine.consentement.date-octroi-consentement-obligatoire",
                    "La date d'octroi d'un consentement est obligatoire.");
        }
        if (recueilliPar == null || recueilliPar.isBlank()) {
            throw new RegleMetierViolee(
                    "refus.domaine.consentement.intervenant-ayant-recueilli-consentement-doit", "L'intervenant ayant recueilli le consentement doit être identifié.");
        }
        this.usager = usager;
        this.etablissement = etablissement;
        this.beneficiaire = beneficiaire;
        this.typeBeneficiaire = typeBeneficiaire;
        this.portee = portee;
        this.accordeA = accordeA;
        this.recueilliPar = recueilliPar;
    }

    public static Consentement accorder(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                                        Beneficiaire beneficiaire, Instant accordeA, String recueilliPar) {
        return new Consentement(UUID.randomUUID(), usager, etablissement, beneficiaire.identifiant(),
                beneficiaire.type(), beneficiaire.portee(), accordeA, recueilliPar);
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs d'infrastructure. */
    public static Consentement reconstituer(UUID identifiant, IdentifiantUsager usager,
                                            IdentifiantEtablissement etablissement,
                                            Beneficiaire beneficiaire, Octroi octroi) {
        Consentement consentement = new Consentement(identifiant, usager, etablissement,
                beneficiaire.identifiant(), beneficiaire.type(), beneficiaire.portee(),
                octroi.accordeA(), octroi.recueilliPar());
        consentement.revoqueA = octroi.revoqueA();
        consentement.motifRevocation = octroi.motifRevocation();
        return consentement;
    }

    /**
     * Bénéficiaire et étendue de son autorisation; {@code type} est une valeur du référentiel
     * {@link #REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE}.
     */
    public record Beneficiaire(String identifiant, IdentifiantValeur type, PorteeConsentement portee) {
    }

    /** Circonstances de l'octroi et, le cas échéant, de la révocation. */
    public record Octroi(Instant accordeA, String recueilliPar, Instant revoqueA, String motifRevocation) {
    }

    /**
     * Révoque le consentement. Irréversible : redonner un accès suppose de recueillir un nouveau
     * consentement, ce qui laisse une trace distincte plutôt que de réactiver l'ancien.
     */
    public void revoquer(String motif, Instant maintenant) {
        if (revoqueA != null) {
            throw new RegleMetierViolee("refus.domaine.consentement.consentement-deja-revoque",
                    "Ce consentement est déjà révoqué.");
        }
        if (maintenant.isBefore(accordeA)) {
            throw new RegleMetierViolee("refus.domaine.consentement.consentement-peut-etre-revoque-avant-avoir-ete",
                    "Un consentement ne peut pas être révoqué avant d'avoir été accordé.");
        }
        revoqueA = maintenant;
        motifRevocation = motif;
    }

    public boolean estActifA(Instant instant) {
        return !instant.isBefore(accordeA) && (revoqueA == null || instant.isBefore(revoqueA));
    }

    public boolean autoriseLaConsultationA(Instant instant) {
        return estActifA(instant) && portee.consultationMesures();
    }

    public boolean autoriseLaSaisieA(Instant instant) {
        return estActifA(instant) && portee.saisieMesures();
    }

    public boolean autoriseLesNotificationsA(Instant instant) {
        return estActifA(instant) && portee.receptionNotifications();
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

    public String beneficiaire() {
        return beneficiaire;
    }

    /** Valeur du référentiel {@link #REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE}. */
    public IdentifiantValeur typeBeneficiaire() {
        return typeBeneficiaire;
    }

    public PorteeConsentement portee() {
        return portee;
    }

    public Instant accordeA() {
        return accordeA;
    }

    public String recueilliPar() {
        return recueilliPar;
    }

    public Optional<Instant> revoqueA() {
        return Optional.ofNullable(revoqueA);
    }

    public Optional<String> motifRevocation() {
        return Optional.ofNullable(motifRevocation);
    }
}
