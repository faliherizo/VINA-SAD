package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Consentement persisté. Fait en écriture seule : une révocation horodate, elle n'efface pas. */
@Entity
@Table(name = "consentement")
public class ConsentementJpa {

    @Id
    private UUID id;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Column(name = "beneficiaire", nullable = false, length = 128)
    private String beneficiaire;

    /** Type de bénéficiaire : valeur du référentiel « type-de-beneficiaire » (FONC-T03), jamais le code. */
    @Column(name = "type_beneficiaire_valeur_id", nullable = false)
    private UUID typeBeneficiaireValeurId;

    @Column(name = "consultation_mesures", nullable = false)
    private boolean consultationMesures;

    @Column(name = "saisie_mesures", nullable = false)
    private boolean saisieMesures;

    @Column(name = "reception_notifications", nullable = false)
    private boolean receptionNotifications;

    /** Consentement de représentation (US-646, ADR-0263) : le proche agit pour l'usager inapte ou mineur. */
    @Column(name = "representation", nullable = false)
    private boolean representation;

    @Column(name = "accorde_a", nullable = false)
    private Instant accordeA;

    @Column(name = "recueilli_par", nullable = false, length = 128)
    private String recueilliPar;

    @Column(name = "revoque_a")
    private Instant revoqueA;

    @Column(name = "motif_revocation", length = 512)
    private String motifRevocation;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getUsagerId() { return usagerId; }
    public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getBeneficiaire() { return beneficiaire; }
    public void setBeneficiaire(String beneficiaire) { this.beneficiaire = beneficiaire; }
    public UUID getTypeBeneficiaireValeurId() { return typeBeneficiaireValeurId; }
    public void setTypeBeneficiaireValeurId(UUID valeur) { this.typeBeneficiaireValeurId = valeur; }
    public boolean isConsultationMesures() { return consultationMesures; }
    public void setConsultationMesures(boolean valeur) { this.consultationMesures = valeur; }
    public boolean isSaisieMesures() { return saisieMesures; }
    public void setSaisieMesures(boolean valeur) { this.saisieMesures = valeur; }
    public boolean isReceptionNotifications() { return receptionNotifications; }
    public void setReceptionNotifications(boolean valeur) { this.receptionNotifications = valeur; }
    public boolean isRepresentation() { return representation; }
    public void setRepresentation(boolean valeur) { this.representation = valeur; }
    public Instant getAccordeA() { return accordeA; }
    public void setAccordeA(Instant accordeA) { this.accordeA = accordeA; }
    public String getRecueilliPar() { return recueilliPar; }
    public void setRecueilliPar(String recueilliPar) { this.recueilliPar = recueilliPar; }
    public Instant getRevoqueA() { return revoqueA; }
    public void setRevoqueA(Instant revoqueA) { this.revoqueA = revoqueA; }
    public String getMotifRevocation() { return motifRevocation; }
    public void setMotifRevocation(String motif) { this.motifRevocation = motif; }
}
