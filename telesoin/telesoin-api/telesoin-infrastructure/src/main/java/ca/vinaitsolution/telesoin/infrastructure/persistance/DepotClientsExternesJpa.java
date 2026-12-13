package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne;
import ca.vinaitsolution.telesoin.domain.clientexterne.DepotClientsExternes;
import ca.vinaitsolution.telesoin.domain.clientexterne.IdentifiantDeClient;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Clients de l'API d'échange externe (ADR-0096, Liquibase 137; ADR-0229) : l'enregistrement et sa révocation, en ajout
 * seul, que la base garantit.
 *
 * <p>Deux lectures traversent les établissements, chacune sous un contournement nommé (ADR-0090) : la recherche par
 * identifiant de client, qui fait connaître l'établissement d'un jeton ({@code authentification}), et la
 * vérification d'unicité, qui ne rend qu'un booléen ({@code verification-d-unicite}).
 */
@Repository
public class DepotClientsExternesJpa implements DepotClientsExternes {

    private final ClientsExternesRepository clients;
    private final RevocationsDeClientsExternesRepository revocations;
    private final CloisonnementDeLaBase cloisonnement;

    public DepotClientsExternesJpa(ClientsExternesRepository clients,
                                   RevocationsDeClientsExternesRepository revocations,
                                   CloisonnementDeLaBase cloisonnement) {
        this.clients = clients;
        this.revocations = revocations;
        this.cloisonnement = cloisonnement;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClientExterne> deLEtablissement(ContexteAutorisation contexte) {
        return clients.deLEtablissement(contexte.etablissement().code()).stream()
                .map(DepotClientsExternesJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ClientExterne> client(ContexteAutorisation contexte, UUID identifiant) {
        return clients.client(contexte.etablissement().code(), identifiant).stream()
                .map(DepotClientsExternesJpa::versDomaine).findFirst();
    }

    @Override
    public Optional<ClientExterne> parIdentifiantDeClient(IdentifiantDeClient client) {
        return cloisonnement.contourner(MotifDeContournement.AUTHENTIFICATION, () -> clients
                .parIdentifiantDeClient(client.valeur()).stream().map(DepotClientsExternesJpa::versDomaine)
                .findFirst());
    }

    @Override
    public boolean identifiantPris(IdentifiantDeClient client) {
        return cloisonnement.contourner(MotifDeContournement.VERIFICATION_D_UNICITE,
                () -> clients.existsByIdentifiantDeClient(client.valeur()));
    }

    /** Un identifiant de client déjà pris, même dans un autre établissement, est refusé par la base, à l'écriture même. */
    @Override
    @Transactional
    public void enregistrer(ClientExterne client) {
        clients.saveAndFlush(ClientExterneJpa.de(client));
    }

    /** Un client sans révocation n'a rien à inscrire : refusé avant toute écriture. */
    @Override
    @Transactional
    public boolean revoquer(ClientExterne revoque) {
        revoque.revocation().orElseThrow();
        return revocations.revoquer(revoque) == 1;
    }

    private static ClientExterne versDomaine(ClientsExternesRepository.ClientLu lu) {
        return lu.client().versDomaine(lu.revocation());
    }
}
