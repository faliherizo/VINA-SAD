package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.intervention.TypeIntervention;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Note d'intervention. Aucune colonne n'est modifiable après écriture : la table est en ajout seul,
 * ce que traduit {@code updatable = false} partout (AD-24). Une rectification est une nouvelle ligne.
 */
@Entity
@Table(name = "note_intervention")
public class NoteInterventionJpa {

    @Id
    @Column(name = "identifiant", updatable = false)
    private UUID identifiant;

    @Column(name = "usager_id", nullable = false, updatable = false)
    private UUID usagerId;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, updatable = false, length = 40)
    private TypeIntervention type;

    @Column(name = "resume", nullable = false, updatable = false, length = 4000)
    private String resume;

    @Column(name = "duree_minutes", nullable = false, updatable = false)
    private int dureeMinutes;

    @Column(name = "alerte_liee", updatable = false)
    private UUID alerteLiee;

    @Column(name = "note_rectifiee", updatable = false)
    private UUID noteRectifiee;

    @Column(name = "auteur", nullable = false, updatable = false, length = 128)
    private String auteur;

    @Column(name = "realisee_a", nullable = false, updatable = false)
    private Instant realiseeA;

    @Column(name = "consignee_a", nullable = false, updatable = false)
    private Instant consigneeA;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public UUID getUsagerId() { return usagerId; }
    public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public TypeIntervention getType() { return type; }
    public void setType(TypeIntervention type) { this.type = type; }
    public String getResume() { return resume; }
    public void setResume(String resume) { this.resume = resume; }
    public int getDureeMinutes() { return dureeMinutes; }
    public void setDureeMinutes(int dureeMinutes) { this.dureeMinutes = dureeMinutes; }
    public UUID getAlerteLiee() { return alerteLiee; }
    public void setAlerteLiee(UUID alerteLiee) { this.alerteLiee = alerteLiee; }
    public UUID getNoteRectifiee() { return noteRectifiee; }
    public void setNoteRectifiee(UUID noteRectifiee) { this.noteRectifiee = noteRectifiee; }
    public String getAuteur() { return auteur; }
    public void setAuteur(String auteur) { this.auteur = auteur; }
    public Instant getRealiseeA() { return realiseeA; }
    public void setRealiseeA(Instant realiseeA) { this.realiseeA = realiseeA; }
    public Instant getConsigneeA() { return consigneeA; }
    public void setConsigneeA(Instant consigneeA) { this.consigneeA = consigneeA; }
}
