package ca.vinaitsolution.telesoin.application.clientexterne;

import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne;
import ca.vinaitsolution.telesoin.domain.clientexterne.DepotClientsExternes;
import ca.vinaitsolution.telesoin.domain.clientexterne.IdentifiantDeClient;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Double en mémoire du dépôt des clients externes, tenu au même contrat que l'adaptateur PostgreSQL. */
public class ClientsExternesEnMemoire implements DepotClientsExternes {

    private final List<ClientExterne> clients = new ArrayList<>();

    @Override
    public synchronized List<ClientExterne> deLEtablissement(ContexteAutorisation contexte) {
        return clients.stream().filter(c -> c.etablissement().equals(contexte.etablissement()))
                .sorted(Comparator.comparing((ClientExterne c) -> c.enregistrement().le()).reversed()).toList();
    }

    @Override
    public synchronized Optional<ClientExterne> client(ContexteAutorisation contexte, UUID identifiant) {
        return clients.stream().filter(c -> c.etablissement().equals(contexte.etablissement()))
                .filter(c -> c.identifiant().equals(identifiant)).findFirst();
    }

    @Override
    public synchronized Optional<ClientExterne> parIdentifiantDeClient(IdentifiantDeClient client) {
        return clients.stream().filter(c -> c.client().equals(client)).findFirst();
    }

    @Override
    public synchronized boolean identifiantPris(IdentifiantDeClient client) {
        return parIdentifiantDeClient(client).isPresent();
    }

    @Override
    public synchronized void enregistrer(ClientExterne client) {
        if (identifiantPris(client.client())) {
            throw new IllegalStateException("uq_client_externe_identifiant_de_client");
        }
        clients.add(client);
    }

    @Override
    public synchronized boolean revoquer(ClientExterne revoque) {
        for (int rang = 0; rang < clients.size(); rang++) {
            ClientExterne present = clients.get(rang);
            if (present.identifiant().equals(revoque.identifiant())) {
                if (!present.estActif()) {
                    return false;
                }
                clients.set(rang, revoque);
                return true;
            }
        }
        return false;
    }
}
