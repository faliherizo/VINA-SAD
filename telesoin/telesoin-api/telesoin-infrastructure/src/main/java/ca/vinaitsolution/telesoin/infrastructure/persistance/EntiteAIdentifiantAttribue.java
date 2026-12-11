package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

/**
 * Base d'une entité dont l'identifiant est attribué par l'application, non par la base (ADR-0229).
 *
 * <p>Sans elle, Spring Data prendrait une ligne neuve pour une ligne connue, puisque son identifiant est déjà rempli :
 * il la fusionnerait ({@code merge}), donc la relirait avant de l'insérer — une lecture de trop à chaque écriture.
 * Une ligne relue ou déjà insérée n'est plus neuve : la réenregistrer met à jour la ligne connue.
 *
 * <p>Une entité en ajout seul porte en plus {@code @Immutable} : Hibernate n'émet alors jamais de {@code update}, et la
 * base refuse de toute façon toute réécriture (déclencheurs {@code mettre_en_ajout_seul}, ADR-0013, ADR-0227).
 */
@MappedSuperclass
public abstract class EntiteAIdentifiantAttribue<I> implements Persistable<I> {

    @Transient
    private boolean neuve = true;

    @Override
    public boolean isNew() {
        return neuve;
    }

    @PostLoad
    @PostPersist
    void connue() {
        neuve = false;
    }
}
