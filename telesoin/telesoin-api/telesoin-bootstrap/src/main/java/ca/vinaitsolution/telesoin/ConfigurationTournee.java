package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.planification.ConsulterLAgenda;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.servicerendu.CommandeConstat;
import ca.vinaitsolution.telesoin.application.servicerendu.ConfirmerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.CorrigerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.application.tournee.ConfirmationsDeTerrain;
import ca.vinaitsolution.telesoin.application.tournee.NotesDeTerrain;
import ca.vinaitsolution.telesoin.application.tournee.ReconcilierLesSaisies;
import ca.vinaitsolution.telesoin.application.tournee.ReglesDeLaTourneeDeLEtablissement;
import ca.vinaitsolution.telesoin.application.tournee.SynchroniserLesSaisies;
import ca.vinaitsolution.telesoin.application.tournee.TelechargerLaTournee;
import ca.vinaitsolution.telesoin.application.tournee.UniteDeTravail;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencesPrevues;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tournee.DepotConflitsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DepotOperationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.ReconciliationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.usager.DepotConsignesDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Application mobile de l'intervenant : paquet de tournée et synchronisation des saisies faites hors ligne
 * (critères 6.4, 6.8 et 6.9 du Devis, ADR-0050). Chaque saisie est rejouée par le cas d'utilisation de son
 * module — confirmation des services rendus, notes d'intervention, tâches — et inscrite au journal des
 * opérations dans la même transaction. Le calendrier et les règles sont ceux de l'établissement.
 */
@Configuration
public class ConfigurationTournee {

    /** Échéance d'une tâche de réconciliation : le lendemain de la synchronisation. */
    static final Duration ECHEANCE_DE_RECONCILIATION = Duration.ofDays(1);

    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public TelechargerLaTournee telechargerLaTournee(ConsulterLAgenda agenda, DepotUsagers usagers,
                                                     DepotFichesUsager fiches, DepotConsignesDeSecurite consignes,
                                                     DepotPlansDIntervention plans,
                                                     ConsulterLesReferentiels referentiels,
                                                     OccurrencesDeTerrain occurrencesDeTerrain,
                                                     DocumenterUneIntervention documenter,
                                                     ParametresDEtablissement parametres, DepotRoutes routes) {
        return new TelechargerLaTournee(new TelechargerLaTournee.Lectures(AdaptateursDeLaTournee.visites(agenda),
                AdaptateursDeLaTournee.dossiers(new AdaptateursDeLaTournee.Registres(usagers, fiches, consignes, plans),
                        referentiels, parametres), occurrencesDeTerrain,
                AdaptateursDeLaTournee.listes(referentiels, documenter), AdaptateursDeLaTournee.itineraire(routes)),
                parametres, ReglesDeLaTourneeDeLEtablissement.selon(parametres));
    }

    @Bean
    public OccurrencesDeTerrain occurrencesDeTerrain(OccurrencesPrevues prevues, DepotServicesRendus services) {
        return AdaptateursDeLaTournee.occurrences(prevues, services);
    }

    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public SynchroniserLesSaisies synchroniserLesSaisies(OccurrencesDeTerrain occurrences,
                                                         ConfirmerLesServicesRendus confirmer,
                                                         DocumenterUneIntervention documenter, GererLesTaches taches,
                                                         OccurrencesPrevues prevues, DepotOperationsDeTerrain journal,
                                                         TransactionTemplate transactions,
                                                         ParametresDEtablissement parametres) {
        return new SynchroniserLesSaisies(new SynchroniserLesSaisies.Rejeu(occurrences, confirmations(confirmer),
                notes(documenter), reconciliations(prevues, taches, parametres)), journal,
                new SynchroniserLesSaisies.Moyens(unite(transactions), parametres, UUID::randomUUID));
    }

    /**
     * La réconciliation d'une saisie en conflit (ADR-0084) : rejouée par les services rendus ou les notes avec les
     * droits de la personne qui décide, la décision consignée et la tâche achevée dans la même transaction.
     */
    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public ReconcilierLesSaisies reconcilierLesSaisies(DepotConflitsDeTerrain conflits,
                                                       OccurrencesDeTerrain occurrences,
                                                       ConfirmerLesServicesRendus confirmer,
                                                       CorrigerLesServicesRendus corriger,
                                                       DocumenterUneIntervention documenter, GererLesTaches taches,
                                                       ConsulterLesReferentiels referentiels,
                                                       TransactionTemplate transactions,
                                                       ParametresDEtablissement parametres) {
        return new ReconcilierLesSaisies(new ReconcilierLesSaisies.Ports(conflits, occurrences,
                AdaptateursDeLaReconciliation.services(confirmer, corriger, referentiels), notes(documenter),
                AdaptateursDeLaReconciliation.taches(taches)),
                new ReconcilierLesSaisies.Moyens(unite(transactions), parametres));
    }

    /** La confirmation par l'intervenant assigné; service, lieu et tâches sont ceux du planifié. */
    static ConfirmationsDeTerrain confirmations(ConfirmerLesServicesRendus confirmer) {
        return (contexte, occurrence, saisie) -> confirmer.confirmer(contexte, occurrence.toString(),
                new CommandeConstat(ModeDeConfirmation.PAR_L_INTERVENANT, null, saisie.statut(), null, saisie.debut(),
                        saisie.fin(), saisie.dureeMinutes(), null, List.of(), saisie.motif(), saisie.precision()));
    }

    /** La note d'intervention, datée de la visite. */
    static NotesDeTerrain notes(DocumenterUneIntervention documenter) {
        return (contexte, usager, saisie) -> documenter.consigner(contexte, new DocumenterUneIntervention.CommandeNote(
                usager, saisie.type(), saisie.resume(), saisie.dureeMinutes(), null, saisie.realiseeA()));
    }

    /** La tâche de réconciliation, confiée à l'équipe qui a planifié la visite. */
    static ReconciliationsDeTerrain reconciliations(OccurrencesPrevues prevues, GererLesTaches taches,
                                                    ParametresDEtablissement calendrier) {
        return (contexte, occurrence, libelle, identifiantClient) -> {
            OccurrencePrevue prevue = AdaptateursDeLaTournee.assignee(prevues, contexte, occurrence);
            return UUID.fromString(taches.ouvrirPourLEquipe(contexte, new GererLesTaches.CommandeDEquipe(
                    prevue.usager().orElseThrow(() -> new RegleMetierViolee("Une visite sans usager n'a rien à "
                            + "réconcilier.")), prevue.equipe(), libelle,
                    calendrier.horlogeDe(contexte.etablissement()).instant().plus(ECHEANCE_DE_RECONCILIATION),
                    OrigineTache.SYNCHRONISATION, identifiantClient)));
        };
    }

    /** Une transaction de la base par saisie : la saisie et son inscription au journal vont ensemble. */
    static UniteDeTravail unite(TransactionTemplate transactions) {
        return new UniteDeTravail() {
            @Override
            public <T> T executer(Supplier<T> travail) {
                return transactions.execute(statut -> travail.get());
            }
        };
    }
}
