package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * La colonne {@code compte_utilisateur.langue_preferee} (Liquibase 162), lue et écrite pour {@link PreferencesDeLangueJpa}
 * seul : l'enregistrement du compte ne l'écrit jamais.
 */
public interface PreferencesDeLangueRepository extends Repository<CompteJpa, String> {

    @Query("""
            select c.languePreferee from CompteJpa c
             where c.etablissement = :etablissement and c.identifiantMetier = :personne and c.languePreferee is not null
            """)
    Optional<String> preferee(@Param("etablissement") String etablissement, @Param("personne") String personne);

    /** @return le nombre de comptes qui portent cette identité dans l'établissement, donc retiennent la langue */
    @Transactional
    @Modifying
    @Query("""
            update CompteJpa c set c.languePreferee = :langue
             where c.etablissement = :etablissement and c.identifiantMetier = :personne
            """)
    int retenir(@Param("etablissement") String etablissement, @Param("personne") String personne,
                @Param("langue") String langue);
}
