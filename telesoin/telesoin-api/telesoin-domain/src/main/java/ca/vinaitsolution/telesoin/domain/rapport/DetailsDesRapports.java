package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;
import java.util.Set;

/**
 * Les détails que déclarent les rapports du catalogue (critère 11.2 du Devis, ADR-0034, ADR-0175 et ADR-0220) : pour
 * chacun, la ligne qu'il désigne, ce que montrent ses éléments et le droit de leurs données — celui de la liste
 * d'origine, jamais un droit plus large.
 *
 * <p>Une déclaration n'offre rien par elle-même : c'est la source qui la sert qui s'inscrit au
 * {@link CatalogueDesDetails}.
 */
public final class DetailsDesRapports {

    private static final String DEMANDES = "/demandes/{reference}";
    private static final String DOSSIER = "/usagers/{usager}";
    private static final DroitDesDonnees LIRE_LES_DEMANDES = new DroitDesDonnees("demandes.demandes.consulter",
            Set.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION), true);
    private static final TypeRapport.ColonneRapport USAGER = colonne("usager", "Usager visé", "texte");
    private static final TypeRapport.ColonneRapport EQUIPE = colonne("equipe",
            "Équipe responsable; « Sans équipe » si aucune ne l'est", "texte");

    public static final DetailOffert DELAIS_DES_DEMANDES = new DetailOffert(TypeRapport.DELAIS_DES_DEMANDES,
            List.of("service", "territoire", "intervalle"), new ElementsDuDetail(List.of(USAGER, EQUIPE,
            colonne("recue_a", "Réception de la demande (UTC)", "horodatage"),
            colonne("jalon_a", "Jalon atteint (UTC) : assignation, première intervention ou prise en charge selon "
                    + "l'intervalle", "horodatage"),
            colonne("delai_heures", "Délai entre la réception et le jalon", "décimal")), true, DEMANDES),
            LIRE_LES_DEMANDES);

    /* Addenda 1, Q33 (ADR-0175) : les demandes qui attendent encore leur premier service à la fin de la période. */
    public static final DetailOffert USAGERS_EN_ATTENTE = new DetailOffert(
            TypeRapport.USAGERS_EN_ATTENTE_PREMIER_SERVICE, List.of("niveau", "regroupement"),
            new ElementsDuDetail(List.of(USAGER, EQUIPE,
                    colonne("recue_a", "Réception de la demande (UTC) : début de l'attente", "horodatage"),
                    colonne("service", "Service demandé : sa liste d'attente", "texte"),
                    colonne("priorite", "Priorité de la demande à la date", "texte"),
                    colonne("attente_jours", "Attente en cours à la date, en jours", "décimal"),
                    colonne("inscrite_en_liste", "Inscrite sur la liste d'attente de son service", "booléen")),
                    true, DEMANDES), LIRE_LES_DEMANDES);

    /*
     * US-618 : derrière une ligne de la durée de l'attente, les demandes qu'elle mesure — en cours à la fin de la
     * période, ou servies dans la période.
     */
    public static final DetailOffert DUREE_ATTENTE = new DetailOffert(TypeRapport.DUREE_ATTENTE_PREMIER_SERVICE,
            List.of("niveau", "regroupement", "attente"), new ElementsDuDetail(List.of(USAGER, EQUIPE,
            colonne("recue_a", "Réception de la demande (UTC) : début de l'attente", "horodatage"),
            colonne("service", "Service demandé", "texte"),
            colonne("priorite", "Priorité de la demande à la date", "texte"),
            colonne("premier_service_a", "Première intervention (UTC); vide si l'attente est en cours", "horodatage"),
            colonne("attente_jours", "Attente mesurée, en jours", "décimal")), true, DEMANDES), LIRE_LES_DEMANDES);

    /* US-618 : les interventions consignées que compte une ligne, sous le droit de consulter le dossier. */
    public static final DetailOffert ACTIVITE_CLINIQUE = new DetailOffert(TypeRapport.ACTIVITE_CLINIQUE,
            List.of("equipe", "type_intervention"), new ElementsDuDetail(List.of(USAGER, EQUIPE,
            colonne("realisee_a", "Réalisation de l'intervention (UTC)", "horodatage"),
            colonne("duree_minutes", "Durée consignée", "entier")), true, DOSSIER + "/notes-et-formulaires"),
            new DroitDesDonnees("dossier-sante.dossier.consulter",
                    Set.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE), true));

    /* US-618 : les occurrences attendues échues d'un protocole, sous le droit de consulter la cohorte. */
    public static final DetailOffert ADHESION = new DetailOffert(TypeRapport.ADHESION, List.of("code_protocole"),
            new ElementsDuDetail(List.of(USAGER, EQUIPE,
                    colonne("parametre", "Paramètre attendu", "texte"),
                    colonne("echeance", "Échéance de l'occurrence (UTC)", "horodatage"),
                    colonne("statut", "SATISFAITE, NON_PRISE, PRISE_NON_TRANSMISE, PLANIFIEE ou ANNULEE", "texte")),
                    true, DOSSIER), new DroitDesDonnees("telesurveillance.cohorte.consulter",
            Set.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION), true));

    /* US-618 : les alertes générées d'un niveau, sous le droit de consulter les alertes et sa portée d'équipe. */
    public static final DetailOffert ALERTES = new DetailOffert(TypeRapport.ALERTES, List.of("niveau"),
            new ElementsDuDetail(List.of(USAGER, EQUIPE,
                    colonne("generee_a", "Génération de l'alerte (UTC)", "horodatage"),
                    colonne("etat", "État de l'alerte", "texte"),
                    colonne("prise_en_charge_a", "Prise en charge (UTC); vide si elle ne l'est pas", "horodatage"),
                    colonne("delai_minutes", "Délai de prise en charge; vide sans prise en charge", "entier"),
                    colonne("faux_positif", "Fermée sur un motif de faux positif", "booléen")), true, DOSSIER),
            new DroitDesDonnees("telesurveillance.alertes.consulter",
                    Set.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE), true));

    /* US-618 : les appareils d'une famille et d'un état; un appareil ne nomme personne. */
    public static final DetailOffert PARC = new DetailOffert(TypeRapport.PARC, List.of("famille", "etat"),
            new ElementsDuDetail(List.of(
                    colonne("numero_de_serie", "Numéro de série de l'appareil", "texte"),
                    colonne("modele", "Modèle", "texte"),
                    colonne("entre_en_parc_a", "Entrée au parc (UTC)", "horodatage"),
                    colonne("attribue", "Attribué à un usager", "booléen"),
                    colonne("reattributions", "Réattributions cumulées", "entier")), false, null),
            new DroitDesDonnees("objets-connectes.parc.consulter",
                    Set.of(Role.ROLE_TS_PARC, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE), false));

    /* US-618 : les exécutions d'un acte journalisé, sous le droit de consulter le journal; aucun usager n'y paraît. */
    public static final DetailOffert UTILISATION = new DetailOffert(TypeRapport.UTILISATION,
            List.of("acte", "clinique"), new ElementsDuDetail(List.of(
            colonne("survenu_a", "Exécution de l'acte (UTC)", "horodatage"),
            colonne("auteur", "Auteur de l'acte", "texte"),
            colonne("reussi", "L'acte a-t-il réussi", "booléen"),
            colonne("duree_ms", "Durée de l'exécution, en millisecondes", "entier"),
            colonne("provenance", "Provenance de l'acte", "texte")), false, null),
            new DroitDesDonnees("plateforme.journal.consulter",
                    Set.of(Role.ROLE_TS_ADMINISTRATION, Role.ROLE_TS_PILOTAGE), false));

    private DetailsDesRapports() {
    }

    private static TypeRapport.ColonneRapport colonne(String nom, String description, String type) {
        return new TypeRapport.ColonneRapport(nom, description, type);
    }
}
