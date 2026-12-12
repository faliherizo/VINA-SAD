package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.servicerendu.CommandeConstat;
import ca.vinaitsolution.telesoin.application.servicerendu.ConfirmerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.CorrigerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueOccurrence;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueValeur;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueVersion;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.application.tournee.SaisieDeConfirmation;
import ca.vinaitsolution.telesoin.application.tournee.ServicesDeLaReconciliation;
import ca.vinaitsolution.telesoin.application.tournee.TachesDeReconciliation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Les ports de la réconciliation des saisies de terrain (critère 6.9, ADR-0084), branchés sur les cas
 * d'utilisation des services rendus, des notes et des tâches : chaque geste y est décidé avec les droits, la
 * portée et les règles de son module.
 */
final class AdaptateursDeLaReconciliation {

    static final String MOTIF_DE_CORRECTION = "Réconciliation d'une saisie faite hors ligne (ADR-0084)";

    private AdaptateursDeLaReconciliation() {
    }

    /** Les services rendus : lus par la consultation, versés par la confirmation ou la correction. */
    static ServicesDeLaReconciliation services(ConfirmerLesServicesRendus confirmer, CorrigerLesServicesRendus corriger,
                                               ConsulterLesReferentiels referentiels) {
        return new ServicesDeLaReconciliation() {
            @Override
            public EtatDuService etat(ContexteAutorisation contexte, UUID occurrence) {
                VueOccurrence vue = confirmer.consulter(contexte, occurrence.toString());
                return new EtatDuService(vue.jour(), vue.debut(), vue.fin(), libelle(vue.service()),
                        enVigueur(vue), libelles(contexte, referentiels));
            }

            @Override
            public void verser(ContexteAutorisation contexte, UUID occurrence, SaisieDeConfirmation saisie,
                               String provenance) {
                VueOccurrence vue = confirmer.consulter(contexte, occurrence.toString());
                ModeDeConfirmation mode = mode(vue.mecanismes());
                CommandeConstat constat = new CommandeConstat(mode,
                        mode == ModeDeConfirmation.SAISIE_ADMINISTRATIVE ? provenance : null, saisie.statut(), null,
                        saisie.debut(), saisie.fin(), saisie.dureeMinutes(), null, List.of(), saisie.motif(),
                        saisie.precision(), null, saisie.modeDeRealisation());
                if (vue.serviceRendu() == null) {
                    confirmer.confirmer(contexte, occurrence.toString(), constat);
                } else {
                    corriger.proposer(contexte, vue.serviceRendu().identifiant(),
                            new CorrigerLesServicesRendus.CommandeCorrection(constat, MOTIF_DE_CORRECTION));
                }
            }
        };
    }

    /** La tâche de réconciliation, achevée par la décision qui résout son conflit. */
    static TachesDeReconciliation taches(GererLesTaches taches) {
        return (contexte, tache, fait, constat) -> taches.acheverParLeGeste(contexte, tache,
                new GererLesTaches.FaitResolu(OrigineTache.SYNCHRONISATION, fait), constat);
    }

    /**
     * Le mécanisme que la personne peut employer : elle-même si elle est assignée à la visite, la saisie a
     * posteriori sinon — d'après la provenance, la saisie hors ligne de l'intervenant.
     */
    static ModeDeConfirmation mode(List<String> offerts) {
        if (offerts.contains(ModeDeConfirmation.PAR_L_INTERVENANT.name())) {
            return ModeDeConfirmation.PAR_L_INTERVENANT;
        }
        if (offerts.contains(ModeDeConfirmation.SAISIE_ADMINISTRATIVE.name())) {
            return ModeDeConfirmation.SAISIE_ADMINISTRATIVE;
        }
        throw new AccesRefuse("refus.demarrage.demarrage.verser-confirmation-exige-etre-assigne-visite-pouvoir",
                "Verser une confirmation exige d'être assigné à la visite ou de pouvoir saisir les "
                + "services rendus de son équipe : écartez la saisie, ou confiez la tâche à qui le peut.");
    }

    private static Optional<ServicesDeLaReconciliation.ServiceConstate> enVigueur(VueOccurrence vue) {
        return Optional.ofNullable(vue.serviceRendu()).flatMap(service -> service.versions().stream()
                .filter(version -> "EN_VIGUEUR".equals(version.situation())).reduce((avant, apres) -> apres))
                .map(AdaptateursDeLaReconciliation::constate);
    }

    private static ServicesDeLaReconciliation.ServiceConstate constate(VueVersion version) {
        return new ServicesDeLaReconciliation.ServiceConstate(version.numero(),
                version.situation().replace('_', ' ').toLowerCase(Locale.CANADA_FRENCH), libelle(version.statut()),
                version.debut(), version.fin(), version.dureeMinutes(), libelle(version.motif()), version.precision(),
                version.auteur());
    }

    /** Les libellés des statuts, motifs et types de note, retirés compris : une saisie peut en citer un ancien. */
    private static Map<UUID, String> libelles(ContexteAutorisation contexte, ConsulterLesReferentiels referentiels) {
        Map<UUID, String> libelles = new HashMap<>();
        for (String type : List.of(ReferentielsDesServicesRendus.STATUT, ReferentielsDesServicesRendus.MOTIF,
                NoteIntervention.REFERENTIEL_DU_TYPE)) {
            referentiels.referentiel(contexte.etablissement(), type).valeurs()
                    .forEach(valeur -> libelles.put(valeur.id().valeur(), valeur.libelles().francais()));
        }
        return libelles;
    }

    private static String libelle(VueValeur valeur) {
        return valeur == null ? null : valeur.libelle();
    }
}
