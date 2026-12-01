package ca.vinaitsolution.telesoin.application.dossier;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesuresAttendues;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.DepotProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.ProtocoleDuSuivi;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Dossier de télésuivi d'un usager : l'épisode en cours, les tendances par paramètre avec le seuil
 * applicable, l'adhésion aux mesures attendues et les alertes récentes.
 *
 * <p>L'<strong>adhésion</strong> est l'apport propre de cet écran. Elle n'est pas un pourcentage de
 * mesures reçues : c'est le rapport des occurrences attendues à ce qu'elles sont devenues, décomposé
 * par cause. Une mesure non prise et une mesure prise mais non transmise se ressemblent dans un flux
 * brut ; elles appellent pourtant deux interventions opposées — rappeler l'usager, ou vérifier sa
 * passerelle (questions 7 et 12 de l'avis).
 *
 * <p><strong>Portée</strong> (FONC-T01). À portée d'équipe, le dossier ne s'ouvre que si l'équipe
 * responsable de l'épisode ouvert est une équipe active de la personne : la cohorte ne le montre
 * pas, son adresse ne doit pas l'ouvrir davantage.
 */
public class ConsulterDossierUsager {

    private static final int MESURES_MAXIMUM = 200;
    private static final int OCCURRENCES_MAXIMUM = 200;
    private static final int ALERTES_MAXIMUM = 25;

    private final DepotEpisodesSuivi depotEpisodes;
    private final DepotMesures depotMesures;
    private final DepotMesuresAttendues depotMesuresAttendues;
    private final DepotAlertes depotAlertes;
    private final DepotProtocoles depotProtocoles;
    private final PorteeDesEquipes portee;
    private final Clock horloge;

    /** Les dépôts lus par le dossier — regroupés pour que le constructeur reste lisible. */
    public record Lectures(DepotMesures mesures, DepotMesuresAttendues attendues, DepotAlertes alertes,
                           DepotProtocoles protocoles) {
    }

    public ConsulterDossierUsager(DepotEpisodesSuivi depotEpisodes, Lectures lectures,
                                  PorteeDesEquipes portee, Clock horloge) {
        this.depotEpisodes = depotEpisodes;
        this.depotMesures = lectures.mesures();
        this.depotMesuresAttendues = lectures.attendues();
        this.depotAlertes = lectures.alertes();
        this.depotProtocoles = lectures.protocoles();
        this.portee = portee;
        this.horloge = horloge;
    }

    public record Point(Instant priseA, Instant recueA, BigDecimal valeur, String modeCollecte,
                        boolean transmiseEnDiffere) {
    }

    public record Serie(Parametre parametre, String libelle, String unite, String seuilApplicable,
                        List<Point> points) {
    }

    /** Décomposition des occurrences attendues par devenir. */
    public record Adherence(int attendues, int satisfaites, int prisesNonTransmises, int nonPrises,
                            int annulees, int tauxTransmissionPourcent) {
    }

    public record AlerteResumee(String identifiant, String niveau, String etat, String motif,
                                Instant genereeA) {
    }

    public record Dossier(String usager, String etablissement, String codeProtocole, String etatSuivi,
                          Instant activeA, long joursDeSuivi, int versionSeuils, Adherence adherence,
                          List<Serie> series, List<AlerteResumee> alertes) {
    }

    @Journalise(ActeJournalise.CONSULTER_DOSSIER)
    public Dossier executer(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("dossier-sante.dossier.consulter",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);

        EpisodeSuivi episode = depotEpisodes.episodeOuvertDe(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.dossier.aucun-episode-suivi-ouvert-usager-votre-etablissement",
                        "Aucun épisode de suivi ouvert pour cet usager dans votre établissement."));
        contexte.exigerMemeEtablissement(episode.etablissement());
        portee.exiger(contexte, "dossier-sante.dossier.consulter", episode.equipeResponsable());

        Instant maintenant = horloge.instant();
        Optional<JeuDeSeuils> seuils = depotProtocoles.seuilsEnVigueur(usager, maintenant);
        List<Mesure> mesures = depotMesures.dernieresMesures(contexte, usager, MESURES_MAXIMUM);
        List<MesureAttendue> occurrences =
                depotMesuresAttendues.recentesDe(contexte, usager, OCCURRENCES_MAXIMUM);

        return new Dossier(
                usager.toString(),
                episode.etablissement().code(),
                episode.protocole().map(ProtocoleDuSuivi::code).orElse(null),
                episode.etat().libelle(),
                episode.activeA(),
                episode.dureeEffective(maintenant).toDays(),
                seuils.map(JeuDeSeuils::numeroVersion).orElse(0),
                calculerAdherence(occurrences),
                construireSeries(mesures, seuils),
                resumerAlertes(contexte, usager));
    }

    private Adherence calculerAdherence(List<MesureAttendue> occurrences) {
        Map<StatutMesureAttendue, Long> parStatut = occurrences.stream()
                .collect(java.util.stream.Collectors.groupingBy(MesureAttendue::statut,
                        java.util.stream.Collectors.counting()));

        int satisfaites = compter(parStatut, StatutMesureAttendue.SATISFAITE);
        int prisesNonTransmises = compter(parStatut, StatutMesureAttendue.PRISE_NON_TRANSMISE);
        int nonPrises = compter(parStatut, StatutMesureAttendue.NON_PRISE);
        int annulees = compter(parStatut, StatutMesureAttendue.ANNULEE);

        // Les occurrences encore planifiées et les occurrences annulées ne pèsent pas au dénominateur :
        // une échéance à venir n'est pas un manquement, une occurrence annulée non plus.
        int echues = satisfaites + prisesNonTransmises + nonPrises;
        int taux = echues == 0
                ? 100
                : BigDecimal.valueOf(satisfaites + prisesNonTransmises)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(echues), 0, RoundingMode.HALF_UP)
                        .intValue();

        return new Adherence(echues, satisfaites, prisesNonTransmises, nonPrises, annulees, taux);
    }

    private int compter(Map<StatutMesureAttendue, Long> parStatut, StatutMesureAttendue statut) {
        return parStatut.getOrDefault(statut, 0L).intValue();
    }

    private List<Serie> construireSeries(List<Mesure> mesures, Optional<JeuDeSeuils> seuils) {
        List<Serie> series = new ArrayList<>();

        mesures.stream()
                .collect(java.util.stream.Collectors.groupingBy(Mesure::parametre))
                .forEach((parametre, duParametre) -> series.add(new Serie(
                        parametre,
                        parametre.libelle(),
                        parametre.uniteCanonique().symbole(),
                        seuils.flatMap(jeu -> jeu.pour(parametre))
                                .map(seuil -> seuil.description())
                                .orElse(null),
                        duParametre.stream()
                                .sorted(Comparator.comparing(Mesure::priseA))
                                .map(this::versPoint)
                                .toList())));

        series.sort(Comparator.comparing(serie -> serie.parametre().ordinal()));
        return List.copyOf(series);
    }

    private Point versPoint(Mesure mesure) {
        return new Point(mesure.priseA(), mesure.recueA(), mesure.valeur(),
                mesure.modeCollecte().libelle(), mesure.estTransmiseEnDiffere());
    }

    private List<AlerteResumee> resumerAlertes(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return depotAlertes.parUsager(contexte, usager, ALERTES_MAXIMUM).stream()
                .sorted(Comparator.comparing(Alerte::genereeA).reversed())
                .map(alerte -> new AlerteResumee(
                        alerte.identifiant().toString(),
                        alerte.niveau().name(),
                        alerte.etat().name(),
                        alerte.motif(),
                        alerte.genereeA()))
                .toList();
    }
}
