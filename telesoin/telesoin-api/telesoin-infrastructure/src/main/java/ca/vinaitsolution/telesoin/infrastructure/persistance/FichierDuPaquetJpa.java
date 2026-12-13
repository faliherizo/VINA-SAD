package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un fichier d'un paquet de données produit, avec ses lignes, ses octets et son empreinte (FONC-T07, Liquibase 045), en
 * ajout seul. La table n'a pas de colonne d'établissement : un fichier se lit par son paquet.
 */
@Entity
@Immutable
@Table(name = "paquet_de_donnees_fichier")
@IdClass(FichierDuPaquetJpa.Cle.class)
public class FichierDuPaquetJpa extends EntiteAIdentifiantAttribue<FichierDuPaquetJpa.Cle> {

    /** Clé composite : le paquet et le nom du fichier. */
    public record Cle(UUID paquet, String nom) implements Serializable {
    }

    @Id
    @Column(name = "paquet_id")
    private UUID paquet;

    @Id
    @Column(name = "nom", length = 255)
    private String nom;

    @Column(name = "lignes", nullable = false)
    private long lignes;

    @Column(name = "octets", nullable = false)
    private long octets;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    protected FichierDuPaquetJpa() {
    }

    static FichierDuPaquetJpa de(UUID paquet, FichierDuPaquet fichier) {
        FichierDuPaquetJpa ligne = new FichierDuPaquetJpa();
        ligne.paquet = paquet;
        ligne.nom = fichier.nom();
        ligne.lignes = fichier.lignes();
        ligne.octets = fichier.octets();
        ligne.empreinte = fichier.empreinte().valeur();
        return ligne;
    }

    UUID paquet() {
        return paquet;
    }

    FichierDuPaquet versDomaine() {
        return new FichierDuPaquet(nom, lignes, octets, new Empreinte(empreinte));
    }

    @Override
    public Cle getId() {
        return new Cle(paquet, nom);
    }
}
