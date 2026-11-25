package ca.vinaitsolution.telesoin.application.bdd.notification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.AnomaliesReleveesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlanificationEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.RoutesEnMemoire;
import ca.vinaitsolution.telesoin.application.notification.EmettreDesNotifications;
import ca.vinaitsolution.telesoin.application.notification.RelireLesRecus;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaPlanification;
import ca.vinaitsolution.telesoin.application.planification.FrequenceDeLaVeille;
import ca.vinaitsolution.telesoin.application.planification.VeillerSurLaPlanification;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.EtatDuRecu;
import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.PasserelleDesRecus;
import ca.vinaitsolution.telesoin.domain.notification.PolitiqueDeReprise;
import ca.vinaitsolution.telesoin.domain.notification.RecuAttendu;
import ca.vinaitsolution.telesoin.domain.notification.ReleveDuRecu;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.RaisonDeNonAffectation;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/** Étapes de la veille de l'agenda et des reçus de la passerelle mobile (critères 6.5 et 6.7, US-461, ADR-0109). */
public class EtapesDeLaVeilleEtDesRecus {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    /* Lundi 23 novembre 2026, 10 h à Rimouski. */
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate AUJOURD_HUI = LocalDate.of(2026, 11, 23);

    private final IdentifiantEquipe sad = new IdentifiantEquipe(UUID.randomUUID());
    private final PlanificationEnMemoire.Interventions interventions = new PlanificationEnMemoire.Interventions();
    private final RoutesEnMemoire.Plans routes = new RoutesEnMemoire.Plans();
    private final AnomaliesReleveesEnMemoire relevees = new AnomaliesReleveesEnMemoire();
    private final NotificationsEnMemoire.Boite boite = new NotificationsEnMemoire.Boite();
    private final NotificationsEnMemoire.Jetons jetons = new NotificationsEnMemoire.Jetons();
    private final AtomicLong compteur = new AtomicLong();
    private VeillerSurLaPlanification veille;
    private OccurrenceDIntervention derniere;
    private Instant accepteLe;
    private Instant maintenant = MAINTENANT;
    private FrequenceDeLaVeille frequence = FrequenceDeLaVeille.QUINZE_MINUTES;

    @Etantdonné("l'équipe SAD où {string} planifie et {string} intervient, avec une veille de {int} jours")
    public void equipe(String responsable, String intervenante, int horizon) {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerPointDeService(new PointDeService("UNITE-1", ICI, "RIMOUSKI", "CLSC de Rimouski",
                "165, rue des Gouverneurs, Rimouski"));
        organisation.enregistrerEquipe(Equipe.constituer(sad, ICI, "UNITE-1", "Équipe SAD",
                Set.of(responsable, intervenante)));
        SourcesDeLaPlanification sources = new SourcesDeLaPlanification(interventions, null, organisation, null,
                etablissement -> Clock.fixed(maintenant, TORONTO), UUID::randomUUID,
                new SourcesDeLaPlanification.Controles(null, (contexte, membre, permission) ->
                        membre.equals(responsable), null, null), null);
        DepotEtablissements etablissements = new DepotEtablissements() {
            @Override
            public List<Etablissement> tous() {
                return List.of(Etablissement.inscrire(ICI, "CISSS", "exploitation", MAINTENANT));
            }

            @Override
            public Optional<Etablissement> parIdentifiant(IdentifiantEtablissement identifiant) {
                return tous().stream().filter(un -> un.identifiant().equals(identifiant)).findFirst();
            }

            @Override
            public void enregistrer(Etablissement etablissement) {
                throw new UnsupportedOperationException("registre fixe dans ces scénarios");
            }
        };
        veille = new VeillerSurLaPlanification(sources, new VeillerSurLaPlanification.Suivi(routes, relevees),
                new VeillerSurLaPlanification.Perimetre(
                etablissements, systeme -> true, etablissement -> (long) horizon,
                etablissement -> frequence),
                new EmettreDesNotifications(boite, (etablissement, sujet, canal) -> sujet.diffuseParDefaut(canal),
                        () -> new UUID(0x461, compteur.incrementAndGet())));
    }

    private void visite(LocalDate jour, int heure, List<String> intervenants) {
        Instant debut = jour.atTime(heure, 0).atZone(TORONTO).toInstant();
        derniere = new OccurrenceDIntervention(UUID.randomUUID(), UUID.randomUUID(), ICI, sad, Optional.empty(), jour,
                new Intervalle(debut, debut.plus(Duration.ofHours(1))), false, null, intervenants.stream()
                .map(intervenant -> new Participant(intervenant, "pilote", MAINTENANT, null, List.of())).toList());
        interventions.enregistrer(derniere);
    }

    @Etantdonné("une visite demain à {int} h sans intervenant")
    public void visiteLibre(int heure) {
        visite(AUJOURD_HUI.plusDays(1), heure, List.of());
    }

    @Etantdonné("une visite dans {int} jours à {int} h sans intervenant")
    public void visiteLointaine(int jours, int heure) {
        visite(AUJOURD_HUI.plusDays(jours), heure, List.of());
    }

    @Etantdonné("une visite demain à {int} h confiée à {string}")
    public void visiteConfiee(int heure, String intervenant) {
        visite(AUJOURD_HUI.plusDays(1), heure, List.of(intervenant));
    }

    @Etantdonné("le dernier plan de routes de demain n'a pas pu la placer")
    public void laisseeParLePlan() {
        routes.ajouter(new VersionDePlan(UUID.randomUUID(), ICI, sad, AUJOURD_HUI.plusDays(1), 1,
                VersionDePlan.Origine.OPTIMISATION, "inf.b", MAINTENANT, null, new PlanDeRoutes(List.of(),
                List.of(new PlanDeRoutes.NonAffectee(derniere.identifiant(), RaisonDeNonAffectation.HORS_DES_QUARTS)))));
    }

    @Quand("la visite est confiée à {string}")
    public void confier(String intervenant) {
        interventions.enregistrer(new OccurrenceDIntervention(derniere.identifiant(), derniere.intervention(), ICI,
                sad, Optional.empty(), derniere.jour(), derniere.periode(), false, null, List.of(new Participant(
                intervenant, "pilote", MAINTENANT, null, List.of()))));
    }

    @Quand("l'intervenant est retiré de la visite")
    public void retirer() {
        interventions.enregistrer(derniere);
    }

    @Etantdonné("la veille est passée")
    @Quand("la veille passe")
    public void veiller() {
        maintenant = maintenant.plus(Duration.ofMinutes(15));
        veille.veiller();
    }

    @Etantdonné("l'établissement veille toutes les heures")
    public void toutesLesHeures() {
        frequence = FrequenceDeLaVeille.UNE_HEURE;
    }

    @Quand("la veille bat {int} minutes après l'heure")
    public void battre(int minutes) {
        maintenant = MAINTENANT.plus(Duration.ofMinutes(minutes));
        veille.veiller();
    }

    private List<NotificationPoussee> pour(String destinataire) {
        return boite.tous().stream().map(EnvoiDeNotification::notification)
                .filter(notification -> notification.destinataire().equals(destinataire)).toList();
    }

    @Alors("{string} a reçu {int} notification « Une intervention reste à planifier »")
    public void recue(String destinataire, int combien) {
        assertThat(pour(destinataire)).hasSize(combien).allSatisfy(notification -> {
            assertThat(notification.titre()).isEqualTo("Une intervention reste à planifier");
            assertThat(notification.sujet()).isEqualTo(SujetDeNotification.INTERVENTION_A_PLANIFIER);
            assertThat(notification.canal()).isEqualTo(Canal.APPLICATION);
        });
    }

    @Alors("{string} n'a reçu aucune notification")
    public void aucune(String destinataire) {
        assertThat(pour(destinataire)).isEmpty();
    }

    @Etantdonné("un envoi mobile accepté il y a {int} minutes pour l'appareil {string}")
    public void accepte(int minutes, String jeton) {
        accepteLe = MAINTENANT.minus(Duration.ofMinutes(minutes));
        jetons.enregistrer(new JetonDAppareil(ICI, "inf.a", jeton, JetonDAppareil.Plateforme.IOS, accepteLe));
        NotificationPoussee notification = new NotificationPoussee(UUID.randomUUID(), ICI, "inf.a",
                SujetDeNotification.TOURNEE_MODIFIEE, Canal.MOBILE, "TOURNEE_MODIFIEE:avis:inf.a", accepteLe);
        EnvoiDeNotification envoi = EnvoiDeNotification.deposer(notification);
        boite.deposer(List.of(envoi));
        boite.consigner(envoi.consigner(new ResultatDeLivraison.Livree("1 accepté", List.of(
                new RecuAttendu("ticket-1", jeton))), accepteLe, PolitiqueDeReprise.PAR_DEFAUT));
    }

    private void relire(Instant quand, PasserelleDesRecus passerelle) {
        new RelireLesRecus(boite, passerelle, jetons, Clock.fixed(quand, ZoneOffset.UTC)).relire(100);
    }

    @Quand("la passerelle rend le reçu {string}")
    public void recuRendu(String etat) {
        EtatDuRecu rendu = "remis".equals(etat) ? new EtatDuRecu.Remis() : new EtatDuRecu.Refuse(etat);
        relire(MAINTENANT, tickets -> Optional.of(Map.of("ticket-1", rendu)));
    }

    @Quand("la passerelle ne rend pas le reçu")
    public void recuAbsent() {
        relire(MAINTENANT, tickets -> Optional.of(Map.of()));
    }

    @Quand("un jour a passé et la passerelle ne rend toujours pas le reçu")
    public void unJourPlusTard() {
        relire(accepteLe.plus(Duration.ofHours(24)), tickets -> Optional.of(Map.of()));
    }

    @Quand("la passerelle est injoignable")
    public void injoignable() {
        relire(MAINTENANT, tickets -> Optional.empty());
    }

    @Alors("le journal des livraisons consigne {string}")
    public void consigne(String issue) {
        assertThat(boite.releves).extracting(ReleveDuRecu::issue).containsExactly(ReleveDuRecu.Issue.valueOf(issue));
    }

    @Alors("le journal des livraisons ne consigne rien")
    public void rien() {
        assertThat(boite.releves).isEmpty();
    }

    @Alors("le reçu reste à relire")
    public void resteARelire() {
        assertThat(boite.aRelire(MAINTENANT, 10)).singleElement()
                .satisfies(recu -> assertThat(recu.ticket()).isEqualTo("ticket-1"));
    }

    @Alors("l'appareil {string} est toujours enregistré")
    public void toujours(String jeton) {
        assertThat(jetons.deLUtilisateur(ICI, "inf.a")).extracting(JetonDAppareil::jeton).contains(jeton);
    }

    @Alors("l'appareil {string} n'est plus enregistré")
    public void plusEnregistre(String jeton) {
        assertThat(jetons.deLUtilisateur(ICI, "inf.a")).extracting(JetonDAppareil::jeton).doesNotContain(jeton);
    }
}
