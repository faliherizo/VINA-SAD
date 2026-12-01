package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.sante.DepotAllergies;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergie;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergiqueDuDossier;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Volet allergique du dossier : les allergies, et l'état du volet lui-même.
 *
 * <p>Deux choses distinctes, et c'est tout l'objet de ce cas d'utilisation. Une liste vide ne dit
 * pas si la personne n'a aucune allergie ou si personne ne le lui a demandé ; la première situation
 * autorise, la seconde impose de vérifier. Déclarer « aucune allergie connue » est donc un acte,
 * daté et imputable, au même titre que consigner une allergie.
 *
 * <p>Le passage à « documenté » est <strong>automatique</strong> dès qu'une allergie est consignée.
 * Demander en plus à l'intervenante de changer l'état ferait dépendre l'exactitude du dossier d'un
 * geste qu'elle oubliera un jour sur deux.
 *
 * <p><strong>Portée</strong> (FONC-T01). Lire, consigner et réviser ne s'exercent, à portée
 * d'équipe, que sur les usagers dont une équipe active de la personne est responsable.
 *
 * <p><strong>Champ d'exercice</strong> (Devis 4.1, US-452). Consigner, réviser et déclarer « aucune allergie
 * connue » exigent qu'un champ d'exercice de la personne ouvre la règle du volet, si l'établissement en a
 * défini une — l'agent d'inscription compris : c'est à l'établissement de lui reconnaître ce champ.
 */
public class TenirLesAllergies {

    private static final String CONSIGNER_UNE_ALLERGIE = "dossier-sante.allergies.consigner";
    private static final String CONSIGNER = "dossier-sante.dossier.consigner";

    private final DepotAllergies depotAllergies;
    private final PorteeDuDossier portee;
    private final ConsulterLesReferentiels referentiels;
    private final ReglesDeConsignation regles;
    private final Clock horloge;

    /** Les dépendances, regroupées : la règle de consignation s'ajoute aux sources (US-452). */
    public record Sources(DepotAllergies depotAllergies, PorteeDuDossier portee,
                          ConsulterLesReferentiels referentiels, ReglesDeConsignation regles) {
    }

    /** Sans règle de consignation : la permission seule décide, comme avant US-452. */
    public TenirLesAllergies(DepotAllergies depotAllergies, PorteeDuDossier portee,
                             ConsulterLesReferentiels referentiels, Clock horloge) {
        this(new Sources(depotAllergies, portee, referentiels, ReglesDeConsignation.AUCUNE), horloge);
    }

    public TenirLesAllergies(Sources sources, Clock horloge) {
        this.depotAllergies = sources.depotAllergies();
        this.portee = sources.portee();
        this.referentiels = sources.referentiels();
        this.regles = sources.regles();
        this.horloge = horloge;
    }

    public record Consignation(IdentifiantUsager usager, String substance,
                               UUID categorie, UUID criticite, String reaction) {
    }

    /** {@code criticite} : la nouvelle criticité, ou {@code null} pour garder celle de l'allergie. */
    public record Revision(UUID allergie, StatutAllergie statut, UUID criticite,
                           String reaction, String motif) {
    }

    /** Le volet allergique complet : son état, et ses lignes de la plus grave à la moins grave. */
    public record VoletAllergique(VuesDuDossierDeSante.VueStatutAllergique statut,
                                  List<VuesDuDossierDeSante.VueAllergie> allergies) {
    }

    public VoletAllergique consulter(ContexteAutorisation contexte, IdentifiantUsager usager) {
        exigerLaLecture(contexte, usager);
        return volet(contexte, usager);
    }

    /**
     * Le volet, sans revérifier le titre de lecture.
     *
     * <p>Sert à rendre au demandeur ce qu'il vient lui-même d'écrire. L'agent d'inscription recueille
     * les allergies sans avoir pour autant accès au dossier clinique : lui refuser de voir la liste
     * qu'il vient de compléter l'obligerait à saisir à l'aveugle, et il ne verrait pas qu'il vient
     * d'ajouter un doublon.
     */
    private VoletAllergique volet(ContexteAutorisation contexte, IdentifiantUsager usager) {
        ListesDesAllergies listes = ListesDesAllergies.de(referentiels, contexte.etablissement());
        return new VoletAllergique(
                VuesDuDossierDeSante.versVue(statutCourant(contexte, usager)),
                depotAllergies.duDossier(contexte, usager).stream()
                        .sorted(listes.laPlusGraveDAbord())
                        .map(allergie -> VuesDuDossierDeSante.versVue(allergie, listes))
                        .toList());
    }

    @Journalise(ActeJournalise.CONSIGNER_ALLERGIE)
    public VoletAllergique consigner(ContexteAutorisation contexte, Consignation commande) {
        UsagerInscrit inscrit = exigerLaConsignation(contexte, commande.usager());
        consignerLAllergie(contexte, inscrit, commande);
        return volet(contexte, commande.usager());
    }

    /**
     * Verse au volet une réaction observée au suivi de la médication (addenda 1, Q40; ADR-0176), sous les mêmes droits
     * et la même règle que la consignation. Une allergie encore opposable de la même substance — sans accent, casse ni
     * blancs — est <strong>reprise telle quelle</strong> : ni doublée, ni écrasée; sa criticité et sa réaction restent
     * celles qu'elle porte, et seule une révision motivée les change.
     *
     * @return l'allergie où la réaction est versée : créée, ou déjà connue
     */
    @Journalise(ActeJournalise.CONSIGNER_ALLERGIE)
    public UUID verserUneReactionObservee(ContexteAutorisation contexte, Consignation commande) {
        UsagerInscrit inscrit = exigerLaConsignation(contexte, commande.usager());
        return depotAllergies.duDossier(contexte, commande.usager()).stream()
                .filter(allergie -> allergie.designeLaMemeSubstance(commande.substance()))
                .map(AllergieOuIntolerance::identifiant)
                .findFirst()
                .orElseGet(() -> consignerLAllergie(contexte, inscrit, commande).identifiant());
    }

    private UsagerInscrit exigerLaConsignation(ContexteAutorisation contexte, IdentifiantUsager usager) {
        // L'agent d'inscription recueille les allergies au moment de l'inscription : les lui
        // refuser obligerait à rappeler l'usager plus tard pour une question déjà posée.
        contexte.exigerPermission("dossier-sante.allergies.consigner", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION);
        exigerLeVolet(contexte);
        return portee.exigerLEcriture(contexte, CONSIGNER_UNE_ALLERGIE, usager);
    }

    private AllergieOuIntolerance consignerLAllergie(ContexteAutorisation contexte, UsagerInscrit inscrit,
                                                     Consignation commande) {
        Instant maintenant = horloge.instant();

        // Catégorie et criticité se choisissent parmi les valeurs actives; la criticité lue
        // accompagne la déclaration, son attribut décide si la réaction doit être décrite.
        ValeurDeReferentiel criticite = referentiels.exigerActive(contexte.etablissement(),
                AllergieOuIntolerance.REFERENTIEL_DE_LA_CRITICITE, commande.criticite());
        AllergieOuIntolerance allergie = AllergieOuIntolerance.consigner(
                new AllergieOuIntolerance.Declaration(inscrit.usager(), inscrit.etablissement(),
                        commande.substance(),
                        referentiels.exigerActive(contexte.etablissement(),
                                AllergieOuIntolerance.REFERENTIEL_DE_LA_CATEGORIE, commande.categorie()).id(),
                        criticite.id(), commande.reaction()),
                criticite, contexte.identifiantUtilisateur(), maintenant);
        depotAllergies.enregistrer(allergie);

        depotAllergies.enregistrerLeStatut(statutCourant(contexte, commande.usager())
                .avecUneAllergieConsignee(contexte.identifiantUtilisateur(), maintenant));
        return allergie;
    }

    @Journalise(ActeJournalise.CONSIGNER_ALLERGIE)
    public VoletAllergique reviser(ContexteAutorisation contexte, Revision commande) {
        contexte.exigerPermission("dossier-sante.dossier.consigner", Role.ROLE_TS_INTERVENANT);
        exigerLeVolet(contexte);
        AllergieOuIntolerance allergie = depotAllergies
                .parIdentifiant(contexte, commande.allergie())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.sante.allergie-introuvable",
                        "Allergie introuvable."));
        contexte.exigerMemeEtablissement(allergie.etablissement());
        portee.exiger(contexte, CONSIGNER, allergie.usager());

        allergie.reviser(commande.statut(), criticiteRetenue(contexte, allergie, commande),
                commande.reaction(), commande.motif(), contexte.identifiantUtilisateur(), horloge.instant());
        depotAllergies.enregistrer(allergie);
        return volet(contexte, allergie.usager());
    }

    /**
     * La criticité après révision : la nouvelle, choisie parmi les valeurs actives; à défaut celle de
     * l'allergie, relue même désactivée depuis — garder ce qui était consigné n'est pas un choix.
     */
    private ValeurDeReferentiel criticiteRetenue(ContexteAutorisation contexte, AllergieOuIntolerance allergie,
                                                 Revision commande) {
        if (commande.criticite() == null) {
            return ListesDesAllergies.de(referentiels, contexte.etablissement()).criticite(allergie);
        }
        return referentiels.exigerActive(contexte.etablissement(),
                AllergieOuIntolerance.REFERENTIEL_DE_LA_CRITICITE, commande.criticite());
    }

    /**
     * Consigne qu'aucune allergie n'est connue.
     *
     * <p>Refusé si le dossier en porte déjà une : la déclaration serait fausse, et l'écran ne
     * saurait plus laquelle des deux affirmations croire.
     */
    @Journalise(ActeJournalise.DECLARER_STATUT_ALLERGIQUE)
    public VoletAllergique declarerAucuneAllergieConnue(ContexteAutorisation contexte,
                                                        IdentifiantUsager usager) {
        contexte.exigerPermission("dossier-sante.allergies.consigner", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION);
        exigerLeVolet(contexte);
        UsagerInscrit inscrit = portee.exigerLEcriture(contexte, CONSIGNER_UNE_ALLERGIE, usager);
        if (!depotAllergies.duDossier(contexte, usager).isEmpty()) {
            throw new RegleMetierViolee(
                    "refus.application.sante.dossier-porte-deja-moins-allergie-aucune", "Ce dossier porte déjà au moins une allergie : « aucune allergie connue » le "
                            + "contredirait.");
        }
        depotAllergies.enregistrerLeStatut(StatutAllergiqueDuDossier.aucuneConnue(inscrit.usager(),
                inscrit.etablissement(), contexte.identifiantUtilisateur(), horloge.instant()));
        return volet(contexte, usager);
    }

    private StatutAllergiqueDuDossier statutCourant(ContexteAutorisation contexte,
                                                    IdentifiantUsager usager) {
        return depotAllergies.statut(contexte, usager)
                .orElseGet(() -> StatutAllergiqueDuDossier.nonDocumente(usager,
                        contexte.etablissement()));
    }

    private void exigerLeVolet(ContexteAutorisation contexte) {
        regles.exigerOuverte(contexte, NatureDeConsignation.ALLERGIE, NatureDeConsignation.REFERENCE_DU_VOLET);
    }

    private void exigerLaLecture(ContexteAutorisation contexte, IdentifiantUsager usager) {
        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);
    }
}
