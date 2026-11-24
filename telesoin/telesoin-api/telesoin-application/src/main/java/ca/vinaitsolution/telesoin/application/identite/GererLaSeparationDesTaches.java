package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.DepotIncompatibilitesDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions.Paire;
import ca.vinaitsolution.telesoin.domain.identite.SeparationDesTaches;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Critère 18.8 du Devis (ADR-0082) — l'administration de l'établissement déclare les paires de permissions
 * qu'une même personne ne peut détenir ensemble, et les lève.
 *
 * <p>La même permission que pour composer les rôles : qui compose les rôles doit pouvoir s'interdire une
 * composition. Une règle se déclare sur des permissions composables, une fois par paire, et jamais sur une
 * paire qu'un rôle réunit déjà; levée, elle reste au registre.
 */
public class GererLaSeparationDesTaches {

    private final ChargementDesRoles roles;
    private final DepotIncompatibilitesDePermissions depot;
    private final CatalogueDesPermissions catalogue;

    public GererLaSeparationDesTaches(ChargementDesRoles roles, DepotIncompatibilitesDePermissions depot,
                                      CatalogueDesPermissions catalogue) {
        this.roles = roles;
        this.depot = depot;
        this.catalogue = catalogue;
    }

    /** Une règle en vigueur, telle que l'écran la montre. */
    public record VueIncompatibilite(String id, String premiere, String seconde, String motif, String declareePar,
                                     Instant declareeLe) {
    }

    public List<VueIncompatibilite> lister(ContexteAutorisation contexte) {
        exigerAdministration(contexte);
        return separation(contexte).regles().stream().map(GererLaSeparationDesTaches::vue).toList();
    }

    @Journalise(ActeJournalise.ADMINISTRER_LA_SEPARATION_DES_TACHES)
    public VueIncompatibilite declarer(ContexteAutorisation contexte, Paire paire) {
        exigerAdministration(contexte);
        IncompatibiliteDePermissions regle = IncompatibiliteDePermissions.declarer(roles.nouvelIdentifiant(),
                contexte.etablissement(), paire, roles.signature(contexte), catalogue);
        separation(contexte).declarer(regle, roles.charger(contexte.etablissement()));
        depot.declarer(regle);
        return vue(regle);
    }

    @Journalise(ActeJournalise.ADMINISTRER_LA_SEPARATION_DES_TACHES)
    public void lever(ContexteAutorisation contexte, UUID id) {
        exigerAdministration(contexte);
        IncompatibiliteDePermissions regle = separation(contexte).regle(id);
        depot.lever(contexte.etablissement(), regle.identifiant(), roles.signature(contexte));
    }

    private SeparationDesTaches separation(ContexteAutorisation contexte) {
        return SeparationDesTaches.de(depot.enVigueur(contexte.etablissement()));
    }

    private static VueIncompatibilite vue(IncompatibiliteDePermissions regle) {
        return new VueIncompatibilite(regle.identifiant().toString(), regle.premiere(), regle.seconde(), regle.motif(),
                regle.declaration().par(), regle.declaration().le());
    }

    static void exigerAdministration(ContexteAutorisation contexte) {
        contexte.exigerPermission("identite.roles.administrer", Role.ROLE_TS_ADMINISTRATION);
    }
}
