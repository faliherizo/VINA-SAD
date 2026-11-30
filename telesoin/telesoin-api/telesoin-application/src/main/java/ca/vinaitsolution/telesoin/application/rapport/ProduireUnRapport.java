package ca.vinaitsolution.telesoin.application.rapport;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleInactif;
import ca.vinaitsolution.telesoin.domain.plateforme.OffreDesFonctionnalites;
import ca.vinaitsolution.telesoin.domain.rapport.AffichageDuRapport;
import ca.vinaitsolution.telesoin.domain.rapport.DepotRapports;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.Rapport;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import java.util.Arrays;
import java.util.List;

/**
 * Production de rapports (section 8 de l'avis).
 *
 * <p>Décision d'architecture AD-26 : un rapport relit les mêmes faits que l'extraction, agrégés.
 * Aucun magasin d'agrégats n'est tenu à jour en parallèle, donc aucun chiffre ne peut diverger de
 * l'extraction remise à l'équipe d'évaluation.
 *
 * <p>Le catalogue est exposé avec ses colonnes et leur description : un gestionnaire doit pouvoir
 * savoir ce que compte une colonne avant de fonder une décision dessus.
 */
public class ProduireUnRapport {

    private final DepotRapports depot;
    private final ModulesOfferts modules;
    private final OffreDesFonctionnalites fonctionnalites;

    public ProduireUnRapport(DepotRapports depot, ModulesOfferts modules, OffreDesFonctionnalites fonctionnalites) {
        this.depot = depot;
        this.modules = modules;
        this.fonctionnalites = fonctionnalites;
    }

    /**
     * @param dimensionsDuDetail colonnes qui désignent une ligne dont le détail s'ouvre (critère 11.2);
     *                           vide si le rapport n'offre pas de détail
     */
    public record VueTypeRapport(String code, String titre, String description,
                                 List<VueColonne> colonnes, List<String> dimensionsDuDetail) {
    }

    public record VueColonne(String nom, String description, String type) {
    }

    /**
     * Le catalogue ouvre l'écran des rapports (DYN-09). Il admettait aussi l'intervenante, mais la
     * porte du transport la refusait : la permission reprend ce qui s'appliquait, sans rien rouvrir.
     */
    public List<VueTypeRapport> catalogue(ContexteAutorisation contexte) {
        contexte.exigerPermission("rapports.rapports.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_EXTRACTION);
        // Le détail n'est annoncé qu'à qui peut l'ouvrir : l'extraction, pseudonymisée, ne voit pas de noms.
        boolean peutForer = contexte.possedePermission("rapports.detail.consulter", Role.ROLE_TS_PILOTAGE);
        return Arrays.stream(TypeRapport.values())
                .filter(type -> estOffert(contexte, type))
                .map(type -> new VueTypeRapport(type.code(), type.titre(), type.description(),
                        type.colonnes().stream()
                                .map(colonne -> new VueColonne(colonne.nom(), colonne.description(),
                                        colonne.type()))
                                .toList(),
                        DetailOffert.de(type).filter(detail -> peutForer).map(DetailOffert::dimensions)
                                .orElse(List.of())))
                .toList();
    }

    @Journalise(ActeJournalise.PRODUIRE_RAPPORT)
    public Rapport executer(ContexteAutorisation contexte, TypeRapport type,
                            PortefeuilleRapport portefeuille) {
        return produire(contexte, type, portefeuille);
    }

    /**
     * Le rapport, filtré et trié (critère 11.2 du Devis, ADR-0034). Les filtres et le tri portent sur les
     * colonnes déclarées du type, vérifiées avant toute lecture : une colonne inconnue est refusée sans
     * que la base soit interrogée.
     */
    @Journalise(ActeJournalise.PRODUIRE_RAPPORT)
    public Rapport executer(ContexteAutorisation contexte, TypeRapport type, PortefeuilleRapport portefeuille,
                            AffichageDuRapport affichage) {
        AffichageDuRapport verifie = affichage.pour(type);
        return verifie.appliquer(produire(contexte, type, portefeuille));
    }

    private Rapport produire(ContexteAutorisation contexte, TypeRapport type, PortefeuilleRapport portefeuille) {
        contexte.exigerPermission("rapports.rapports.produire",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_EXTRACTION);
        type.moduleRequis().filter(module -> !modules.estOffert(contexte, module)).ifPresent(module -> {
            throw new ModuleInactif(module);
        });
        fonctionnalites.exigerOfferte(contexte, type.fonctionnalite());
        return depot.produire(contexte, type, portefeuille);
    }

    /**
     * Un rapport propre à un module facultatif (ADR-0166) n'est offert qu'avec ce module; et aucun ne l'est si
     * l'exploitation l'a retiré à l'établissement (US-567, ADR-0167).
     */
    private boolean estOffert(ContexteAutorisation contexte, TypeRapport type) {
        return type.moduleRequis().map(module -> modules.estOffert(contexte, module)).orElse(true)
                && fonctionnalites.estOfferte(contexte, type.fonctionnalite());
    }
}
