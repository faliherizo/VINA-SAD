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
import ca.vinaitsolution.telesoin.domain.rapport.CatalogueDesDetails;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.DroitDesDonnees;
import ca.vinaitsolution.telesoin.domain.rapport.LigneDeDetail;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.SourceDuDetail;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Accès au détail soutenant un indicateur (critère 11.2 du Devis, ADR-0034) : derrière une ligne agrégée,
 * la liste nominative des éléments qu'elle compte.
 *
 * <p>Trois portes, toutes exigées. Le droit au détail des rapports ({@code rapports.detail.consulter}),
 * que l'extraction n'a pas : elle travaille sur des données pseudonymisées. Le droit de lire les données
 * détaillées elles-mêmes, que chaque détail déclare ({@link DroitDesDonnees}) — consulter les demandes, les
 * alertes, le dossier, la cohorte, le parc ou le journal. Et, pour des éléments rattachés à une équipe, la portée
 * d'équipe de ce dernier droit, donnée à la source : le détail ne montre jamais un élément que la liste d'origine
 * aurait caché à la même personne.
 *
 * <p>Chaque rapport inscrit sa source au {@link CatalogueDesDetails} (US-618, ADR-0220) : ce cas d'utilisation ne
 * nomme aucun rapport. Le détail nomme des personnes : sa lecture est journalisée, comme celle de la liste d'origine.
 */
public class ForerUnIndicateur {

    private final CatalogueDesDetails details;
    private final DepotOrganisation organisation;
    private final DepotUsagers usagers;
    private final OffreDesRapports offre;

    public ForerUnIndicateur(CatalogueDesDetails details, DepotOrganisation organisation, DepotUsagers usagers,
                             OffreDesRapports offre) {
        this.details = details;
        this.organisation = organisation;
        this.usagers = usagers;
        this.offre = offre;
    }

    public record VueColonne(String nom, String description, String type) {
    }

    /** Un élément : son écran ({@code null} s'il n'en a pas), puis ses cellules dans l'ordre des colonnes. */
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
        // Un rapport retiré à l'établissement (US-567) ou hors de ses modules ne s'ouvre pas davantage par son détail.
        offre.exigerOffert(contexte, type);
        SourceDuDetail source = details.exiger(type);
        DetailOffert offert = source.offert();
        Map<String, String> ligne = offert.ligne(valeursDeLaLigne);
        PorteeDeLecture portee = porteeDesDonnees(contexte, offert.droit());
        List<LigneDeDetail> lues = source.detail(contexte, portefeuille, ligne, portee);
        boolean tronque = lues.size() > DetailOffert.LIGNES_AU_PLUS;
        List<LigneDeDetail> montrees = tronque ? lues.subList(0, DetailOffert.LIGNES_AU_PLUS) : lues;
        return new VueDuDetail(type.code(), type.titre(), ligne,
                offert.colonnes().stream().map(c -> new VueColonne(c.nom(), c.description(), c.type())).toList(),
                elements(contexte, offert, montrees), tronque, portefeuille.debut(), portefeuille.fin());
    }

    /**
     * Le droit de lire les données détaillées et sa portée : celle de l'équipe pour des éléments qui en relèvent,
     * tout l'établissement pour des données qui n'en relèvent pas (appareils, journal).
     */
    private PorteeDeLecture porteeDesDonnees(ContexteAutorisation contexte, DroitDesDonnees droit) {
        contexte.exigerPermission(droit.permission(), droit.roles());
        if (!droit.porteeDEquipe()) {
            return PorteeDeLecture.toutLEtablissement();
        }
        return new PorteeDesEquipes(organisation).de(contexte, droit.permission());
    }

    private List<VueElement> elements(ContexteAutorisation contexte, DetailOffert offert, List<LigneDeDetail> lignes) {
        Map<IdentifiantUsager, String> noms = offert.elements().nominatifs() ? noms(contexte, lignes) : Map.of();
        Map<IdentifiantEquipe, String> equipes = new HashMap<>();
        List<VueElement> elements = new ArrayList<>();
        for (LigneDeDetail ligne : lignes) {
            List<String> cellules = new ArrayList<>();
            if (offert.elements().nominatifs()) {
                // « Personne suivie » plutôt qu'un identifiant : un écran ne montre jamais un UUID.
                cellules.add(ligne.usagerVise().map(noms::get).orElse("Personne suivie"));
                cellules.add(ligne.equipePorteuse().map(equipe -> equipes.computeIfAbsent(equipe,
                        connue -> libelle(contexte, connue))).orElse("Sans équipe"));
            }
            cellules.addAll(ligne.valeurs());
            elements.add(new VueElement(offert.elements().lien(ligne).orElse(null), cellules));
        }
        return elements;
    }

    private Map<IdentifiantUsager, String> noms(ContexteAutorisation contexte, List<LigneDeDetail> lignes) {
        return usagers.parIdentifiants(contexte, lignes.stream().map(LigneDeDetail::usagerVise)
                        .flatMap(Optional::stream).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Usager::identifiant, Usager::nomAffichage, (premier, second) -> premier));
    }

    private String libelle(ContexteAutorisation contexte, IdentifiantEquipe equipe) {
        return organisation.equipe(contexte, equipe).map(Equipe::libelle).orElse("Équipe retirée");
    }
}
