package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Occurrence attendue matérialisée — décision d'architecture AD-04. */
@Entity
@Table(name = "mesure_attendue")
public class MesureAttendueJpa {

    @Id
    private UUID id;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "parametre", nullable = false, length = 48)
    private Parametre parametre;

    @Column(name = "echeance", nullable = false)
    private Instant echeance;

    @Column(name = "tolerance_secondes", nullable = false)
    private long toleranceSecondes;

    @Column(name = "version_protocole", nullable = false)
    private int versionProtocole;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 32)
    private StatutMesureAttendue statut;

    @Column(name = "resolue_a")
    private Instant resolueA;

    @Column(name = "mesure_rattachee")
    private UUID mesureRattachee;

    /** Horodatage de la bascule « non prise » -> « prise mais non transmise ». */
    @Column(name = "bascule_retroactive_a")
    private Instant basculeRetroactiveA;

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

    public Parametre getParametre() {
        return parametre;
    }

    public void setParametre(Parametre parametre) {
        this.parametre = parametre;
    }

    public Instant getEcheance() {
        return echeance;
    }

    public void setEcheance(Instant echeance) {
        this.echeance = echeance;
    }

    public long getToleranceSecondes() {
        return toleranceSecondes;
    }

    public void setToleranceSecondes(long toleranceSecondes) {
        this.toleranceSecondes = toleranceSecondes;
    }

    public int getVersionProtocole() {
        return versionProtocole;
    }

    public void setVersionProtocole(int versionProtocole) {
        this.versionProtocole = versionProtocole;
    }

    public StatutMesureAttendue getStatut() {
        return statut;
    }

    public void setStatut(StatutMesureAttendue statut) {
        this.statut = statut;
    }

    public Instant getResolueA() {
        return resolueA;
    }

    public void setResolueA(Instant resolueA) {
        this.resolueA = resolueA;
    }

    public UUID getMesureRattachee() {
        return mesureRattachee;
    }

    public void setMesureRattachee(UUID mesureRattachee) {
        this.mesureRattachee = mesureRattachee;
    }

    public Instant getBasculeRetroactiveA() {
        return basculeRetroactiveA;
    }

    public void setBasculeRetroactiveA(Instant basculeRetroactiveA) {
        this.basculeRetroactiveA = basculeRetroactiveA;
    }
}
