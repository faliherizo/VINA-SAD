package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.incident.EtatDuSignal;
import ca.vinaitsolution.telesoin.domain.incident.SignalDAlerte;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des signaux d'alerte, consommé par {@link RegistreDesIncidentsJpa} seul. */
public interface SignauxDAlerteRepository extends Repository<SignalDAlerteJpa, UUID> {

    /** Les signaux de chaque occurrence commencée au plus tard à cet instant. */
    List<SignalDAlerteJpa> findByDebutALessThanEqual(Instant fin);

    boolean existsByEmpreinteAndDebutAAndEtat(String empreinte, Instant debutA, EtatDuSignal etat);

    /**
     * Consigne le signal, sauf s'il l'est déjà — même empreinte, même début, même état : la première notification fait
     * foi. Un signal connu est lu par son unicité, pas réinséré, pour que SQL Server ne refuse aucune clé (chaque refus
     * y écrit une ligne {@code ERROR} au journal); seules deux notifications simultanées passent la lecture ensemble,
     * et {@link #inserer} les départage.
     *
     * @return 1 si le signal est consigné, 0 s'il l'était déjà
     */
    default int consigner(UUID id, SignalDAlerte signal) {
        return existsByEmpreinteAndDebutAAndEtat(signal.empreinte().valeur(), signal.debutA(), signal.etat()) ? 0
                : inserer(id, signal);
    }

    /**
     * Insère le signal, sauf si une notification simultanée vient de l'inscrire ({@code on conflict do nothing} sur
     * PostgreSQL; refus de l'unicité compté zéro sur SQL Server, avec sa ligne {@code ERROR} au journal).
     *
     * @return 1 si le signal est inséré, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            insert into SignalDAlerteJpa (id, empreinte, alerte, gravite, etat, resume, debutA, retabliA, recuA)
            values (:id, :#{#signal.empreinte().valeur()}, :#{#signal.alerte()}, :#{#signal.gravite()},
                    :#{#signal.etat()}, :#{#signal.resume()}, :#{#signal.debutA()},
                    :#{#signal.retabliA().orElse(null)}, :#{#signal.recuA()})
            on conflict do nothing
            """)
    int inserer(@Param("id") UUID id, @Param("signal") SignalDAlerte signal);
}
