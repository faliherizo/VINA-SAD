package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Appairage d'un objet connecté à un usager.
 *
 * <p>La clé est l'identifiant de l'appairage, non le numéro de série : un même appareil est apparié
 * plusieurs fois au fil de ses réattributions, et l'historique doit rester lisible pour attribuer
 * les mesures reçues à l'époque de chacun.
 */
@Entity
@Table(name = "appairage_appareil")
public class AppairageAppareilJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "numero_de_serie", nullable = false, length = 64)
    private String numeroDeSerie;

    @Column(name = "code_modele", nullable = false, length = 64)
    private String codeModele;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "etablissement", nullable = false, length = 32)
    private String etablissement;

    @Column(name = "appaire_par", nullable = false, length = 128)
    private String appairePar;

    @Column(name = "appaire_a", nullable = false)
    private Instant appaireA;

    @Column(name = "termine_a")
    private Instant termineA;

    @Column(name = "motif_de_fin", length = 512)
    private String motifDeFin;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getNumeroDeSerie() { return numeroDeSerie; }
    public void setNumeroDeSerie(String numeroDeSerie) { this.numeroDeSerie = numeroDeSerie; }
    public String getCodeModele() { return codeModele; }
    public void setCodeModele(String codeModele) { this.codeModele = codeModele; }
    public UUID getUsagerId() { return usagerId; }
    public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getAppairePar() { return appairePar; }
    public void setAppairePar(String appairePar) { this.appairePar = appairePar; }
    public Instant getAppaireA() { return appaireA; }
    public void setAppaireA(Instant appaireA) { this.appaireA = appaireA; }
    public Instant getTermineA() { return termineA; }
    public void setTermineA(Instant termineA) { this.termineA = termineA; }
    public String getMotifDeFin() { return motifDeFin; }
    public void setMotifDeFin(String motifDeFin) { this.motifDeFin = motifDeFin; }
}
