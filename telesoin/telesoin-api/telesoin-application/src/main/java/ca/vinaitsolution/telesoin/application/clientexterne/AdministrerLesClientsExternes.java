package ca.vinaitsolution.telesoin.application.clientexterne;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne;
import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne.Revocation;
import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne.Trace;
import ca.vinaitsolution.telesoin.domain.clientexterne.DepotClientsExternes;
import ca.vinaitsolution.telesoin.domain.clientexterne.IdentifiantDeClient;
import ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * L'administration de l'établissement enregistre, consulte et révoque les clients de l'API d'échange externe
 * (critères 8.4 et 19.2 du Devis, ADR-0096) : client de l'émetteur → établissement → scopes, sous un compte de
 * service.
 *
 * <p>Le compte de service est un compte de l'établissement qui ne porte que le rôle partenaire : le client n'agit
 * qu'au nom du partenaire auquel ce compte est rattaché (ADR-0047), et ne peut jamais emprunter un compte
 * d'intervenant ou d'administration. L'identifiant de client est unique sur toute la plateforme.
 */
public class AdministrerLesClientsExternes {

    static final String GERER = "partenaires.clients-externes.gerer";

    private final DepotClientsExternes depot;
    private final DepotComptes comptes;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public AdministrerLesClientsExternes(DepotClientsExternes depot, DepotComptes comptes, Clock horloge,
                                         Supplier<UUID> identifiants) {
        this.depot = depot;
        this.comptes = comptes;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /** Un scope que l'établissement peut accorder. */
    public record VueScope(String code, String libelle) {
    }

    /** Un client tel que l'écran d'administration le montre. */
    public record VueClient(String identifiant, String identifiantDeClient, String compte, List<String> scopes,
                            boolean liaisonAuCertificat, String enregistrePar, Instant enregistreLe, boolean actif,
                            String revoquePar, Instant revoqueLe, String motifDeRevocation) {
    }

    /** Les clients de l'établissement et le catalogue des scopes. */
    public record VueClientsExternes(List<VueClient> clients, List<VueScope> scopes) {
    }

    /** Ce que l'administration saisit pour enregistrer un client. */
    public record CommandeClient(String identifiantDeClient, String compte, List<String> scopes,
                                 Boolean liaisonAuCertificat) {
    }

    public VueClientsExternes lister(ContexteAutorisation contexte) {
        exigerLaGestion(contexte);
        return new VueClientsExternes(depot.deLEtablissement(contexte).stream()
                .map(AdministrerLesClientsExternes::vue).toList(),
                Arrays.stream(ScopeDEchange.values()).map(s -> new VueScope(s.code(), s.libelle())).toList());
    }

    @Journalise(ActeJournalise.ENREGISTRER_UN_CLIENT_EXTERNE)
    public VueClient enregistrer(ContexteAutorisation contexte, CommandeClient commande) {
        exigerLaGestion(contexte);
        IdentifiantDeClient client = new IdentifiantDeClient(commande.identifiantDeClient());
        CompteUtilisateur compte = compteDeService(contexte, commande.compte());
        if (depot.identifiantPris(client)) {
            throw new RegleMetierViolee("refus.application.clientexterne.client-externe-porte-deja-identifiant-plateforme",
                    "Un client externe porte déjà l'identifiant « {{client}} » sur la plateforme.",
                    ParametreDeRefus.texte("client", String.valueOf(client)));
        }
        ClientExterne enregistre = new ClientExterne(identifiants.get(), contexte.etablissement(), client,
                compte.identifiant(), scopes(commande.scopes()), Boolean.TRUE.equals(commande.liaisonAuCertificat()),
                new Trace(contexte.identifiantUtilisateur(), Instant.now(horloge)), Optional.empty());
        depot.enregistrer(enregistre);
        return vue(enregistre);
    }

    @Journalise(ActeJournalise.REVOQUER_UN_CLIENT_EXTERNE)
    public VueClient revoquer(ContexteAutorisation contexte, String identifiant, String motif) {
        exigerLaGestion(contexte);
        ClientExterne lu = depot.client(contexte, cle(identifiant))
                .filter(trouve -> trouve.etablissement().equals(contexte.etablissement()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.clientexterne.client-externe-introuvable",
                        "Client externe introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        ClientExterne revoque = lu.revoquer(new Revocation(new Trace(contexte.identifiantUtilisateur(),
                Instant.now(horloge)), motif));
        if (!depot.revoquer(revoque)) {
            throw new RegleMetierViolee("refus.application.clientexterne.client-vient-etre-revoque-autre-personne-rechargez",
                    "Ce client vient d'être révoqué par une autre personne : rechargez.");
        }
        return vue(revoque);
    }

    private static void exigerLaGestion(ContexteAutorisation contexte) {
        contexte.exigerPermission(GERER, Role.ROLE_TS_ADMINISTRATION);
    }

    /* Un compte de l'établissement, qui ne porte que le rôle partenaire : rien d'autre ne s'emprunte de dehors. */
    private CompteUtilisateur compteDeService(ContexteAutorisation contexte, String compte) {
        CompteUtilisateur trouve = Optional.ofNullable(compte).map(String::strip).filter(nom -> !nom.isEmpty())
                .flatMap(comptes::parIdentifiantDeConnexion)
                .filter(candidat -> candidat.etablissement().equals(contexte.etablissement()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.clientexterne.compte-introuvable",
                        "Compte introuvable : {{compte}}",
                        ParametreDeRefus.texte("compte", String.valueOf(compte))));
        if (!trouve.roles().equals(EnumSet.of(Role.ROLE_TS_PARTENAIRE))) {
            throw new RegleMetierViolee("refus.application.clientexterne.compte-doit-porter-role-partenaire-lui-seul",
                    "Le compte « {{trouve}} » doit porter le rôle partenaire, et lui seul : un client externe n'emprunte jamais un compte d'intervenant ou d'administration.",
                    ParametreDeRefus.texte("trouve", String.valueOf(trouve.identifiant())));
        }
        return trouve;
    }

    private static Set<ScopeDEchange> scopes(List<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Set.of();
        }
        return codes.stream().map(code -> ScopeDEchange.deCode(code)
                .orElseThrow(() -> new RegleMetierViolee("refus.application.clientexterne.scope-inconnu",
                        "Scope inconnu : « {{code}} ».",
                        ParametreDeRefus.texte("code", String.valueOf(code)))))
                .collect(Collectors.toUnmodifiableSet());
    }

    private static UUID cle(String identifiant) {
        try {
            return UUID.fromString(identifiant);
        } catch (IllegalArgumentException | NullPointerException illisible) {
            throw new RessourceIntrouvable("refus.application.clientexterne.client-externe-introuvable",
                    "Client externe introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
    }

    private static VueClient vue(ClientExterne client) {
        Optional<Revocation> revocation = client.revocation();
        return new VueClient(client.identifiant().toString(), client.client().valeur(), client.compte(),
                client.scopes().stream().sorted().map(ScopeDEchange::code).toList(), client.liaisonAuCertificat(),
                client.enregistrement().par(), client.enregistrement().le(), client.estActif(),
                revocation.map(r -> r.trace().par()).orElse(null), revocation.map(r -> r.trace().le()).orElse(null),
                revocation.map(Revocation::motif).orElse(null));
    }
}
