package ca.vinaitsolution.telesoin.infrastructure.conservation;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Les usagers gelés, liés en liste dans les instructions SQL de l'épuration du journal (ADR-0115) : un paramètre par
 * usager ({@code in (:geles)}), chacun dans la forme que le dialecte du SGBD servi donne à un UUID (US-609-g) — l'objet
 * {@code UUID} que le pilote PostgreSQL lie en {@code uuid}, son texte que SQL Server convertit en
 * {@code uniqueidentifier}.
 *
 * <p>Le premier rang que ces usagers retiennent se lit en JPQL depuis le lot US-609-h11
 * ({@code RetenueDuJournalRepository}); seule la liaison des instructions SQL d'{@link EpurateurDuJournalJdbc} reste ici.
 */
final class RetenueDuJournal {

    /* Une liste SQL n'est jamais vide; aucun usager ne porte cet identifiant. */
    private static final UUID PERSONNE = new UUID(0, 0);

    private RetenueDuJournal() {
    }

    static List<Object> liste(Collection<UUID> geles, DialecteSql dialecte) {
        return (geles.isEmpty() ? List.of(PERSONNE) : geles).stream().map(dialecte::versBase).toList();
    }
}
