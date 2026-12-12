package ca.vinaitsolution.telesoin.application.protocole;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.BrouillonProtocole;
import ca.vinaitsolution.telesoin.domain.protocole.DepotProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.DepotRedactionProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.SimulationRegles;
import ca.vinaitsolution.telesoin.domain.suivi.CritereCohorte;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Rejoue le brouillon d'un protocole sur l'historique réel, avant publication (AD-16).
 *
 * <p>Répond à la question qu'un pilote clinique se pose avant d'abaisser un seuil : « combien
 * d'alertes cela aurait-il produit ? ». Sans cet outil, il l'apprend le lendemain, quand son équipe
 * en reçoit quarante. La fatigue d'alerte est le premier facteur d'échec d'un projet de
 * télésurveillance, et l'avis demande explicitement de pouvoir distinguer une alerte pertinente d'un
 * faux positif — encore faut-il pouvoir calibrer avant.
 *
 * <p>La simulation <strong>n'écrit rien</strong> : aucune alerte n'est générée, aucune donnée
 * modifiée.
 */
public class SimulerProtocole {

    private static final int USAGERS_MAXIMUM = 100;
    private static final String LIRE_LES_ALERTES = "telesurveillance.alertes.consulter";
    private static final Duration FENETRE_PAR_DEFAUT = Duration.ofDays(30);

    private final DepotRedactionProtocoles depotRedaction;
    private final DepotEpisodesSuivi depotEpisodes;
    private final DepotMesures depotMesures;
    private final DepotProtocoles depotProtocoles;
    private final Clock horloge;

    public SimulerProtocole(DepotRedactionProtocoles depotRedaction, DepotEpisodesSuivi depotEpisodes,
                            DepotMesures depotMesures, DepotProtocoles depotProtocoles, Clock horloge) {
        this.depotRedaction = depotRedaction;
        this.depotEpisodes = depotEpisodes;
        this.depotMesures = depotMesures;
        this.depotProtocoles = depotProtocoles;
        this.horloge = horloge;
    }

    public record LigneNiveau(NiveauAlerte niveau, int declenchements) {
    }

    public record LigneRegle(String codeRegle, int declenchements) {
    }

    public record Apercu(String codeProtocole, long joursSimules, int usagersExamines,
                         int usagersConcernes, int mesuresExaminees, int declenchements,
                         List<LigneNiveau> parNiveau, List<LigneRegle> parRegle,
                         List<String> echantillon, String avertissement) {
    }

    public Apercu executer(ContexteAutorisation contexte, String code, Duration fenetre) {
        contexte.exigerPermission("telesurveillance.protocoles.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        BrouillonProtocole brouillon = depotRedaction.brouillon(contexte, code)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.protocole.protocole-introuvable",
                        "Protocole introuvable : {{code}}",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
        contexte.exigerMemeEtablissement(brouillon.etablissement());

        Duration periode = fenetre == null ? FENETRE_PAR_DEFAUT : fenetre;
        Instant fin = horloge.instant();
        Instant debut = fin.minus(periode);

        List<SimulationRegles.HistoriqueUsager> historiques =
                rassemblerLesHistoriques(contexte, code, debut, fin);

        SimulationRegles.Resultat resultat =
                SimulationRegles.simuler(brouillon.regles(), historiques);

        return new Apercu(
                code,
                periode.toDays(),
                historiques.size(),
                resultat.usagersConcernes(),
                resultat.mesuresExaminees(),
                resultat.declenchements(),
                versNiveaux(resultat.parNiveau()),
                versRegles(resultat.parRegle()),
                echantillon(contexte, resultat),
                avertissement(historiques.size(), resultat));
    }

    /**
     * US-635 (ADR-0240) : l'échantillon cite des valeurs mesurées et leur instant — un renseignement de santé.
     * Qui configure le protocole sans lire les alertes (l'administration de l'établissement) calibre sur les
     * décomptes seuls.
     */
    private static List<String> echantillon(ContexteAutorisation contexte, SimulationRegles.Resultat resultat) {
        if (!contexte.possedePermission(LIRE_LES_ALERTES, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE)) {
            return List.of();
        }
        return resultat.echantillon().stream().map(SimulationRegles.DeclenchementSimule::explication).toList();
    }

    /**
     * Historiques des usagers actuellement suivis par ce protocole, avec les seuils qui leur sont
     * applicables. La simulation porte donc sur des situations réelles, non sur des cas fabriqués.
     */
    private List<SimulationRegles.HistoriqueUsager> rassemblerLesHistoriques(
            ContexteAutorisation contexte, String code, Instant debut, Instant fin) {

        List<SimulationRegles.HistoriqueUsager> historiques = new ArrayList<>();

        for (EpisodeSuivi episode : depotEpisodes.cohorte(contexte,
                new CritereCohorte(null, java.util.Set.of(), code),
                // La simulation éprouve un protocole de l'établissement, sur tous ceux qu'il suit :
                // sa configuration n'est pas un geste de soin d'équipe.
                PorteeDeLecture.toutLEtablissement(),
                new Pagination(0, USAGERS_MAXIMUM)).elements()) {

            JeuDeSeuils seuils = depotProtocoles.seuilsEnVigueur(episode.usager(), fin).orElse(null);
            if (seuils == null) {
                continue;
            }
            List<Mesure> mesures = new ArrayList<>();
            for (var parametre : brouillonParametres(contexte, code)) {
                mesures.addAll(depotMesures.historique(contexte, episode.usager(), parametre,
                        debut, fin));
            }
            if (!mesures.isEmpty()) {
                historiques.add(new SimulationRegles.HistoriqueUsager(episode.usager(), mesures, seuils));
            }
        }
        return historiques;
    }

    private List<ca.vinaitsolution.telesoin.domain.protocole.Parametre> brouillonParametres(
            ContexteAutorisation contexte, String code) {
        return depotRedaction.brouillon(contexte, code)
                .map(brouillon -> brouillon.parametres().stream()
                        .map(ca.vinaitsolution.telesoin.domain.protocole.ParametreSuivi::parametre)
                        .toList())
                .orElse(List.of());
    }

    /**
     * Un avertissement plutôt qu'un chiffre nu : une simulation sur un historique trop maigre donne
     * une fausse assurance, et c'est exactement le moment où un pilote publierait un seuil trop
     * sensible.
     */
    private String avertissement(int usagers, SimulationRegles.Resultat resultat) {
        if (usagers == 0) {
            return "Aucun usager suivi par ce protocole sur la période : la simulation ne dit rien "
                    + "de ce que produirait une publication.";
        }
        if (resultat.mesuresExaminees() < 30) {
            return "Historique trop maigre (%d mesures) pour conclure : le résultat est indicatif."
                    .formatted(resultat.mesuresExaminees());
        }
        return null;
    }

    private List<LigneNiveau> versNiveaux(Map<NiveauAlerte, Integer> parNiveau) {
        return parNiveau.entrySet().stream()
                .map(entree -> new LigneNiveau(entree.getKey(), entree.getValue()))
                .sorted((gauche, droite) ->
                        Integer.compare(droite.niveau().priorite(), gauche.niveau().priorite()))
                .toList();
    }

    private List<LigneRegle> versRegles(Map<String, Integer> parRegle) {
        return parRegle.entrySet().stream()
                .map(entree -> new LigneRegle(entree.getKey(), entree.getValue()))
                .sorted((gauche, droite) ->
                        Integer.compare(droite.declenchements(), gauche.declenchements()))
                .toList();
    }
}
