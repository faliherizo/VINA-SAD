package ca.vinaitsolution.telesoin.application.rapport;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.rapport.DepotRapports;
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

    public ProduireUnRapport(DepotRapports depot) {
        this.depot = depot;
    }

    public record VueTypeRapport(String code, String titre, String description,
                                 List<VueColonne> colonnes) {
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
        return Arrays.stream(TypeRapport.values())
                .map(type -> new VueTypeRapport(type.code(), type.titre(), type.description(),
                        type.colonnes().stream()
                                .map(colonne -> new VueColonne(colonne.nom(), colonne.description(),
                                        colonne.type()))
                                .toList()))
                .toList();
    }

    @Journalise(ActeJournalise.PRODUIRE_RAPPORT)
    public Rapport executer(ContexteAutorisation contexte, TypeRapport type,
                            PortefeuilleRapport portefeuille) {
        contexte.exigerPermission("rapports.rapports.produire",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_EXTRACTION);
        return depot.produire(contexte, type, portefeuille);
    }
}
