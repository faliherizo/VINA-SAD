package ca.vinaitsolution.telesoin.domain.clientexterne;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port des clients externes enregistrés par les établissements (ADR-0096), en ajout seul. */
public interface DepotClientsExternes {

    /** Les clients de l'établissement du contexte, révoqués compris, les plus récents d'abord. */
    List<ClientExterne> deLEtablissement(ContexteAutorisation contexte);

    Optional<ClientExterne> client(ContexteAutorisation contexte, UUID identifiant);

    /**
     * Le client que désigne un jeton, quel que soit son établissement.
     *
     * <p>Sans contexte, à dessein : c'est cette lecture qui fait connaître l'établissement de l'appel. Elle précède
     * l'identité, comme l'ouverture d'une session.
     */
    Optional<ClientExterne> parIdentifiantDeClient(IdentifiantDeClient client);

    /** Vrai si un client de la plateforme, de quelque établissement qu'il soit, porte déjà cet identifiant. */
    boolean identifiantPris(IdentifiantDeClient client);

    void enregistrer(ClientExterne client);

    /** Inscrit la révocation; faux si une autre l'a inscrite entre-temps. */
    boolean revoquer(ClientExterne revoque);
}
