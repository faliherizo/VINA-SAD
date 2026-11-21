package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueValeur;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDuSuiviDesInterventions.VueConsigne;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDuSuiviDesInterventions.VueInterventionSuivie;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDuSuiviDesInterventions.VueUsager;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.servicerendu.EtatDeLIntervention;
import ca.vinaitsolution.telesoin.domain.servicerendu.InterventionASuivre;
import ca.vinaitsolution.telesoin.domain.servicerendu.InterventionSuivie;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.SuiviDesInterventions;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneSignalee;
import ca.vinaitsolution.telesoin.domain.usager.ConsignesEnVigueur;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * La mise en forme du suivi des interventions pour une requête (ADR-0051) : référentiels, noms des usagers et
 * consignes en vigueur lus une fois, heures au fuseau de l'établissement, chaque état en toutes lettres.
 */
final class LectureDuSuivi {

    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");
    private static final Map<EtatDeLIntervention, String> LIBELLES = new EnumMap<>(Map.of(
            EtatDeLIntervention.PLANIFIEE, "Planifiée",
            EtatDeLIntervention.NON_ASSIGNEE, "Non assignée",
            EtatDeLIntervention.REALISEE, "Réalisée",
            EtatDeLIntervention.PARTIELLEMENT_REALISEE, "Partiellement réalisée",
            EtatDeLIntervention.NON_REALISEE, "Non réalisée",
            EtatDeLIntervention.REFUSEE, "Refusée",
            EtatDeLIntervention.REPORTEE, "Reportée",
            EtatDeLIntervention.ANNULEE, "Annulée",
            EtatDeLIntervention.SUSPENDUE, "Suspendue avec les services de l'usager",
            EtatDeLIntervention.REMPLACEE, "Remplacée"));

    private final SuiviDesInterventions suivi;
    private final ZoneId fuseau;
    private final Map<String, Referentiel> referentiels;
    private final Map<IdentifiantUsager, String> usagers;
    private final Map<IdentifiantUsager, List<ConsigneSignalee>> consignes;

    private LectureDuSuivi(SuiviDesInterventions suivi, ZoneId fuseau, Map<String, Referentiel> referentiels,
                           Map<IdentifiantUsager, String> usagers,
                           Map<IdentifiantUsager, List<ConsigneSignalee>> consignes) {
        this.suivi = suivi;
        this.fuseau = fuseau;
        this.referentiels = referentiels;
        this.usagers = usagers;
        this.consignes = consignes;
    }

    /** Ce qu'il faut pour dire ces interventions, lu en une fois. */
    static LectureDuSuivi pour(AccesAuxServicesRendus acces, ContexteAutorisation contexte,
                               ConsignesEnVigueur consignesEnVigueur, SuiviDesInterventions suivi) {
        Set<IdentifiantUsager> designes = suivi.interventions().stream()
                .flatMap(une -> une.prevue().usager().stream()).collect(Collectors.toSet());
        Map<IdentifiantUsager, String> noms = designes.isEmpty() ? Map.of() : acces.sources().ailleurs().usagers()
                .parIdentifiants(contexte, designes).stream()
                .collect(Collectors.toMap(Usager::identifiant, Usager::nomAffichage));
        Map<String, Referentiel> referentiels = Map.of(
                ReferentielsDeLaPlanification.MODE, referentiel(acces, contexte, ReferentielsDeLaPlanification.MODE),
                ReferentielsDeLOrganisation.SERVICE_OFFERT,
                referentiel(acces, contexte, ReferentielsDeLOrganisation.SERVICE_OFFERT),
                ReferentielsDesServicesRendus.STATUT, referentiel(acces, contexte, ReferentielsDesServicesRendus.STATUT));
        return new LectureDuSuivi(suivi, acces.fuseau(contexte), referentiels, noms,
                consignesEnVigueur.de(contexte, designes));
    }

    private static Referentiel referentiel(AccesAuxServicesRendus acces, ContexteAutorisation contexte, String type) {
        return acces.sources().referentiels().referentiel(contexte.etablissement(), type);
    }

    static String libelle(EtatDeLIntervention etat) {
        return LIBELLES.get(etat);
    }

    /** Les interventions par début, puis par numéro d'occurrence. */
    List<VueInterventionSuivie> lignes() {
        return suivi.interventions().stream()
                .sorted(Comparator.comparing((InterventionSuivie une) -> une.prevue().periode().debut())
                        .thenComparing(une -> une.prevue().occurrence().toString()))
                .map(this::ligne).toList();
    }

    private VueInterventionSuivie ligne(InterventionSuivie une) {
        InterventionASuivre prevue = une.prevue();
        EtatDeLIntervention etat = une.etat();
        return new VueInterventionSuivie(prevue.occurrence().toString(), prevue.jour(),
                heure(prevue.periode().debut()), heure(prevue.periode().fin()),
                valeur(ReferentielsDeLaPlanification.MODE, prevue.mode()),
                valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, prevue.service()),
                prevue.usager().map(usager -> new VueUsager(usager.toString(), usagers.getOrDefault(usager, "Usager")))
                        .orElse(null), prevue.intervenants().stream().sorted().toList(), etat.name(), libelle(etat),
                une.constat().map(statut -> valeur(ReferentielsDesServicesRendus.STATUT, statut.valeur()).libelle())
                        .orElse(null), prevue.deplacee(),
                prevue.usager().map(usager -> consignes.getOrDefault(usager, List.of())).orElse(List.of()).stream()
                        .map(consigne -> new VueConsigne(consigne.categorie(), consigne.texte())).toList());
    }

    private String heure(Instant instant) {
        return HEURE.format(LocalDateTime.ofInstant(instant, fuseau));
    }

    /** La valeur, active ou non : une valeur désactivée depuis garde son libellé au suivi. */
    private VueValeur valeur(String type, IdentifiantValeur id) {
        return new VueValeur(id.valeur().toString(), referentiels.get(type).valeur(id).libelles().francais());
    }
}
