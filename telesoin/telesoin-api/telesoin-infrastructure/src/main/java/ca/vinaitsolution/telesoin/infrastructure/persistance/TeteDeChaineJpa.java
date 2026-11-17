package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Tête de la chaîne d'empreintes d'un établissement (ADR-0013) : seule ligne du journal qui se
 * modifie, et c'est voulu — elle sert de verrou au scellement et de témoin contre la troncature.
 */
@Entity
@Table(name = "journal_tete_de_chaine")
public class TeteDeChaineJpa {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Column(name = "rang", nullable = false)
    private long rang;

    @Column(name = "empreinte", nullable = false, length = 128)
    private String empreinte;

    // Ni accesseur ni mutateur d'établissement : la ligne n'est créée que par l'amorçage en SQL, et
    // sa clé ne change jamais.
    public long getRang() { return rang; }
    public void setRang(long rang) { this.rang = rang; }
    public String getEmpreinte() { return empreinte; }
    public void setEmpreinte(String empreinte) { this.empreinte = empreinte; }
}
