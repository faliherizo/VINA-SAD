package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.sante.CategorieAllergie;
import ca.vinaitsolution.telesoin.domain.sante.Criticite;
import ca.vinaitsolution.telesoin.domain.sante.DepotAllergies;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergie;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergiqueDuDossier;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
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
 */
public class TenirLesAllergies {

    private final DepotAllergies depotAllergies;
    private final DepotConsentements depotConsentements;
    private final Clock horloge;

    public TenirLesAllergies(DepotAllergies depotAllergies, DepotConsentements depotConsentements,
                             Clock horloge) {
        this.depotAllergies = depotAllergies;
        this.depotConsentements = depotConsentements;
        this.horloge = horloge;
    }

    public record Consignation(IdentifiantUsager usager, String substance,
                               CategorieAllergie categorie, Criticite criticite, String reaction) {
    }

    public record Revision(UUID allergie, StatutAllergie statut, Criticite criticite,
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
        return new VoletAllergique(
                VuesDuDossierDeSante.versVue(statutCourant(contexte, usager)),
                depotAllergies.duDossier(contexte, usager).stream()
                        // La plus grave d'abord : c'est l'information dont l'omission coûte le plus
                        // cher, et une liste alphabétique la noierait entre deux intolérances.
                        .sorted(Comparator
                                .comparingInt((AllergieOuIntolerance allergie) ->
                                        allergie.criticite().gravite()).reversed()
                                .thenComparing(AllergieOuIntolerance::substance))
                        .map(VuesDuDossierDeSante::versVue)
                        .toList());
    }

    @Journalise(ActeJournalise.CONSIGNER_ALLERGIE)
    public VoletAllergique consigner(ContexteAutorisation contexte, Consignation commande) {
        // L'agent d'inscription recueille les allergies au moment de l'inscription : les lui
        // refuser obligerait à rappeler l'usager plus tard pour une question déjà posée.
        contexte.exigerPermission("dossier-sante.allergies.consigner",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION);
        Instant maintenant = horloge.instant();

        AllergieOuIntolerance allergie = AllergieOuIntolerance.consigner(
                new AllergieOuIntolerance.Declaration(commande.usager(), contexte.etablissement(),
                        commande.substance(), commande.categorie(), commande.criticite(),
                        commande.reaction()),
                contexte.identifiantUtilisateur(), maintenant);
        depotAllergies.enregistrer(allergie);

        depotAllergies.enregistrerLeStatut(statutCourant(contexte, commande.usager())
                .avecUneAllergieConsignee(contexte.identifiantUtilisateur(), maintenant));

        return volet(contexte, commande.usager());
    }

    @Journalise(ActeJournalise.CONSIGNER_ALLERGIE)
    public VoletAllergique reviser(ContexteAutorisation contexte, Revision commande) {
        contexte.exigerPermission("dossier-sante.dossier.consigner", Role.ROLE_TS_INTERVENANT);
        AllergieOuIntolerance allergie = depotAllergies
                .parIdentifiant(contexte, commande.allergie())
                .orElseThrow(() -> new RessourceIntrouvable("Allergie introuvable."));
        contexte.exigerMemeEtablissement(allergie.etablissement());

        allergie.reviser(commande.statut(), commande.criticite(), commande.reaction(),
                commande.motif(), contexte.identifiantUtilisateur(), horloge.instant());
        depotAllergies.enregistrer(allergie);
        return volet(contexte, allergie.usager());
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
        contexte.exigerPermission("dossier-sante.allergies.consigner",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION);
        if (!depotAllergies.duDossier(contexte, usager).isEmpty()) {
            throw new RegleMetierViolee(
                    "Ce dossier porte déjà au moins une allergie : « aucune allergie connue » le "
                            + "contredirait.");
        }
        depotAllergies.enregistrerLeStatut(StatutAllergiqueDuDossier.aucuneConnue(usager,
                contexte.etablissement(), contexte.identifiantUtilisateur(), horloge.instant()));
        return volet(contexte, usager);
    }

    private StatutAllergiqueDuDossier statutCourant(ContexteAutorisation contexte,
                                                    IdentifiantUsager usager) {
        return depotAllergies.statut(contexte, usager)
                .orElseGet(() -> StatutAllergiqueDuDossier.nonDocumente(usager,
                        contexte.etablissement()));
    }

    private void exigerLaLecture(ContexteAutorisation contexte, IdentifiantUsager usager) {
        AccesAuDossier.exiger(contexte, usager, AccesAuDossier.Action.CONSULTER,
                depotConsentements.dontBeneficie(contexte.identifiantUtilisateur()),
                horloge.instant());
    }
}
