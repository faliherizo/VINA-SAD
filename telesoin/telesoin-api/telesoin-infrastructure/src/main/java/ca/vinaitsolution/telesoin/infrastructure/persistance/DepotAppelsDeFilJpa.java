package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotAppelsDeFil;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Appels lancés depuis les fils d'échanges (ADR-0182, Liquibase 224; ADR-0229) : la session — état, présents, depuis
 * quand — se range en entier à chaque geste. Rien n'y est enregistré de la voix ni de l'image.
 */
@Repository
public class DepotAppelsDeFilJpa implements DepotAppelsDeFil {

    private final AppelsDeFilRepository appels;
    private final InvitesAUnAppelDeFilRepository invites;

    public DepotAppelsDeFilJpa(AppelsDeFilRepository appels, InvitesAUnAppelDeFilRepository invites) {
        this.appels = appels;
        this.invites = invites;
    }

    @Override
    @Transactional
    public void enregistrer(AppelDeFil appel) {
        appels.ranger(appel);
        AppelDeFil.Lancement lancement = appel.lancement();
        appel.invites().forEach(invite -> invites.ranger(lancement.identifiant(), lancement.etablissement(), invite));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AppelDeFil> appel(ContexteAutorisation contexte, UUID identifiant) {
        return avecLeursInvites(contexte, appels.findByEtablissementAndIdentifiant(contexte.etablissement().code(),
                identifiant)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppelDeFil> appelsVivants(ContexteAutorisation contexte, List<UUID> fils) {
        if (fils.isEmpty()) {
            return List.of();
        }
        return avecLeursInvites(contexte, appels.vivants(contexte.etablissement().code(), fils));
    }

    private List<AppelDeFil> avecLeursInvites(ContexteAutorisation contexte, List<AppelDeFilJpa> lus) {
        if (lus.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<AppelDeFil.Invite>> parAppel = invites.findByEtablissementAndAppelInOrderByCompteAsc(
                        contexte.etablissement().code(), lus.stream().map(AppelDeFilJpa::identifiant).toList())
                .stream().collect(Collectors.groupingBy(InviteAUnAppelDeFilJpa::appel,
                        Collectors.mapping(InviteAUnAppelDeFilJpa::versDomaine, Collectors.toList())));
        return lus.stream().map(lu -> lu.versDomaine(parAppel.getOrDefault(lu.identifiant(), List.of()))).toList();
    }
}
