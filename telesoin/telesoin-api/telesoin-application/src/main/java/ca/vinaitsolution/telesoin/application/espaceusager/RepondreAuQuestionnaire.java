package ca.vinaitsolution.telesoin.application.espaceusager;

import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.RegleReponse;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.TransitionSuivi;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Soumission d'un questionnaire depuis l'espace de l'usager.
 *
 * <p>La version du questionnaire est résolue <strong>à la date de la réponse</strong> : la réponse
 * demeure liée à la formulation effectivement présentée à l'usager. Reformuler une question en cours
 * de projet ne rend donc pas les réponses antérieures incomparables — il reste visible qu'elles
 * portaient sur un autre libellé (décision d'architecture AD-03).
 */
public class RepondreAuQuestionnaire {

    private final DepotQuestionnaires depotQuestionnaires;
    private final DepotEpisodesSuivi depotEpisodes;
    private final DepotConsentements depotConsentements;
    private final DepotTaches depotTaches;
    private final CyclesDeVie cycles;
    private final Clock horloge;

    public RepondreAuQuestionnaire(DepotQuestionnaires depotQuestionnaires,
                                   DepotEpisodesSuivi depotEpisodes,
                                   DepotConsentements depotConsentements, DepotTaches depotTaches,
                                   CyclesDeVie cycles, Clock horloge) {
        this.cycles = cycles;
        this.depotQuestionnaires = depotQuestionnaires;
        this.depotEpisodes = depotEpisodes;
        this.depotConsentements = depotConsentements;
        this.depotTaches = depotTaches;
        this.horloge = horloge;
    }

    public record Commande(IdentifiantUsager usager, String codeQuestionnaire,
                           Map<String, String> reponses) {
    }

    @Journalise(ActeJournalise.REPONDRE_QUESTIONNAIRE)
    public UUID executer(ContexteAutorisation contexte, Commande commande) {
        Instant maintenant = horloge.instant();

        AccesAuDossier.exiger(contexte, commande.usager(), AccesAuDossier.Action.SAISIR_UNE_MESURE,
                depotConsentements.dontBeneficie(contexte.identifiantUtilisateur()), maintenant);

        EpisodeSuivi episode = depotEpisodes.episodeOuvertDe(contexte, commande.usager())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.espaceusager.aucun-suivi-cours-usager",
                        "Aucun suivi en cours pour cet usager."));

        VersionQuestionnaire version = depotQuestionnaires
                .versionEnVigueur(episode.etablissement(), commande.codeQuestionnaire(), maintenant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.espaceusager.questionnaire-introuvable",
                        "Questionnaire introuvable : {{commande}}",
                        ParametreDeRefus.texte("commande", String.valueOf(commande.codeQuestionnaire()))));
        version.exigerDestination(Destination.USAGER);

        ReponseQuestionnaire reponse = ReponseQuestionnaire.soumettre(version,
                new ReponseQuestionnaire.Soumission(
                        commande.usager(),
                        episode.etablissement(),
                        maintenant,
                        contexte.identifiantUtilisateur(),
                        modeSelonLeRole(contexte),
                        commande.reponses()));

        depotQuestionnaires.enregistrerReponse(reponse);
        ouvrirLesSuites(contexte, version, commande, episode, reponse, maintenant);
        return reponse.identifiant();
    }

    /**
     * Ouvre les tâches que les réponses appellent.
     *
     * <p>Sans cela, une réponse alarmante attendait qu'un intervenant ouvre le dossier et la lise :
     * le questionnaire devenait un formulaire d'archive. C'est ce que la section 10.3 nomme
     * « adapter le parcours selon les réponses ».
     *
     * <p>Deux précautions :
     *
     * <ul>
     *   <li>la tâche est <strong>dédoublonnée sur la réponse</strong> qui l'a produite. Une réponse
     *       corrigée deux fois de suite ne doit pas empiler trois fois la même consigne dans la file
     *       de l'intervenante — c'est ainsi qu'une file devient illisible, puis ignorée ;</li>
     *   <li>l'échec d'une suite <strong>n'annule pas la réponse</strong>, déjà enregistrée. Perdre
     *       la réponse d'un usager parce qu'une tâche n'a pas pu être ouverte serait le pire des
     *       deux maux : la donnée clinique disparaîtrait, et il faudrait redemander à l'usager.
     *       Le manquement est journalisé, la réponse demeure.
     *   </li>
     * </ul>
     */
    private void ouvrirLesSuites(ContexteAutorisation contexte, VersionQuestionnaire version,
                                 Commande commande, EpisodeSuivi episode,
                                 ReponseQuestionnaire reponse, Instant maintenant) {
        List<RegleReponse> declenchees = version.reglesDeclencheesPar(commande.reponses());
        if (declenchees.isEmpty()) {
            return;
        }

        for (RegleReponse regle : declenchees) {
            UUID fait = UUID.nameUUIDFromBytes(
                    (reponse.identifiant() + ":" + regle.code()).getBytes(StandardCharsets.UTF_8));
            if (depotTaches.ouverteFor(contexte, fait).isPresent()) {
                continue;
            }
            IdentifiantEquipe equipe = episode.equipeResponsable().orElse(null);
            depotTaches.enregistrer(Tache.ouvrir(new Tache.Ouverture(
                    commande.usager(),
                    episode.etablissement(),
                    regle.consigne(),
                    maintenant.plus(regle.delai()),
                    equipe == null ? porteurDeSecours(episode) : null,
                    equipe,
                    OrigineTache.QUESTIONNAIRE,
                    fait,
                    contexte.identifiantUtilisateur()),
                    cycles.enVigueur(episode.etablissement(), CycleDeVieDesTaches.OBJET), maintenant));
        }
    }

    /**
     * À qui revient la tâche quand l'épisode n'a pas d'équipe responsable.
     *
     * <p>Une tâche sans porteur n'existe pas — c'est la règle du modèle, et elle est juste : une
     * tâche que personne ne porte n'est pas faite. Mais l'auteur de la réponse ne convient pas
     * comme repli : c'est l'usager lui-même, et lui adresser une consigne clinique le rendrait
     * responsable de son propre rappel.
     *
     * <p>Le repli est donc la personne qui a <strong>inscrit l'usager</strong> : elle connaît le
     * dossier, elle est identifiée, et elle peut réassigner. Une équipe responsable reste
     * préférable, et c'est elle qui prend dès qu'elle existe.
     */
    private String porteurDeSecours(EpisodeSuivi episode) {
        return episode.transitions().stream().findFirst().map(TransitionSuivi::auteur)
                .filter(auteur -> auteur != null && !auteur.isBlank())
                .orElseThrow(() -> new RegleMetierViolee("refus.application.espaceusager.aucun-porteur-possible-suite-questionnaire-episode-ni",
                        "Aucun porteur possible pour la suite de ce questionnaire : l'épisode n'a "
                                + "ni équipe responsable, ni auteur d'inscription."));
    }

    private ModeCollecte modeSelonLeRole(ContexteAutorisation contexte) {
        if (contexte.possede(Role.ROLE_TS_USAGER)) {
            return ModeCollecte.SAISIE_USAGER;
        }
        if (contexte.possede(Role.ROLE_TS_PROCHE)) {
            return ModeCollecte.SAISIE_PROCHE;
        }
        if (contexte.possede(Role.ROLE_TS_MILIEU_VIE)) {
            return ModeCollecte.SAISIE_MILIEU_VIE;
        }
        return ModeCollecte.SAISIE_INTERVENANT;
    }
}
