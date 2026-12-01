package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueReprise;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueSuspension;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueChoix;
import ca.vinaitsolution.telesoin.domain.continuite.Geste;
import ca.vinaitsolution.telesoin.domain.continuite.Reprise;
import ca.vinaitsolution.telesoin.domain.continuite.SuspensionDesServices;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Suspendre et reprendre les services d'un usager (critère 5.11 du Devis, ADR-0044) : hospitalisation,
 * absence, refus temporaire… La suspension tient en attente les occurrences à venir qu'elle vise — tous
 * les services de l'usager ou certains —, sans les annuler ni les supprimer; la reprise les rend à compter
 * de son jour. Chaque geste garde son motif, ses dates, son auteur et la liste des interventions touchées.
 *
 * <p>Annuler une occurrence et la reporter (la déplacer) restent les gestes d'ADR-0040.
 */
public class SuspendreLesServices {

    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");

    private final AccesALaPlanification acces;
    private final SourcesDeLaContinuite continuite;

    public SuspendreLesServices(SourcesDeLaPlanification sources, SourcesDeLaContinuite continuite) {
        this.acces = new AccesALaPlanification(sources);
        this.continuite = continuite;
    }

    /**
     * Une suspension : son motif, du premier au dernier jour (sans dernier jour : jusqu'à la reprise), et
     * les services visés (aucun : tous).
     */
    public record CommandeSuspension(UUID motif, String precision, LocalDate du, LocalDate au, List<UUID> services) {
    }

    /** Une reprise, à compter d'un jour, avec une note facultative. */
    public record CommandeReprise(LocalDate le, String note) {
    }

    @Journalise(ActeJournalise.SUSPENDRE_LES_SERVICES)
    public VueSuspension suspendre(ContexteAutorisation contexte, UUID usager, CommandeSuspension commande) {
        AccesALaPlanification.exigerLaContinuite(contexte);
        IdentifiantUsager vise = usager(contexte, usager);
        if (commande == null || commande.du() == null) {
            throw new RegleMetierViolee("refus.application.planification.suspension-dit-compter-quel-jour",
                    "Une suspension dit à compter de quel jour.");
        }
        Set<IdentifiantValeur> services = commande.services() == null ? Set.of() : commande.services().stream()
                .map(service -> active(contexte, ReferentielsDeLOrganisation.SERVICE_OFFERT, service))
                .collect(Collectors.toSet());
        SuspensionDesServices.Visee visee = new SuspensionDesServices.Visee(MotifDeChangement.de(
                active(contexte, ReferentielsDeLaPlanification.MOTIF_DE_SUSPENSION, commande.motif()),
                commande.precision()), new SuspensionDesServices.Periode(commande.du(), Optional.ofNullable(commande.au())),
                services, geste(contexte));
        SuspensionDesServices nouvelle = SuspensionDesServices.nouvelle(acces.nouvelIdentifiant(),
                contexte.etablissement(), vise, visee, acces.aujourdHui(contexte));
        return continuite.transaction().executer(() -> {
            List<OccurrenceDIntervention> occurrences = acces.sources().interventions().deLUsager(contexte, vise);
            Map<UUID, InterventionPlanifiee> interventions = interventions(contexte, occurrences);
            Instant maintenant = acces.horloge(contexte).instant();
            List<UUID> touchees = new ArrayList<>();
            for (OccurrenceDIntervention occurrence : occurrences) {
                IdentifiantValeur service = interventions.get(occurrence.intervention()).caracteristiques().service();
                if (nouvelle.vise(occurrence, service, maintenant)) {
                    acces.sources().interventions().enregistrer(occurrence.suspendre(nouvelle.identifiant()));
                    touchees.add(occurrence.identifiant());
                }
            }
            SuspensionDesServices suspendue = nouvelle.touchant(touchees);
            continuite.depot().suspendre(suspendue);
            return vue(contexte, suspendue);
        });
    }

    @Journalise(ActeJournalise.REPRENDRE_LES_SERVICES)
    public VueSuspension reprendre(ContexteAutorisation contexte, String suspension, CommandeReprise commande) {
        AccesALaPlanification.exigerLaContinuite(contexte);
        SuspensionDesServices trouvee = continuite.depot()
                .suspension(contexte, AccesALaPlanification.cle(suspension, "Suspension"))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.planification.suspension-introuvable",
                        "Suspension introuvable : {{suspension}}",
                        ParametreDeRefus.texte("suspension", String.valueOf(suspension))));
        contexte.exigerMemeEtablissement(trouvee.etablissement());
        acces.exigerLUsager(contexte, trouvee.usager(), AccesALaPlanification.CONTINUITE);
        if (commande == null || commande.le() == null) {
            throw new RegleMetierViolee("refus.application.planification.reprise-dit-compter-quel-jour-services",
                    "Une reprise dit à compter de quel jour les services reprennent.");
        }
        SuspensionDesServices reprise = trouvee.reprendre(new Reprise(commande.le(), Optional.ofNullable(commande.note()),
                geste(contexte)), acces.aujourdHui(contexte));
        return continuite.transaction().executer(() -> {
            List<UUID> rendues = new ArrayList<>();
            for (OccurrenceDIntervention occurrence : acces.sources().interventions().deLUsager(contexte,
                    trouvee.usager())) {
                if (reprise.rend(occurrence)) {
                    acces.sources().interventions().enregistrer(occurrence.reprendre(reprise.identifiant()));
                    rendues.add(occurrence.identifiant());
                }
            }
            SuspensionDesServices inscrite = reprise.rendant(rendues);
            continuite.depot().reprendre(inscrite);
            return vue(contexte, inscrite);
        });
    }

    /** Les suspensions des services de l'usager, de la plus récente à la plus ancienne. */
    @Journalise(ActeJournalise.CONSULTER_LES_SUSPENSIONS)
    public List<VueSuspension> suspensionsDe(ContexteAutorisation contexte, UUID usager) {
        AccesALaPlanification.exigerLaContinuite(contexte);
        IdentifiantUsager vise = usager(contexte, usager);
        return continuite.depot().suspensionsDe(contexte, vise).stream().map(suspension -> vue(contexte, suspension))
                .toList();
    }

    private IdentifiantUsager usager(ContexteAutorisation contexte, UUID usager) {
        IdentifiantUsager vise = new IdentifiantUsager(usager);
        acces.exigerLUsager(contexte, vise, AccesALaPlanification.CONTINUITE);
        return vise;
    }

    private Geste geste(ContexteAutorisation contexte) {
        return new Geste(contexte.identifiantUtilisateur(), acces.horloge(contexte).instant());
    }

    private IdentifiantValeur active(ContexteAutorisation contexte, String type, UUID id) {
        return acces.sources().referentiels().exigerActive(contexte.etablissement(), type, id).id();
    }

    private Map<UUID, InterventionPlanifiee> interventions(ContexteAutorisation contexte,
                                                           List<OccurrenceDIntervention> occurrences) {
        return acces.sources().interventions().interventions(contexte, occurrences.stream()
                .map(OccurrenceDIntervention::intervention).collect(Collectors.toSet()));
    }

    private VueSuspension vue(ContexteAutorisation contexte, SuspensionDesServices suspension) {
        Set<UUID> touchees = new HashSet<>(suspension.suspendues());
        List<OccurrenceDIntervention> occurrences = acces.sources().interventions()
                .deLUsager(contexte, suspension.usager()).stream()
                .filter(occurrence -> touchees.contains(occurrence.identifiant()))
                .sorted(Comparator.comparing(occurrence -> occurrence.periode().debut())).toList();
        LectureDeLAgenda lecture = LectureDeLAgenda.pour(acces, contexte, occurrences);
        Referentiel motifs = acces.sources().referentiels().referentiel(contexte.etablissement(),
                ReferentielsDeLaPlanification.MOTIF_DE_SUSPENSION);
        Referentiel services = acces.sources().referentiels().referentiel(contexte.etablissement(),
                ReferentielsDeLOrganisation.SERVICE_OFFERT);
        return new VueSuspension(suspension.identifiant().toString(), suspension.usager().toString(),
                choix(motifs, suspension.motif().motif()), suspension.motif().precision().orElse(null),
                suspension.periode().du().toString(), suspension.periode().au().map(LocalDate::toString).orElse(null),
                suspension.services().stream().map(service -> choix(services, service))
                        .sorted(Comparator.comparing(VueChoix::libelle)).toList(),
                suspension.geste().par(), horodatage(lecture, suspension.geste().le()),
                suspension.estEnCours(acces.aujourdHui(contexte)),
                suspension.reprise().map(reprise -> new VueReprise(reprise.le().toString(), reprise.note().orElse(null),
                        reprise.geste().par(), horodatage(lecture, reprise.geste().le()))).orElse(null),
                suspension.suspendues().size(), suspension.reprises().size(), lecture.vues(occurrences));
    }

    private static VueChoix choix(Referentiel referentiel, IdentifiantValeur id) {
        var valeur = referentiel.valeur(id);
        return new VueChoix(id.valeur().toString(), valeur.code(), valeur.libelles().francais());
    }

    private static String horodatage(LectureDeLAgenda lecture, Instant instant) {
        LocalDateTime local = LocalDateTime.ofInstant(instant, lecture.fuseau());
        return local.toLocalDate() + " " + HEURE.format(local);
    }
}
