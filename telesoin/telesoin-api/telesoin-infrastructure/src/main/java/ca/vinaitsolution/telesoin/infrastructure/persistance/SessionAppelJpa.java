package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.EtatAppel;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Session d'appel audio ou vidéo.
 *
 * <p>Aucune colonne d'enregistrement : il n'y a rien à enregistrer, et l'absence de colonne rend la
 * garantie visible dans le schéma. Un champ « enregistrement » à faux serait un champ qu'on peut
 * mettre à vrai.
 */
@Entity
@Table(name = "session_appel")
public class SessionAppelJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "usager_id", nullable = false, updatable = false)
    private UUID usagerId;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    /** Valeur du référentiel « nature-d-appel » (FONC-T03) : l'identifiant, jamais le code. */
    @Column(name = "nature_valeur_id", nullable = false, updatable = false)
    private UUID natureValeurId;

    @Column(name = "avec_video", nullable = false, updatable = false)
    private boolean avecVideo;

    @Column(name = "ouvert_par", nullable = false, updatable = false, length = 128)
    private String ouvertPar;

    @Column(name = "ouvert_a", nullable = false, updatable = false)
    private Instant ouvertA;

    @Column(name = "alerte_liee", updatable = false)
    private UUID alerteLiee;

    @Enumerated(EnumType.STRING)
    @Column(name = "etat", nullable = false, length = 16)
    private EtatAppel etat;

    @Column(name = "demarre_a")
    private Instant demarreA;

    @Column(name = "termine_a")
    private Instant termineA;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "session_appel_participant",
            joinColumns = @JoinColumn(name = "appel_id"))
    @Column(name = "participant", length = 128)
    private Set<String> participants = new LinkedHashSet<>();

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public UUID getUsagerId() { return usagerId; }
    public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public UUID getNatureValeurId() { return natureValeurId; }
    public void setNatureValeurId(UUID natureValeurId) { this.natureValeurId = natureValeurId; }
    public boolean isAvecVideo() { return avecVideo; }
    public void setAvecVideo(boolean avecVideo) { this.avecVideo = avecVideo; }
    public String getOuvertPar() { return ouvertPar; }
    public void setOuvertPar(String ouvertPar) { this.ouvertPar = ouvertPar; }
    public Instant getOuvertA() { return ouvertA; }
    public void setOuvertA(Instant ouvertA) { this.ouvertA = ouvertA; }
    public UUID getAlerteLiee() { return alerteLiee; }
    public void setAlerteLiee(UUID alerteLiee) { this.alerteLiee = alerteLiee; }
    public EtatAppel getEtat() { return etat; }
    public void setEtat(EtatAppel etat) { this.etat = etat; }
    public Instant getDemarreA() { return demarreA; }
    public void setDemarreA(Instant demarreA) { this.demarreA = demarreA; }
    public Instant getTermineA() { return termineA; }
    public void setTermineA(Instant termineA) { this.termineA = termineA; }
    public Set<String> getParticipants() { return participants; }
    public void setParticipants(Set<String> participants) { this.participants = participants; }
}
