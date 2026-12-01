package ca.vinaitsolution.telesoin.application.protocole;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesuresAttendues;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.DepotProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Inscription d'un usager à un suivi : ouverture de l'épisode, fixation de ses seuils personnalisés
 * et <strong>génération des occurrences de mesure attendues</strong> sur un horizon glissant.
 *
 * <p>Ce dernier point est ce qui différencie la plateforme d'un simple collecteur : dès l'inscription,
 * le système sait ce qu'il doit recevoir et quand. Sans cela, l'absence d'une mesure est invisible.
 */
public class InscrireUsagerAuSuivi {

    private static final int HORIZON_JOURS = 14;

    private final DepotEpisodesSuivi depotEpisodes;
    private final DepotMesuresAttendues depotMesuresAttendues;
    private final DepotProtocoles depotProtocoles;
    private final Clock horloge;

    public InscrireUsagerAuSuivi(DepotEpisodesSuivi depotEpisodes,
                                 DepotMesuresAttendues depotMesuresAttendues,
                                 DepotProtocoles depotProtocoles, Clock horloge) {
        this.depotEpisodes = depotEpisodes;
        this.depotMesuresAttendues = depotMesuresAttendues;
        this.depotProtocoles = depotProtocoles;
        this.horloge = horloge;
    }

    /**
     * @param frequences fréquence de mesure par paramètre, telle que configurée dans le protocole
     * @param tolerance  largeur de la fenêtre autour de chaque échéance
     */
    public record Commande(
            IdentifiantUsager usager,
            String codeProtocole,
            int numeroVersionProtocole,
            IdentifiantEquipe equipeResponsable,
            Map<Parametre, Seuil> seuilsPersonnalises,
            Map<Parametre, Duration> frequences,
            Duration tolerance) {
    }

    @Journalise(ActeJournalise.INSCRIRE_USAGER)
    public UUID executer(ContexteAutorisation contexte, Commande commande) {
        contexte.exigerPermission("telesurveillance.suivis.inscrire", Role.ROLE_TS_INSCRIPTION);

        depotEpisodes.episodeOuvert(commande.usager()).ifPresent(existant -> {
            throw new RegleMetierViolee(
                    "refus.application.suivi.usager-deja-episode-suivi-ouvert-deux-protocoles", "Cet usager a déjà un épisode de suivi ouvert : deux protocoles concurrents "
                            + "produiraient des occurrences attendues contradictoires.");
        });

        Instant maintenant = horloge.instant();

        OuvertureEpisode ouverture = new OuvertureEpisode(commande.usager(), contexte.etablissement(),
                commande.codeProtocole(), commande.numeroVersionProtocole(), commande.equipeResponsable());
        EpisodeSuivi episode = EpisodeSuivi.activer(ouverture, maintenant,
                contexte.identifiantUtilisateur());
        depotEpisodes.enregistrer(episode);

        depotProtocoles.enregistrerSeuils(JeuDeSeuils.initial(commande.usager(), maintenant,
                contexte.identifiantUtilisateur(), commande.seuilsPersonnalises()));

        depotMesuresAttendues.enregistrerToutes(
                planifier(commande, contexte, maintenant));

        return episode.identifiant();
    }

    /** Occurrences attendues sur l'horizon glissant, une par échéance et par paramètre. */
    private List<MesureAttendue> planifier(Commande commande, ContexteAutorisation contexte,
                                           Instant depuis) {
        List<MesureAttendue> occurrences = new ArrayList<>();
        Instant fin = depuis.plus(Duration.ofDays(HORIZON_JOURS));

        commande.frequences().forEach((parametre, frequence) -> {
            if (frequence == null || frequence.isZero() || frequence.isNegative()) {
                throw new RegleMetierViolee("refus.application.protocole.frequence-mesure-doit-etre-positive",
                        "La fréquence de mesure de {{parametre}} doit être positive.",
                        ParametreDeRefus.texte("parametre", String.valueOf(parametre.libelle())));
            }
            for (Instant echeance = depuis.plus(frequence);
                 !echeance.isAfter(fin);
                 echeance = echeance.plus(frequence)) {
                occurrences.add(MesureAttendue.planifier(new PlanificationMesure(
                        commande.usager(), contexte.etablissement(), parametre, echeance,
                        commande.tolerance(), commande.numeroVersionProtocole())));
            }
        });
        return List.copyOf(occurrences);
    }
}
