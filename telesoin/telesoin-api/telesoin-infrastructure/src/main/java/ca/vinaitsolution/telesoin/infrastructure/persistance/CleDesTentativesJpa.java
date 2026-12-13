package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/**
 * La clé HMAC des tentatives sur compte inconnu (devis 18.13, US-474, Liquibase 155) : une seule pour la base
 * ({@code ck_cle_des_tentatives_unique}), tirée au premier usage et jamais réécrite. Secret : aucun accesseur ne la
 * rend, aucune représentation textuelle ne la montre; elle ne se lit que par {@link ClesDesTentativesRepository#cle()}.
 */
@Entity
@Immutable
@Table(name = "cle_des_tentatives")
public class CleDesTentativesJpa extends EntiteAIdentifiantAttribue<Integer> {

    /** Le seul rang que la base admet. */
    static final int RANG = 1;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "cle", length = 64, nullable = false)
    private String cle;

    protected CleDesTentativesJpa() {
    }

    static CleDesTentativesJpa tiree(String cle) {
        CleDesTentativesJpa ligne = new CleDesTentativesJpa();
        ligne.rang = RANG;
        ligne.cle = cle;
        return ligne;
    }

    @Override
    public Integer getId() {
        return rang;
    }
}
