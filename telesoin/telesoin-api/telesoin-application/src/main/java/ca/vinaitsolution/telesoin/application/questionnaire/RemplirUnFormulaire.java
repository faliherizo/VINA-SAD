package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Formulaires de l'intervenant : évaluations, grilles, notes structurées (DYN-07).
 *
 * <p>Même moteur que les questionnaires de l'usager — mêmes types de question, mêmes conditions
 * d'affichage, même version publiée immuable — et non un second : un formulaire se conçoit sans
 * programmation dans l'éditeur existant, puis se destine à l'intervenant. La saisie référence la
 * version présentée (FONC-T05); republier ne change jamais le sens d'une fiche déjà remplie.
 */
public class RemplirUnFormulaire {

    private static final int FICHES_MAXIMUM = 200;

    private final DepotQuestionnaires depot;
    private final DepotUsagers usagers;
    private final SituationsDeSaisie situations;
    private final Clock horloge;

    /** Sans lecture de la situation : seuls les formulaires sans règle d'applicabilité se remplissent. */
    public RemplirUnFormulaire(DepotQuestionnaires depot, DepotUsagers usagers, Clock horloge) {
        this(depot, usagers, SituationsDeSaisie.INCONNUE, horloge);
    }

    public RemplirUnFormulaire(DepotQuestionnaires depot, DepotUsagers usagers, SituationsDeSaisie situations,
                               Clock horloge) {
        this.depot = depot;
        this.usagers = usagers;
        this.situations = situations;
        this.horloge = horloge;
    }

    public record Commande(IdentifiantUsager usager, String codeFormulaire, Map<String, String> reponses) {
    }

    /** Une fiche remplie, lue avec la version qui l'a recueillie — titre et libellés d'alors. */
    public record VueFiche(UUID identifiant, String codeFormulaire, int numeroVersion, String titre,
                           Instant rempliA, String auteur, Map<String, String> reponses) {
    }

    /** Formulaires en vigueur que l'intervenant peut remplir. */
    public List<VersionQuestionnaire> offerts(ContexteAutorisation contexte) {
        contexte.exigerPermission("questionnaires.formulaires.remplir", Role.ROLE_TS_INTERVENANT);
        return depot.enVigueurPour(contexte.etablissement(), Destination.INTERVENANT, horloge.instant());
    }

    @Journalise(ActeJournalise.REMPLIR_UN_FORMULAIRE)
    public UUID remplir(ContexteAutorisation contexte, Commande commande) {
        contexte.exigerPermission("questionnaires.formulaires.remplir", Role.ROLE_TS_INTERVENANT);
        exigerUsager(contexte, commande.usager());
        Instant maintenant = horloge.instant();

        VersionQuestionnaire version = depot
                .versionEnVigueur(contexte.etablissement(), commande.codeFormulaire(), maintenant)
                .orElseThrow(() -> new RessourceIntrouvable("Formulaire introuvable : " + commande.codeFormulaire()));
        version.exigerDestination(Destination.INTERVENANT);
        // Critère 4.9 : la règle d'applicabilité est revérifiée ici aussi, pour qu'un formulaire hors
        // de son champ ne se remplisse pas en appelant directement cette adresse.
        if (!version.applicabilite().estApplicableA(situations.situation(contexte, commande.usager(), null))) {
            throw new RegleMetierViolee("« %s » ne s'applique pas à cette situation.".formatted(version.titre()));
        }

        // Les règles du moteur valent ici comme pour l'usager : parcours recalculé au serveur,
        // obligatoires exigées, réponses hors parcours refusées.
        ReponseQuestionnaire fiche = ReponseQuestionnaire.soumettre(version, new ReponseQuestionnaire.Soumission(
                commande.usager(), contexte.etablissement(), maintenant, contexte.identifiantUtilisateur(),
                ModeCollecte.SAISIE_INTERVENANT, commande.reponses()));
        depot.enregistrerReponse(fiche);
        return fiche.identifiant();
    }

    /**
     * Fiches remplies au sujet d'un usager, les plus récentes d'abord.
     *
     * <p>Une réponse de l'usager saisie par l'intervenant au téléphone porte le même mode de collecte;
     * c'est donc la destination de la version répondue, non le mode, qui distingue une fiche.
     */
    @Journalise(ActeJournalise.CONSULTER_LES_FORMULAIRES_REMPLIS)
    public List<VueFiche> fiches(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("questionnaires.formulaires.remplir", Role.ROLE_TS_INTERVENANT);
        exigerUsager(contexte, usager);
        return depot.reponsesDe(contexte, usager, FICHES_MAXIMUM).stream()
                .map(reponse -> depot.version(contexte.etablissement(), reponse.codeQuestionnaire(),
                                reponse.numeroVersion())
                        .filter(version -> version.destination() == Destination.INTERVENANT)
                        .map(version -> new VueFiche(reponse.identifiant(), reponse.codeQuestionnaire(),
                                reponse.numeroVersion(), version.titre(), reponse.repondueA(), reponse.auteur(),
                                reponse.reponses())))
                .flatMap(java.util.Optional::stream)
                .toList();
    }

    private void exigerUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        usagers.parIdentifiant(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("Usager introuvable dans cet établissement."));
    }
}
