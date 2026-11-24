package ca.vinaitsolution.telesoin.application.clientexterne;

import ca.vinaitsolution.telesoin.application.donnees.ComptesEnVigueur;
import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne;
import ca.vinaitsolution.telesoin.domain.clientexterne.DepotClientsExternes;
import ca.vinaitsolution.telesoin.domain.clientexterne.IdentifiantDeClient;
import ca.vinaitsolution.telesoin.domain.clientexterne.JetonRefuse;
import ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Admet, ou refuse, le jeton qu'un système partenaire présente à l'API d'échange externe (ADR-0096).
 *
 * <p>L'émetteur a déjà vérifié la signature, l'émetteur, l'audience et la durée du jeton : ce qui reste à la
 * plateforme, c'est de savoir <em>qui</em> appelle — le client enregistré, son établissement, son compte de service —
 * et ce que l'établissement lui accorde. L'établissement vient de l'enregistrement, jamais du jeton ni de la requête.
 *
 * <p>Refus par défaut ({@link JetonRefuse}) : client inconnu ou révoqué, certificat non lié, compte de service
 * inexistant, désactivé, d'un autre établissement, ou dont l'établissement n'ouvre plus de session.
 */
public class AuthentifierLesClientsExternes {

    private final DepotClientsExternes depot;
    private final DepotComptes comptes;
    private final ComptesEnVigueur enVigueur;

    public AuthentifierLesClientsExternes(DepotClientsExternes depot, DepotComptes comptes,
                                          ComptesEnVigueur enVigueur) {
        this.depot = depot;
        this.comptes = comptes;
        this.enVigueur = enVigueur;
    }

    /**
     * Ce que le jeton dit, une fois sa signature vérifiée.
     *
     * @param client             l'identifiant de client inscrit par l'émetteur ({@code client_id} ou {@code azp})
     * @param scopes             les scopes inscrits par l'émetteur
     * @param empreinteLiee      {@code cnf.x5t#S256}, si le jeton est lié à un certificat (RFC 8705)
     * @param empreintePresentee l'empreinte SHA-256 du certificat présenté à la connexion, s'il y en a un
     */
    public record JetonPresente(String client, Collection<String> scopes, Optional<String> empreinteLiee,
                                Optional<String> empreintePresentee) {

        public JetonPresente {
            scopes = scopes == null ? List.of() : List.copyOf(scopes);
            empreinteLiee = empreinteLiee == null ? Optional.empty() : empreinteLiee;
            empreintePresentee = empreintePresentee == null ? Optional.empty() : empreintePresentee;
        }
    }

    /** Le client admis : sous quelle identité, dans quel établissement, avec quels scopes. */
    public record ClientAuthentifie(IdentifiantDeClient client, IdentifiantEtablissement etablissement,
                                    String identite, Set<Role> roles, String nomAffichage, Set<ScopeDEchange> scopes) {
    }

    public ClientAuthentifie authentifier(JetonPresente jeton) {
        ClientExterne client = depot.parIdentifiantDeClient(identifiant(jeton.client()))
                .orElseThrow(() -> new JetonRefuse(JetonRefuse.Motif.CLIENT_INCONNU));
        Set<ScopeDEchange> accordes = client.admettre(jeton.scopes(), jeton.empreinteLiee(),
                jeton.empreintePresentee());
        IdentifiantEtablissement etablissement = client.etablissement();
        CompteUtilisateur compte = comptes.parIdentifiantDeConnexion(client.compte())
                .filter(trouve -> trouve.etablissement().equals(etablissement))
                .filter(CompteUtilisateur::estActif)
                .filter(trouve -> enVigueur.enVigueur(trouve.identifiantMetier(), etablissement))
                .orElseThrow(() -> new JetonRefuse(JetonRefuse.Motif.COMPTE_HORS_D_USAGE));
        return new ClientAuthentifie(client.client(), etablissement, compte.identifiantMetier(), compte.roles(),
                compte.nomAffichage() + " — client " + client.client(), accordes);
    }

    private static IdentifiantDeClient identifiant(String client) {
        try {
            return new IdentifiantDeClient(client);
        } catch (RegleMetierViolee illisible) {
            throw new JetonRefuse(JetonRefuse.Motif.IDENTIFIANT_ILLISIBLE);
        }
    }
}
