package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Décision d'un usager sur l'aide automatisée.
 *
 * <p>Une seule ligne par usager : c'est la décision <em>en vigueur</em>. L'historique des
 * changements d'avis n'est pas perdu pour autant — le journal d'utilisation trace chaque
 * enregistrement avec son auteur et son heure.
 */
@Entity
@Table(name = "consentement_aide_automatisee")
public class ConsentementAideJpa {

    @Id
    @Column(name = "usager_id")
    private UUID usagerId;

    @Column(name = "etablissement", nullable = false, length = 32)
    private String etablissement;

    @Column(name = "accorde", nullable = false)
    private boolean accorde;

    @Column(name = "redacteur_distant_autorise", nullable = false)
    private boolean redacteurDistantAutorise;

    @Column(name = "decide_a", nullable = false)
    private Instant decideA;

    @Column(name = "recueilli_par", nullable = false, length = 128)
    private String recueilliPar;

    @Column(name = "note", length = 512)
    private String note;

    public UUID getUsagerId() { return usagerId; }
    public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public boolean isAccorde() { return accorde; }
    public void setAccorde(boolean accorde) { this.accorde = accorde; }
    public boolean isRedacteurDistantAutorise() { return redacteurDistantAutorise; }
    public void setRedacteurDistantAutorise(boolean redacteurDistantAutorise) { this.redacteurDistantAutorise = redacteurDistantAutorise; }
    public Instant getDecideA() { return decideA; }
    public void setDecideA(Instant decideA) { this.decideA = decideA; }
    public String getRecueilliPar() { return recueilliPar; }
    public void setRecueilliPar(String recueilliPar) { this.recueilliPar = recueilliPar; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
