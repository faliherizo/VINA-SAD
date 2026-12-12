package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.tenant.ParametrageDeBaseALInscription;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.DepotIncompatibilitesDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions.Paire;
import ca.vinaitsolution.telesoin.domain.identite.SeparationDesTaches;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.time.Clock;
import java.util.List;

/**
 * Critère 18.8 du Devis (US-627, ADR-0237) — à l'inscription d'un établissement, déclare les paires de base de la
 * séparation des tâches, signées « plateforme » comme les rôles de départ.
 *
 * <p>Une paire déjà en vigueur n'est pas redéclarée. Les règles passent par la même vérification que celles que
 * l'administration déclare : une paire qu'un rôle réunirait serait refusée, et l'inscription avec elle — ce que
 * {@code ParametrageDeBaseTest} empêche d'arriver en vérifiant les rôles de départ à chaque construction.
 */
public class PoserLesPairesDeBase implements ParametrageDeBaseALInscription {

    private final ChargementDesRoles roles;
    private final DepotIncompatibilitesDePermissions depot;
    private final CatalogueDesPermissions catalogue;
    private final List<Paire> paires;
    private final Clock horloge;

    public PoserLesPairesDeBase(ChargementDesRoles roles, DepotIncompatibilitesDePermissions depot,
                                CatalogueDesPermissions catalogue, List<Paire> paires, Clock horloge) {
        this.roles = roles;
        this.depot = depot;
        this.catalogue = catalogue;
        this.paires = List.copyOf(paires);
        this.horloge = horloge;
    }

    @Override
    public void poser(IdentifiantEtablissement etablissement) {
        SeparationDesTaches separation = SeparationDesTaches.de(depot.enVigueur(etablissement));
        for (Paire paire : paires) {
            IncompatibiliteDePermissions regle = IncompatibiliteDePermissions.declarer(roles.nouvelIdentifiant(),
                    etablissement, paire, SignatureDeVersion.plateforme(horloge.instant()), catalogue);
            if (dejaEnVigueur(separation, regle)) {
                continue;
            }
            separation = separation.declarer(regle, roles.charger(etablissement));
            depot.declarer(regle);
        }
    }

    private static boolean dejaEnVigueur(SeparationDesTaches separation, IncompatibiliteDePermissions regle) {
        return separation.regles().stream().anyMatch(existante -> existante.premiere().equals(regle.premiere())
                && existante.seconde().equals(regle.seconde()));
    }
}
