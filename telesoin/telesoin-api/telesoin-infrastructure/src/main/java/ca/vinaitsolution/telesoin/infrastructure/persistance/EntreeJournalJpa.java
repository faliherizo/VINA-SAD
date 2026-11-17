package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Entrée de journal persistée. Fait en écriture seule : insérée, jamais modifiée ni supprimée.
 *
 * <p>Les rôles de l'auteur sont figés au moment de l'acte, dans une simple chaîne : savoir qu'un
 * intervenant possédait tel rôle <em>ce jour-là</em> importe plus que de refléter ses droits actuels,
 * qui peuvent avoir changé depuis.
 */
@Entity
@Table(name = "journal_utilisation", indexes = {
        @Index(name = "idx_journal_periode", columnList = "etablissement, survenu_a"),
        @Index(name = "idx_journal_auteur", columnList = "etablissement, auteur, survenu_a")
})
public class EntreeJournalJpa {

    @Id
    private UUID id;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Column(name = "auteur", nullable = false, length = 128)
    private String auteur;

    @Column(name = "roles_auteur", length = 512)
    private String rolesAuteur;

    @Enumerated(EnumType.STRING)
    @Column(name = "acte", nullable = false, length = 48)
    private ActeJournalise acte;

    @Column(name = "usager_id")
    private UUID usagerId;

    @Column(name = "survenu_a", nullable = false)
    private Instant survenuA;

    @Column(name = "duree_ms", nullable = false)
    private long dureeMillisecondes;

    @Column(name = "reussi", nullable = false)
    private boolean reussi;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getAuteur() { return auteur; }
    public void setAuteur(String auteur) { this.auteur = auteur; }
    public String getRolesAuteur() { return rolesAuteur; }
    public void setRolesAuteur(String rolesAuteur) { this.rolesAuteur = rolesAuteur; }
    public ActeJournalise getActe() { return acte; }
    public void setActe(ActeJournalise acte) { this.acte = acte; }
    public UUID getUsagerId() { return usagerId; }
    public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
    public Instant getSurvenuA() { return survenuA; }
    public void setSurvenuA(Instant survenuA) { this.survenuA = survenuA; }
    public long getDureeMillisecondes() { return dureeMillisecondes; }
    public void setDureeMillisecondes(long duree) { this.dureeMillisecondes = duree; }
    public boolean isReussi() { return reussi; }
    public void setReussi(boolean reussi) { this.reussi = reussi; }
}
