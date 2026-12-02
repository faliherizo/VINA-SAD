package ca.vinaitsolution.telesoin.domain.continuite;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Port des suspensions de services et des transferts de charge (ADR-0044), lus dans l'établissement du
 * contexte. Tout s'y ajoute : une suspension reçoit une reprise, une fois; un transfert ne change plus.
 */
public interface DepotContinuite {

    /** Inscrit une suspension nouvelle et les occurrences qu'elle a tenues en attente. */
    void suspendre(SuspensionDesServices suspension);

    /** Inscrit la reprise d'une suspension et les occurrences qu'elle a rendues. */
    void reprendre(SuspensionDesServices reprise);

    Optional<SuspensionDesServices> suspension(ContexteAutorisation contexte, UUID identifiant);

    /** Les suspensions des services de l'usager, de la plus récente à la plus ancienne. */
    List<SuspensionDesServices> suspensionsDe(ContexteAutorisation contexte, IdentifiantUsager usager);

    /** Inscrit un transfert exécuté et son rapport. */
    void transferer(TransfertDeCharge transfert);

    /**
     * Les transferts de l'établissement, du plus récent au plus ancien : ceux du suivi de cet usager et ceux
     * en bloc qui l'ont touché, s'il est nommé; tous sinon.
     */
    List<TransfertDeCharge> transferts(ContexteAutorisation contexte, Optional<IdentifiantUsager> usager);

    Optional<TransfertDeCharge> transfert(ContexteAutorisation contexte, UUID identifiant);

    /** Les transferts temporaires de l'établissement déjà rendus (US-584) : chacun se rend une fois. */
    Set<UUID> rendus(ContexteAutorisation contexte);
}
