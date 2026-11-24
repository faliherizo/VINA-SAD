package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.DepotIncompatibilitesDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.MatriceDesRoles;
import ca.vinaitsolution.telesoin.domain.identite.SeparationDesTaches;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;

/**
 * Critère 18.8 du Devis (ADR-0082) — la matrice des rôles et des permissions de l'établissement, telle que
 * l'organisme la relit pour vérifier le moindre privilège et la séparation des tâches. Le transport la
 * met en forme (CSV); l'export est journalisé.
 */
public class ExporterLaMatriceDesRoles {

    private final ChargementDesRoles roles;
    private final DepotIncompatibilitesDePermissions incompatibilites;
    private final CatalogueDesPermissions catalogue;

    public ExporterLaMatriceDesRoles(ChargementDesRoles roles, DepotIncompatibilitesDePermissions incompatibilites,
                                     CatalogueDesPermissions catalogue) {
        this.roles = roles;
        this.incompatibilites = incompatibilites;
        this.catalogue = catalogue;
    }

    /** Un tableau : l'en-tête, puis une ligne par permission. */
    public record VueMatrice(List<String> entete, List<List<String>> lignes) {
    }

    @Journalise(ActeJournalise.EXPORTER_LA_MATRICE_DES_ROLES)
    public VueMatrice exporter(ContexteAutorisation contexte) {
        GererLaSeparationDesTaches.exigerAdministration(contexte);
        MatriceDesRoles matrice = MatriceDesRoles.de(roles.charger(contexte.etablissement()), catalogue.composables(),
                SeparationDesTaches.de(incompatibilites.enVigueur(contexte.etablissement())));
        return new VueMatrice(matrice.entete(), matrice.lignes());
    }
}
