package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Alerte persistée. Les colonnes {@code seuil_borne_inferieure}, {@code seuil_borne_superieure} et
 * {@code version_seuils} sont une <strong>copie</strong> du seuil en vigueur au moment de la
 * génération, jamais une clé étrangère vers le seuil courant : c'est ce qui garantit que modifier
 * les seuils d'un usager ne réécrit pas l'historique (question 15 de l'avis).
 */
@Entity
@Table(name = "alerte")
public class AlerteJpa {

    @Id
    private UUID id;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Column(name = "code_regle", nullable = false, length = 64)
    private String codeRegle;

    @Column(name = "motif", length = 512)
    private String motif;

    @Enumerated(EnumType.STRING)
    @Column(name = "niveau", nullable = false, length = 24)
    private NiveauAlerte niveau;

    @Enumerated(EnumType.STRING)
    @Column(name = "parametre", nullable = false, length = 48)
    private Parametre parametre;

    @Column(name = "valeur_declenchante", precision = 12, scale = 3)
    private BigDecimal valeurDeclenchante;

    @Column(name = "seuil_borne_inferieure", precision = 12, scale = 3)
    private BigDecimal seuilBorneInferieure;

    @Column(name = "seuil_borne_superieure", precision = 12, scale = 3)
    private BigDecimal seuilBorneSuperieure;

    @Column(name = "version_seuils", nullable = false)
    private int versionSeuils;

    @Column(name = "mesure_declenchante")
    private UUID mesureDeclenchante;

    @Column(name = "generee_a", nullable = false)
    private Instant genereeA;

    @Enumerated(EnumType.STRING)
    @Column(name = "etat", nullable = false, length = 24)
    private EtatAlerte etat;

    @Column(name = "equipe_id")
    private UUID equipeId;

    @Column(name = "intervenant_responsable", length = 128)
    private String intervenantResponsable;

    /** Motif de fermeture : valeur du référentiel « motif-de-fermeture-d-alerte » (FONC-T03), jamais le code. */
    @Column(name = "disposition_valeur_id")
    private UUID dispositionValeurId;

    /** Décidé à la fermeture sur l'attribut du motif, puis conservé : le taux relu n'est pas rejugé. */
    @Column(name = "faux_positif", nullable = false)
    private boolean fauxPositif;

    @Column(name = "consultee_a")
    private Instant consulteeA;

    @Column(name = "prise_en_charge_a")
    private Instant priseEnChargeA;

    @Column(name = "fermee_a")
    private Instant fermeeA;

    /*
     * Historique en ajout seul (FONC-T02) : relu ici, écrit par le dépôt ligne par ligne, jamais par
     * cascade — aucune ligne existante n'est réécrite ni effacée (déclencheur Liquibase 062).
     */
    @OneToMany(mappedBy = "alerte", fetch = FetchType.EAGER)
    @OrderBy("survenueA asc")
    private List<TransitionAlerteJpa> transitions = new ArrayList<>();

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getUsagerId() {
        return usagerId;
    }

    public void setUsagerId(UUID usagerId) {
        this.usagerId = usagerId;
    }

    public String getEtablissement() {
        return etablissement;
    }

    public void setEtablissement(String etablissement) {
        this.etablissement = etablissement;
    }

    public String getCodeRegle() {
        return codeRegle;
    }

    public void setCodeRegle(String codeRegle) {
        this.codeRegle = codeRegle;
    }

    public String getMotif() {
        return motif;
    }

    public void setMotif(String motif) {
        this.motif = motif;
    }

    public NiveauAlerte getNiveau() {
        return niveau;
    }

    public void setNiveau(NiveauAlerte niveau) {
        this.niveau = niveau;
    }

    public Parametre getParametre() {
        return parametre;
    }

    public void setParametre(Parametre parametre) {
        this.parametre = parametre;
    }

    public BigDecimal getValeurDeclenchante() {
        return valeurDeclenchante;
    }

    public void setValeurDeclenchante(BigDecimal valeurDeclenchante) {
        this.valeurDeclenchante = valeurDeclenchante;
    }

    public BigDecimal getSeuilBorneInferieure() {
        return seuilBorneInferieure;
    }

    public void setSeuilBorneInferieure(BigDecimal seuilBorneInferieure) {
        this.seuilBorneInferieure = seuilBorneInferieure;
    }

    public BigDecimal getSeuilBorneSuperieure() {
        return seuilBorneSuperieure;
    }

    public void setSeuilBorneSuperieure(BigDecimal seuilBorneSuperieure) {
        this.seuilBorneSuperieure = seuilBorneSuperieure;
    }

    public int getVersionSeuils() {
        return versionSeuils;
    }

    public void setVersionSeuils(int versionSeuils) {
        this.versionSeuils = versionSeuils;
    }

    public UUID getMesureDeclenchante() {
        return mesureDeclenchante;
    }

    public void setMesureDeclenchante(UUID mesureDeclenchante) {
        this.mesureDeclenchante = mesureDeclenchante;
    }

    public Instant getGenereeA() {
        return genereeA;
    }

    public void setGenereeA(Instant genereeA) {
        this.genereeA = genereeA;
    }

    public EtatAlerte getEtat() {
        return etat;
    }

    public void setEtat(EtatAlerte etat) {
        this.etat = etat;
    }

    public UUID getEquipeId() {
        return equipeId;
    }

    public void setEquipeId(UUID equipeId) {
        this.equipeId = equipeId;
    }

    public String getIntervenantResponsable() {
        return intervenantResponsable;
    }

    public void setIntervenantResponsable(String intervenantResponsable) {
        this.intervenantResponsable = intervenantResponsable;
    }

    public UUID getDispositionValeurId() {
        return dispositionValeurId;
    }

    public void setDispositionValeurId(UUID dispositionValeurId) {
        this.dispositionValeurId = dispositionValeurId;
    }

    public boolean isFauxPositif() {
        return fauxPositif;
    }

    public void setFauxPositif(boolean fauxPositif) {
        this.fauxPositif = fauxPositif;
    }

    public Instant getConsulteeA() {
        return consulteeA;
    }

    public void setConsulteeA(Instant consulteeA) {
        this.consulteeA = consulteeA;
    }

    public Instant getPriseEnChargeA() {
        return priseEnChargeA;
    }

    public void setPriseEnChargeA(Instant priseEnChargeA) {
        this.priseEnChargeA = priseEnChargeA;
    }

    public Instant getFermeeA() {
        return fermeeA;
    }

    public void setFermeeA(Instant fermeeA) {
        this.fermeeA = fermeeA;
    }

    public List<TransitionAlerteJpa> getTransitions() {
        return transitions;
    }

    public void setTransitions(List<TransitionAlerteJpa> transitions) {
        this.transitions = transitions;
    }
}
