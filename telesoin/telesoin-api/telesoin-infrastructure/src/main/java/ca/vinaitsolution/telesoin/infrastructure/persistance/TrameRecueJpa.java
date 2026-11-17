package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Trame brute reçue d'un objet connecté, conservée telle quelle.
 *
 * <p>Écriture seule. C'est ce qui permet de rejouer un décodage après correction d'un défaut : sans
 * la trame d'origine, une erreur de décodeur est définitive et les mesures fausses qu'elle a
 * produites restent au dossier sans moyen de les rétablir.
 *
 * <p>La charge est stockée en hexadécimal pour le binaire, en JSON pour le reste. Le champ
 * `resultat` conserve le sort de la trame — décodée, refusée, appareil inconnu — ce qui répond à la
 * question la plus fréquente de l'exploitation : pourquoi les mesures de cet usager n'arrivent-elles
 * pas ?
 */
@Entity
@Table(name = "trame_objet_connecte")
public class TrameRecueJpa {

    @Id
    @GeneratedValue
    @Column(name = "identifiant", updatable = false)
    private UUID identifiant;

    @Column(name = "numero_de_serie", nullable = false, updatable = false, length = 64)
    private String numeroDeSerie;

    @Column(name = "code_modele", nullable = false, updatable = false, length = 64)
    private String codeModele;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Column(name = "charge", updatable = false, length = 4000)
    private String charge;

    @Column(name = "recue_a", nullable = false, updatable = false)
    private Instant recueA;

    @Column(name = "resultat", nullable = false, updatable = false, length = 512)
    private String resultat;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getNumeroDeSerie() { return numeroDeSerie; }
    public void setNumeroDeSerie(String numeroDeSerie) { this.numeroDeSerie = numeroDeSerie; }
    public String getCodeModele() { return codeModele; }
    public void setCodeModele(String codeModele) { this.codeModele = codeModele; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getCharge() { return charge; }
    public void setCharge(String charge) { this.charge = charge; }
    public Instant getRecueA() { return recueA; }
    public void setRecueA(Instant recueA) { this.recueA = recueA; }
    public String getResultat() { return resultat; }
    public void setResultat(String resultat) { this.resultat = resultat; }
}
