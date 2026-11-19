package ca.vinaitsolution.telesoin.domain.demande;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port des listes d'attente par service (critère 2.5, ADR-0029). */
public interface DepotListesDAttente {

    /**
     * Enregistre l'inscription — priorité courante et sortie — et ajoute à son historique les
     * {@link InscriptionEnListeDAttente#nouveauxChangements() changements} qui n'y sont pas encore.
     */
    void enregistrer(InscriptionEnListeDAttente inscription);

    Optional<InscriptionEnListeDAttente> inscription(ContexteAutorisation contexte, UUID identifiant);

    /** L'inscription encore active d'une demande, s'il y en a une. */
    Optional<InscriptionEnListeDAttente> activeDe(ContexteAutorisation contexte, UUID demande);

    /**
     * La liste d'attente d'un service : ses inscriptions actives, dans la portée, rangées en base par
     * rang de priorité puis par date d'inscription — la plus ancienne d'abord à priorité égale.
     */
    Page<InscriptionEnListeDAttente> liste(ContexteAutorisation contexte, IdentifiantValeur service,
                                           PorteeDeLecture portee, Pagination pagination);

    /** L'historique des priorités d'une inscription, dans l'ordre. */
    List<ChangementDePriorite> historique(ContexteAutorisation contexte, UUID inscription);
}
