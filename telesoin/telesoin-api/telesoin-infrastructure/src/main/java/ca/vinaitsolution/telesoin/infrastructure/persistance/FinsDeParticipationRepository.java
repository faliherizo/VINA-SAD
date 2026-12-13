package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.Participation;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des fins de participation aux fils d'échanges, consommé par {@link DepotEchangesJpa} seul. */
public interface FinsDeParticipationRepository extends JpaRepository<FinDeParticipationAUnFilJpa, UUID> {

    /**
     * Clôt la participation, sauf si elle l'est déjà : la première fin fait foi. Une fin connue est lue, pas
     * réinsérée; {@link #inserer} départage deux clôtures simultanées.
     */
    default int clore(UUID fil, String etablissement, Participation close) {
        return existsById(close.identifiant()) ? 0 : inserer(fil, etablissement, close);
    }

    /**
     * Insère la fin, sauf si une clôture simultanée vient de l'inscrire ({@code on conflict do nothing} sur
     * PostgreSQL; refus de la clé compté zéro sur SQL Server).
     *
     * @return 1 si la fin est insérée, 0 si elle l'était déjà
     */
    @Modifying
    @Query("""
            insert into FinDeParticipationAUnFilJpa (participation, etablissement, fil, jusqua)
            values (:#{#close.identifiant()}, :etablissement, :fil, :#{#close.jusqua().orElseThrow()})
            on conflict do nothing
            """)
    int inserer(@Param("fil") UUID fil, @Param("etablissement") String etablissement,
                @Param("close") Participation close);
}
