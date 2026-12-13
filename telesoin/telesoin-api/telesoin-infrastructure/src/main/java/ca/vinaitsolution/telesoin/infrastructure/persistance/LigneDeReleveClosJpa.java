package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une ligne pseudonymisée d'un relevé mensuel clos (US-630, Liquibase 386 / 387). */
@Entity
@Immutable
@Table(name = "ligne_de_releve_clos")
public class LigneDeReleveClosJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "mois", length = 7, nullable = false)
    private String mois;

    @Column(name = "rang", nullable = false)
    private int rang;

    @Column(name = "pseudonyme", length = 16, nullable = false)
    private String pseudonyme;

    @Column(name = "type", length = 16, nullable = false)
    private String type;

    @Column(name = "bascule_en_long_terme", nullable = false)
    private boolean basculeEnLongTerme;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getMois() { return mois; }
    public void setMois(String mois) { this.mois = mois; }
    public int getRang() { return rang; }
    public void setRang(int rang) { this.rang = rang; }
    public String getPseudonyme() { return pseudonyme; }
    public void setPseudonyme(String pseudonyme) { this.pseudonyme = pseudonyme; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public boolean isBasculeEnLongTerme() { return basculeEnLongTerme; }
    public void setBasculeEnLongTerme(boolean bascule) { this.basculeEnLongTerme = bascule; }
}
