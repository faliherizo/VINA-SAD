package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Le dernier rang attribué une année aux numéros de référence des demandes de soutien (Liquibase 145; ADR-0105,
 * ADR-0267), commun à la plateforme.
 *
 * <p>L'entité ne se charge jamais : elle ne s'écrit et ne se lit qu'en instructions JPQL ({@link
 * CompteurDeBilletsRepository}), l'incrément en une seule instruction {@code update … set dernier = dernier + 1}.
 */
@Entity
@Table(name = "compteur_de_billets")
public class CompteurDeBilletsJpa {

    @Id
    @Column(name = "annee")
    private int annee;

    @Column(name = "dernier", nullable = false)
    private int dernier;

    protected CompteurDeBilletsJpa() {
    }
}
