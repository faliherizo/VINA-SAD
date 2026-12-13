package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un élément effacé par un résultat d'épuration — une pièce jointe, par son identifiant —, dans son ordre
 * (Liquibase 131; ADR-0091), en ajout seul.
 */
@Entity
@Immutable
@Table(name = "element_efface_d_epuration")
@IdClass(OrdreDansLeResultat.class)
public class ElementEffaceDEpurationJpa extends EntiteAIdentifiantAttribue<OrdreDansLeResultat> {

    @Id
    @Column(name = "proposition")
    private UUID proposition;

    @Id
    @Column(name = "rang")
    private int rang;

    @Id
    @Column(name = "ordre")
    private int ordre;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "element", nullable = false)
    private UUID element;

    protected ElementEffaceDEpurationJpa() {
    }

    static ElementEffaceDEpurationJpa de(UUID proposition, int rang, int ordre, String etablissement, UUID element) {
        ElementEffaceDEpurationJpa ligne = new ElementEffaceDEpurationJpa();
        ligne.proposition = proposition;
        ligne.rang = rang;
        ligne.ordre = ordre;
        ligne.etablissement = etablissement;
        ligne.element = element;
        return ligne;
    }

    int rang() {
        return rang;
    }

    UUID element() {
        return element;
    }

    @Override
    public OrdreDansLeResultat getId() {
        return new OrdreDansLeResultat(proposition, rang, ordre);
    }
}
