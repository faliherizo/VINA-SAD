package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Une invitation au portail (US-642, Liquibase 372 / 373) : ses empreintes, jamais ses secrets. Les colonnes du
 * proche restent nulles pour une invitation de l'usager.
 */
@Entity
@Table(name = "invitation_au_portail_usager")
public class InvitationAuPortailDeLUsagerJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "nature", length = 16, nullable = false)
    private String nature;

    @Column(name = "nom_du_proche", length = 128)
    private String nomDuProche;

    @Column(name = "consultation")
    private Boolean consultation;

    @Column(name = "saisie")
    private Boolean saisie;

    @Column(name = "notifications")
    private Boolean notifications;

    /** Portée de représentation promise au proche (US-646, ADR-0263); nulle pour l'usager. */
    @Column(name = "representation")
    private Boolean representation;

    @Column(name = "type_beneficiaire_id")
    private UUID typeBeneficiaireId;

    @Column(name = "empreinte_du_jeton", length = 64, nullable = false)
    private String empreinteDuJeton;

    @Column(name = "empreinte_du_code", length = 64, nullable = false)
    private String empreinteDuCode;

    @Column(name = "emise_a", nullable = false)
    private Instant emiseA;

    @Column(name = "echeance", nullable = false)
    private Instant echeance;

    @Column(name = "emise_par", length = 128, nullable = false)
    private String emisePar;

    @Column(name = "revoquee_a")
    private Instant revoqueeA;

    @Column(name = "revoquee_par", length = 128)
    private String revoqueePar;

    @Column(name = "consommee_a")
    private Instant consommeeA;

    @Column(name = "origine", length = 24, nullable = false)
    private String origine;

    @Column(name = "echecs_d_activation", nullable = false)
    private int echecsDActivation;

    @Column(name = "compte_ouvert", length = 128)
    private String compteOuvert;

    @Column(name = "second_facteur_impose", nullable = false)
    private boolean secondFacteurImpose;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public UUID getUsagerId() { return usagerId; }
    public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
    public String getNature() { return nature; }
    public void setNature(String nature) { this.nature = nature; }
    public String getNomDuProche() { return nomDuProche; }
    public void setNomDuProche(String nomDuProche) { this.nomDuProche = nomDuProche; }
    public Boolean getConsultation() { return consultation; }
    public void setConsultation(Boolean consultation) { this.consultation = consultation; }
    public Boolean getSaisie() { return saisie; }
    public void setSaisie(Boolean saisie) { this.saisie = saisie; }
    public Boolean getNotifications() { return notifications; }
    public void setNotifications(Boolean notifications) { this.notifications = notifications; }
    public Boolean getRepresentation() { return representation; }
    public void setRepresentation(Boolean representation) { this.representation = representation; }
    public UUID getTypeBeneficiaireId() { return typeBeneficiaireId; }
    public void setTypeBeneficiaireId(UUID typeBeneficiaireId) { this.typeBeneficiaireId = typeBeneficiaireId; }
    public String getEmpreinteDuJeton() { return empreinteDuJeton; }
    public void setEmpreinteDuJeton(String empreinteDuJeton) { this.empreinteDuJeton = empreinteDuJeton; }
    public String getEmpreinteDuCode() { return empreinteDuCode; }
    public void setEmpreinteDuCode(String empreinteDuCode) { this.empreinteDuCode = empreinteDuCode; }
    public Instant getEmiseA() { return emiseA; }
    public void setEmiseA(Instant emiseA) { this.emiseA = emiseA; }
    public Instant getEcheance() { return echeance; }
    public void setEcheance(Instant echeance) { this.echeance = echeance; }
    public String getEmisePar() { return emisePar; }
    public void setEmisePar(String emisePar) { this.emisePar = emisePar; }
    public Instant getRevoqueeA() { return revoqueeA; }
    public void setRevoqueeA(Instant revoqueeA) { this.revoqueeA = revoqueeA; }
    public String getRevoqueePar() { return revoqueePar; }
    public void setRevoqueePar(String revoqueePar) { this.revoqueePar = revoqueePar; }
    public Instant getConsommeeA() { return consommeeA; }
    public void setConsommeeA(Instant consommeeA) { this.consommeeA = consommeeA; }
    public String getOrigine() { return origine; }
    public void setOrigine(String origine) { this.origine = origine; }
    public int getEchecsDActivation() { return echecsDActivation; }
    public void setEchecsDActivation(int echecsDActivation) { this.echecsDActivation = echecsDActivation; }
    public String getCompteOuvert() { return compteOuvert; }
    public void setCompteOuvert(String compteOuvert) { this.compteOuvert = compteOuvert; }
    public boolean isSecondFacteurImpose() { return secondFacteurImpose; }
    public void setSecondFacteurImpose(boolean secondFacteurImpose) { this.secondFacteurImpose = secondFacteurImpose; }
}
