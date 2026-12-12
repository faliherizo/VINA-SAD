package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.usager.ParametresAuLieu;
import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.planification.ConsulterLAgenda;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.questionnaire.RemplirUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.SaisirUnFormulaire;
import ca.vinaitsolution.telesoin.application.servicerendu.CommandeConstat;
import ca.vinaitsolution.telesoin.application.servicerendu.CommandePreuve;
import ca.vinaitsolution.telesoin.application.servicerendu.ConfirmerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.CorrigerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.application.tournee.ConfirmationsDeTerrain;
import ca.vinaitsolution.telesoin.application.tournee.ConserverLesSignaturesHorsLigne;
import ca.vinaitsolution.telesoin.application.tournee.FormulairesDeTerrain;
import ca.vinaitsolution.telesoin.application.tournee.NotesDeTerrain;
import ca.vinaitsolution.telesoin.application.tournee.PreuveDeTerrain;
import ca.vinaitsolution.telesoin.application.tournee.ReconcilierLesSaisies;
import ca.vinaitsolution.telesoin.application.tournee.RecueillirLaTraceExecutee;
import ca.vinaitsolution.telesoin.application.tournee.ReglesDeLaTourneeDeLEtablissement;
import ca.vinaitsolution.telesoin.application.tournee.SynchroniserLesSaisies;
import ca.vinaitsolution.telesoin.application.tournee.TelechargerLaTournee;
import ca.vinaitsolution.telesoin.application.tournee.UniteDeTravail;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesExecutees;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencesPrevues;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tournee.DepotAttestationsDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.DepotConflitsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DepotOperationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.ReconciliationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.usager.DepotConsignesDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Duration;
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
                                                     ParametresDEtablissement parametres, DepotRoutes routes,
                                                     FormulairesDeTerrain formulairesDeTerrain,
                                                     ParametresAuLieu lieux) {
        return new TelechargerLaTournee(new TelechargerLaTournee.Lectures(AdaptateursDeLaTournee.visites(agenda),
                AdaptateursDeLaTournee.dossiers(new AdaptateursDeLaTournee.Registres(usagers, fiches, consignes, plans),
                        referentiels, parametres), occurrencesDeTerrain,
                AdaptateursDeLaTournee.listes(referentiels, documenter), AdaptateursDeLaTournee.itineraire(routes),
                formulairesDeTerrain),
                parametres, ReglesDeLaTourneeDeLEtablissement.desLieux(lieux),
                ReglesDeLaTourneeDeLEtablissement.traceSelon(parametres));
    }

    /** Le tracé de la route exécutée, recueilli si l'établissement l'a allumé (critère 6.6, ADR-0207). */
    @Bean
    public RecueillirLaTraceExecutee recueillirLaTraceExecutee(DepotTracesExecutees traces,
                                                               ParametresDEtablissement parametres) {
        return new RecueillirLaTraceExecutee(traces, parametres, ReglesDeLaTourneeDeLEtablissement.traceSelon(parametres));
    }

    @Bean
    public OccurrencesDeTerrain occurrencesDeTerrain(OccurrencesPrevues prevues, DepotServicesRendus services,
                                                     ConfirmerLesServicesRendus confirmer) {
        return AdaptateursDeLaTournee.occurrences(prevues, services, confirmer);
    }

    /** Les formulaires emportés et versés par la tournée (critère 6.8, ADR-0118). */
    @Bean
    public FormulairesDeTerrain formulairesDeTerrain(SaisirUnFormulaire saisir, RemplirUnFormulaire remplir) {
        return new AdaptateursDesFormulairesDeTerrain(saisir, remplir);
    }

    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public SynchroniserLesSaisies synchroniserLesSaisies(OccurrencesDeTerrain occurrences,
                                                         ConfirmerLesServicesRendus confirmer,
                                                         DocumenterUneIntervention documenter, GererLesTaches taches,
                                                         OccurrencesPrevues prevues, DepotOperationsDeTerrain journal,
                                                         FormulairesDeTerrain formulaires,
                                                         TransactionTemplate transactions,
                                                         ParametresDEtablissement parametres,
                                                         ConserverLesSignaturesHorsLigne signatures) {
        return new SynchroniserLesSaisies(new SynchroniserLesSaisies.Rejeu(occurrences, confirmations(confirmer),
                notes(documenter), formulaires, reconciliations(prevues, taches, parametres), signatures), journal,
                new SynchroniserLesSaisies.Moyens(unite(transactions), parametres, UUID::randomUUID));
    }

    /**
     * L'attestation d'une note signée hors ligne (addenda 1, Q24; ADR-0171) : un composant à part, pour que son acte
     * soit journalisé à chaque note, au nom de l'usager.
     */
    @Bean
    public ConserverLesSignaturesHorsLigne conserverLesSignaturesHorsLigne(
            DepotAttestationsDeSignatureHorsLigne attestations) {
        return new ConserverLesSignaturesHorsLigne(attestations);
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
                                                       ParametresDEtablissement parametres,
                                                       FormulairesDeTerrain formulaires) {
        return new ReconcilierLesSaisies(new ReconcilierLesSaisies.Ports(conflits, occurrences,
                AdaptateursDeLaReconciliation.services(confirmer, corriger, referentiels), notes(documenter),
                formulaires,
                AdaptateursDeLaReconciliation.taches(taches)),
                new ReconcilierLesSaisies.Moyens(unite(transactions), parametres));
    }

    /**
     * La confirmation par l'intervenant assigné, avec le service, le lieu et les tâches saisis sur l'appareil — ceux du
     * planifié s'il n'en dit rien (critère 7.1, US-620) —, et le mode de réalisation (addenda 3, Q19, US-623). La preuve
     * saisie hors ligne dit le mécanisme (ADR-0118) : la signature se scelle et la position se compare au lieu ici, au rejeu.
     */
    static ConfirmationsDeTerrain confirmations(ConfirmerLesServicesRendus confirmer) {
        return (contexte, occurrence, saisie) -> confirmer.confirmer(contexte, occurrence.toString(),
                new CommandeConstat(mecanisme(saisie.preuve()), null, saisie.statut(), saisie.service(),
                        saisie.debut(), saisie.fin(), saisie.dureeMinutes(), saisie.lieu(), saisie.taches(),
                        saisie.motif(), saisie.precision(), preuve(saisie.preuve()), saisie.modeDeRealisation()));
    }

    static ModeDeConfirmation mecanisme(PreuveDeTerrain preuve) {
        if (preuve == null) {
            return ModeDeConfirmation.PAR_L_INTERVENANT;
        }
        return preuve.signature() != null ? ModeDeConfirmation.SIGNATURE_DE_L_USAGER
                : ModeDeConfirmation.GEOLOCALISATION;
    }

    private static CommandePreuve preuve(PreuveDeTerrain preuve) {
        if (preuve == null) {
            return null;
        }
        PreuveDeTerrain.Signature signature = preuve.signature();
        PreuveDeTerrain.Position position = preuve.position();
        return new CommandePreuve(signature == null ? null : new CommandePreuve.SignatureRecueillie(
                signature.signataire(), signature.qualite(), signature.trace()),
                position == null ? null : new CommandePreuve.PositionRelevee(position.latitude(),
                        position.longitude(), position.precisionMetres(), position.indisponible()), null);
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
                    prevue.usager().orElseThrow(() -> new RegleMetierViolee("refus.demarrage.demarrage.visite-sans-usager-rien-reconcilier",
                            "Une visite sans usager n'a rien à "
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
