package ca.vinaitsolution.telesoin.application.rapport;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.OffreDesFonctionnalites;
import ca.vinaitsolution.telesoin.domain.rapport.DepotDetailDesRapports;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.LigneDeDetail;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Accès au détail soutenant un indicateur (critère 11.2 du Devis, ADR-0034) : derrière une ligne agrégée,
 * la liste nominative des éléments qu'elle compte.
 *
 * <p>Trois portes, toutes exigées. Le droit au détail des rapports ({@code rapports.detail.consulter}),
 * que l'extraction n'a pas : elle travaille sur des données pseudonymisées. Le droit de lire les données
 * détaillées elles-mêmes — pour les délais des demandes, celui de consulter les demandes. Et la portée
 * d'équipe de ce dernier droit, donnée au dépôt : le détail ne montre jamais une demande que la file des
 * demandes aurait cachée à la même personne.
 *
 * <p>Le détail nomme des personnes : sa lecture est journalisée, comme celle de la liste d'origine.
 */
public class ForerUnIndicateur {

    private static final String CONSULTER_LES_DEMANDES = "demandes.demandes.consulter";

    private final DepotDetailDesRapports detail;
    private final DepotOrganisation organisation;
    private final DepotUsagers usagers;
    private final OffreDesFonctionnalites fonctionnalites;

    public ForerUnIndicateur(DepotDetailDesRapports detail, DepotOrganisation organisation, DepotUsagers usagers,
                             OffreDesFonctionnalites fonctionnalites) {
        this.detail = detail;
        this.organisation = organisation;
        this.usagers = usagers;
        this.fonctionnalites = fonctionnalites;
    }

    public record VueColonne(String nom, String description, String type) {
    }

    /** Un élément : son écran, puis ses cellules dans l'ordre des colonnes. */
    public record VueElement(String lien, List<String> cellules) {
    }

    /**
     * @param tronque vrai si la ligne compte plus de {@link DetailOffert#LIGNES_AU_PLUS} éléments, dont
     *                seuls les premiers sont montrés
     */
    public record VueDuDetail(String code, String titre, Map<String, String> ligne, List<VueColonne> colonnes,
                              List<VueElement> elements, boolean tronque, Instant debut, Instant fin) {
    }

    @Journalise(ActeJournalise.CONSULTER_LE_DETAIL_D_UN_INDICATEUR)
    public VueDuDetail detail(ContexteAutorisation contexte, TypeRapport type, PortefeuilleRapport portefeuille,
                              Map<String, String> valeursDeLaLigne) {
        contexte.exigerPermission("rapports.detail.consulter", Role.ROLE_TS_PILOTAGE);
        // Un rapport retiré à l'établissement (US-567) ne s'ouvre pas davantage par son détail.
        fonctionnalites.exigerOfferte(contexte, type.fonctionnalite());
        DetailOffert offert = DetailOffert.exiger(type);
        Map<String, String> ligne = offert.ligne(valeursDeLaLigne);
        PorteeDeLecture portee = porteeDesDonnees(contexte);
        List<LigneDeDetail> lues = detail.detail(contexte, offert, portefeuille, ligne, portee);
        boolean tronque = lues.size() > DetailOffert.LIGNES_AU_PLUS;
        List<LigneDeDetail> montrees = tronque ? lues.subList(0, DetailOffert.LIGNES_AU_PLUS) : lues;
        return new VueDuDetail(type.code(), type.titre(), ligne,
                offert.colonnes().stream().map(c -> new VueColonne(c.nom(), c.description(), c.type())).toList(),
                elements(contexte, offert, montrees), tronque, portefeuille.debut(), portefeuille.fin());
    }

    /**
     * Le droit de lire les demandes et sa portée. Seules les demandes offrent un détail aujourd'hui
     * ({@link DetailOffert#de}); un rapport détaillé de plus ajoutera ici le droit de ses propres données.
     */
    private PorteeDeLecture porteeDesDonnees(ContexteAutorisation contexte) {
        contexte.exigerPermission("demandes.demandes.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION);
        return new PorteeDesEquipes(organisation).de(contexte, CONSULTER_LES_DEMANDES);
    }

    private List<VueElement> elements(ContexteAutorisation contexte, DetailOffert offert, List<LigneDeDetail> lignes) {
        Map<IdentifiantUsager, String> noms = usagers.parIdentifiants(contexte,
                        lignes.stream().map(LigneDeDetail::usager).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Usager::identifiant, Usager::nomAffichage, (premier, second) -> premier));
        Map<IdentifiantEquipe, String> equipes = new HashMap<>();
        List<VueElement> elements = new ArrayList<>();
        for (LigneDeDetail ligne : lignes) {
            List<String> cellules = new ArrayList<>();
            // « Personne suivie » plutôt qu'un identifiant : un écran ne montre jamais un UUID.
            cellules.add(noms.getOrDefault(ligne.usager(), "Personne suivie"));
            cellules.add(equipes.computeIfAbsent(ligne.equipe(), equipe -> organisation.equipe(contexte, equipe)
                    .map(Equipe::libelle).orElse("Équipe retirée")));
            cellules.addAll(ligne.valeurs());
            elements.add(new VueElement(offert.chemin().replace("{reference}", ligne.reference()), cellules));
        }
        return elements;
    }
}
