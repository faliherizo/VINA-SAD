package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Trace d'une notification émise — journalisation exigée à la section 10.6 de l'avis. */
@Entity
@Table(name = "envoi_notification")
public class EnvoiNotificationJpa {

    @Id
    private UUID id;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "canal", nullable = false, length = 24)
    private CanalCommunication canal;

    @Column(name = "destinataire", length = 256)
    private String destinataire;

    @Column(name = "message", length = 1024)
    private String message;

    @Column(name = "contient_du_clinique", nullable = false)
    private boolean contientDuClinique;

    @Column(name = "occurrence_id")
    private UUID occurrenceId;

    @Column(name = "emis_a", nullable = false)
    private Instant emisA;

    @Column(name = "remis", nullable = false)
    private boolean remis;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getUsagerId() { return usagerId; }
    public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public CanalCommunication getCanal() { return canal; }
    public void setCanal(CanalCommunication canal) { this.canal = canal; }
    public String getDestinataire() { return destinataire; }
    public void setDestinataire(String destinataire) { this.destinataire = destinataire; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public boolean isContientDuClinique() { return contientDuClinique; }
    public void setContientDuClinique(boolean valeur) { this.contientDuClinique = valeur; }
    public UUID getOccurrenceId() { return occurrenceId; }
    public void setOccurrenceId(UUID occurrenceId) { this.occurrenceId = occurrenceId; }
    public Instant getEmisA() { return emisA; }
    public void setEmisA(Instant emisA) { this.emisA = emisA; }
    public boolean isRemis() { return remis; }
    public void setRemis(boolean remis) { this.remis = remis; }
}
