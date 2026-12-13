package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.MessageDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Suppression;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des suppressions de messages d'échange, consommé par {@link DepotEchangesJpa} seul. */
public interface SuppressionsDeMessagesRepository extends JpaRepository<SuppressionDeMessageDEchangeJpa, UUID> {

    /**
     * Inscrit la suppression du message, sauf s'il est déjà supprimé : la première fait foi. Une suppression connue est
     * lue, pas réinsérée; {@link #inserer} départage deux suppressions simultanées.
     */
    default int supprimer(MessageDEchange message, Suppression suppression) {
        return existsById(message.identifiant()) ? 0 : inserer(message, suppression);
    }

    /**
     * Insère la suppression, sauf si une suppression simultanée vient de l'inscrire ({@code on conflict do nothing} sur
     * PostgreSQL; refus de la clé compté zéro sur SQL Server).
     *
     * @return 1 si la suppression est insérée, 0 si elle l'était déjà
     */
    @Modifying
    @Query("""
            insert into SuppressionDeMessageDEchangeJpa (message, etablissement, supprimePar, supprimeLe)
            values (:#{#message.identifiant()}, :#{#message.etablissement().code()}, :#{#suppression.par()},
                    :#{#suppression.le()})
            on conflict do nothing
            """)
    int inserer(@Param("message") MessageDEchange message, @Param("suppression") Suppression suppression);
}
