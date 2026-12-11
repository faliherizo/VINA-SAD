package ca.vinaitsolution.telesoin.application.tableaubord;

import ca.vinaitsolution.telesoin.application.alerte.DelaisDePriseEnCharge;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * File de travail du tableau de bord populationnel : les alertes ouvertes de l'établissement,
 * triées par priorité puis par ancienneté, avec l'indication de celles dont le délai de prise en
 * charge est dépassé.
 *
 * <p>Le tri n'est pas cosmétique : c'est la priorisation clinique demandée à la section 10.1 de
 * l'avis. Une alerte critique de dix minutes passe avant une alerte de vigilance de deux jours.
 *
 * <p><strong>Portée</strong> (FONC-T01). Qui ne tient la consultation que d'un rôle limité à
 * l'équipe ne voit que les alertes de ses équipes actives, et les indicateurs ne comptent qu'elles :
 * des compteurs sur tout l'établissement annonceraient des urgences qu'il ne peut pas ouvrir.
 */
public class ConsulterFileAlertes {

    private static final String CONSULTER = "telesurveillance.alertes.consulter";

    private final DepotAlertes depotAlertes;
    private final DepotEpisodesSuivi depotEpisodes;
    private final PorteeDesEquipes portee;
    private final DelaisDePriseEnCharge delais;
    private final Clock horloge;

    /** Avec les délais de prise en charge livrés, pour un établissement qui ne les a pas réglés. */
    public ConsulterFileAlertes(DepotAlertes depotAlertes, DepotEpisodesSuivi depotEpisodes,
                                PorteeDesEquipes portee, Clock horloge) {
        this(depotAlertes, depotEpisodes, portee, DelaisDePriseEnCharge.parDefaut(), horloge);
    }

    /** @param delais délais de prise en charge par niveau, paramètres de l'établissement (ADR-0108) */
    public ConsulterFileAlertes(DepotAlertes depotAlertes, DepotEpisodesSuivi depotEpisodes,
                                PorteeDesEquipes portee, DelaisDePriseEnCharge delais, Clock horloge) {
        this.depotAlertes = depotAlertes;
        this.depotEpisodes = depotEpisodes;
        this.portee = portee;
        this.delais = delais;
        this.horloge = horloge;
    }

    /** Projection destinée à l'affichage — le domaine ne franchit jamais la frontière de l'API. */
    public record LigneFile(
            String identifiant,
            String usager,
            NiveauAlerte niveau,
            EtatAlerte etat,
            Parametre parametre,
            BigDecimal valeurDeclenchante,
            String seuilApplique,
            String motif,
            Instant genereeA,
            long minutesEcoulees,
            boolean escaladeRequise) {
    }

    /**
     * Indicateurs portant sur la file ENTIÈRE, calculés en base.
     *
     * <p>Depuis que la file est paginée, les compter en mémoire reviendrait à ne compter que la page
     * affichée : l'interface annoncerait « 2 urgentes » là où il y en a quarante.
     */
    public record Indicateurs(long total, long prioritaires, long nonConsultees,
                              long anciennetePlusVieilleMinutes) {
    }

    public record FileAlertes(Page<LigneFile> page, Indicateurs indicateurs) {
    }

    @Journalise(ActeJournalise.CONSULTER_FILE_ALERTES)
    public FileAlertes executer(ContexteAutorisation contexte,
                                java.util.Set<NiveauAlerte> niveaux, Pagination pagination) {
        contexte.exigerPermission("telesurveillance.alertes.consulter",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        Instant maintenant = horloge.instant();
        PorteeDeLecture visible = portee.de(contexte, CONSULTER);

        // Le tri par priorité puis ancienneté est appliqué en base : trier la page en mémoire
        // n'ordonnerait que les vingt-cinq lignes déjà sélectionnées, ce qui n'a aucun sens.
        Page<Alerte> alertes = depotAlertes.fileOuverte(contexte, niveaux, visible, pagination);
        // US-613 : le délai de chaque alerte est celui du territoire de son usager, lu une fois pour la page.
        Map<IdentifiantUsager, Map<NiveauAlerte, Duration>> delaisParUsager = delais.parUsager(contexte,
                alertes.elements().stream().map(Alerte::usager).collect(Collectors.toSet()));
        Page<LigneFile> page = alertes.transformer(alerte -> versLigne(alerte, maintenant,
                delaisParUsager.get(alerte.usager())));

        var compteurs = depotAlertes.compteurs(contexte, visible);
        long anciennete = compteurs.plusAnciennementGenereeA() == null
                ? 0
                : java.time.Duration.between(compteurs.plusAnciennementGenereeA(), maintenant).toMinutes();

        return new FileAlertes(page, new Indicateurs(compteurs.ouvertes(), compteurs.prioritaires(),
                compteurs.nonConsultees(), anciennete));
    }

    /**
     * Alertes d'un usager, pour son dossier. À portée d'équipe, l'usager doit relever d'une équipe
     * de la personne par son épisode ouvert, comme pour la lecture du dossier : l'adresse saisie à la
     * main n'ouvre pas ce que la cohorte a caché.
     */
    @Journalise(ActeJournalise.CONSULTER_FILE_ALERTES)
    public List<LigneFile> parUsager(ContexteAutorisation contexte, IdentifiantUsager usager, int limite) {
        contexte.exigerPermission("telesurveillance.alertes.consulter",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        if (contexte.estLimiteeALEquipe(CONSULTER)) {
            portee.exiger(contexte, CONSULTER, depotEpisodes.episodeOuvertDe(contexte, usager)
                    .flatMap(EpisodeSuivi::equipeResponsable));
        }
        Instant maintenant = horloge.instant();
        Map<NiveauAlerte, Duration> delaisDeLUsager = delais.parUsager(contexte, Set.of(usager)).get(usager);

        return depotAlertes.parUsager(contexte, usager, limite).stream()
                .sorted(Comparator.comparing(Alerte::genereeA).reversed())
                .map(alerte -> versLigne(alerte, maintenant, delaisDeLUsager))
                .toList();
    }

    private LigneFile versLigne(Alerte alerte, Instant maintenant, Map<NiveauAlerte, Duration> delaisParNiveau) {
        return new LigneFile(
                alerte.identifiant().toString(),
                alerte.usager().toString(),
                alerte.niveau(),
                alerte.etat(),
                alerte.parametre(),
                alerte.valeurDeclenchante(),
                alerte.seuilApplique().map(seuil -> seuil.description()).orElse(null),
                alerte.motif(),
                alerte.genereeA(),
                java.time.Duration.between(alerte.genereeA(), maintenant).toMinutes(),
                alerte.exigeEscalade(maintenant, delaisParNiveau.get(alerte.niveau())));
    }
}
