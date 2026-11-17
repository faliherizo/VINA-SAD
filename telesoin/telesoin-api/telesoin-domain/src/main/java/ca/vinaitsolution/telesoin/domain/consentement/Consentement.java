package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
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

    private final UUID identifiant;
    private final IdentifiantUsager usager;
    private final IdentifiantEtablissement etablissement;
    private final String beneficiaire;
    private final TypeBeneficiaire typeBeneficiaire;
    private final PorteeConsentement portee;
    private final Instant accordeA;
    private final String recueilliPar;

    private Instant revoqueA;
    private String motifRevocation;

    private Consentement(UUID identifiant, IdentifiantUsager usager,
                         IdentifiantEtablissement etablissement, String beneficiaire,
                         TypeBeneficiaire typeBeneficiaire, PorteeConsentement portee,
                         Instant accordeA, String recueilliPar) {
        this.identifiant = Objects.requireNonNull(identifiant);
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("Un consentement porte toujours son usager et son établissement.");
        }
        if (beneficiaire == null || beneficiaire.isBlank()) {
            throw new RegleMetierViolee("Le bénéficiaire d'un consentement doit être identifié.");
        }
        if (typeBeneficiaire == null || portee == null) {
            throw new RegleMetierViolee("Le type de bénéficiaire et la portée sont obligatoires.");
        }
        if (accordeA == null) {
            throw new RegleMetierViolee("La date d'octroi d'un consentement est obligatoire.");
        }
        if (recueilliPar == null || recueilliPar.isBlank()) {
            throw new RegleMetierViolee(
                    "L'intervenant ayant recueilli le consentement doit être identifié.");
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

    /** Bénéficiaire et étendue de son autorisation. */
    public record Beneficiaire(String identifiant, TypeBeneficiaire type, PorteeConsentement portee) {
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
            throw new RegleMetierViolee("Ce consentement est déjà révoqué.");
        }
        if (maintenant.isBefore(accordeA)) {
            throw new RegleMetierViolee("Un consentement ne peut pas être révoqué avant d'avoir été accordé.");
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

    public TypeBeneficiaire typeBeneficiaire() {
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
