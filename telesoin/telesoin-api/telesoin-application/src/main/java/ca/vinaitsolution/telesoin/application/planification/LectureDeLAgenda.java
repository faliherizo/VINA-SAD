package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueChoix;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueConflit;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueConsigne;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueDeplacementConsigne;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueOccurrence;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueParticipant;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueRemplacement;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueUsager;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.Deplacement;
import ca.vinaitsolution.telesoin.domain.planification.EcartALaRegleDeTravail;
import ca.vinaitsolution.telesoin.domain.planification.GraviteDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.RegleDeRecurrence;
import ca.vinaitsolution.telesoin.domain.planification.Retrait;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneSignalee;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * La mise en forme de l'agenda pour une requête (ADR-0040) : interventions, référentiels, usagers et
 * équipes lus une fois, puis chaque occurrence dite au fuseau de l'établissement, statut en toutes lettres.
 */
final class LectureDeLAgenda {

    static final Locale FRANCAIS = Locale.CANADA_FRENCH;
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", FRANCAIS);

    private final ZoneId fuseau;
    private final Map<UUID, InterventionPlanifiee> interventions;
    private final Map<String, Referentiel> referentiels;
    private final Map<IdentifiantUsager, String> usagers;
    private final Map<IdentifiantEquipe, String> equipes;
    private final Map<IdentifiantUsager, List<ConsigneSignalee>> consignes;

    private LectureDeLAgenda(ZoneId fuseau, Map<UUID, InterventionPlanifiee> interventions,
                             Map<String, Referentiel> referentiels, Usagers lus,
                             Map<IdentifiantEquipe, String> equipes) {
        this.fuseau = fuseau;
        this.interventions = interventions;
        this.referentiels = referentiels;
        this.usagers = lus.noms();
        this.consignes = lus.consignes();
        this.equipes = equipes;
    }

    /** Le nom de chaque usager désigné, et ses consignes de sécurité en vigueur (critère 3.5, ADR-0051). */
    private record Usagers(Map<IdentifiantUsager, String> noms,
                           Map<IdentifiantUsager, List<ConsigneSignalee>> consignes) {
    }

    /** Ce qu'il faut pour dire ces occurrences, lu en une fois. */
    static LectureDeLAgenda pour(AccesALaPlanification acces, ContexteAutorisation contexte,
                                 List<OccurrenceDIntervention> occurrences) {
        SourcesDeLaPlanification sources = acces.sources();
        Map<UUID, InterventionPlanifiee> interventions = sources.interventions().interventions(contexte,
                occurrences.stream().map(OccurrenceDIntervention::intervention).collect(Collectors.toSet()));
        Set<IdentifiantUsager> designes = occurrences.stream().flatMap(occurrence -> occurrence.usager().stream())
                .collect(Collectors.toSet());
        Map<IdentifiantUsager, String> usagers = designes.isEmpty() ? Map.of()
                : sources.dossiers().usagers().parIdentifiants(contexte, designes).stream()
                        .collect(Collectors.toMap(Usager::identifiant, Usager::nomAffichage));
        Map<IdentifiantUsager, List<ConsigneSignalee>> consignes = sources.dossiers().consignes()
                .de(contexte, designes);
        Map<IdentifiantEquipe, String> equipes = sources.organisation().equipes(contexte, null).stream()
                .collect(Collectors.toMap(Equipe::identifiant, Equipe::libelle));
        Map<String, Referentiel> referentiels = Map.of(
                ReferentielsDeLOrganisation.SERVICE_OFFERT, referentiel(acces, contexte, ReferentielsDeLOrganisation.SERVICE_OFFERT),
                ReferentielsDeLaPlanification.MODE, referentiel(acces, contexte, ReferentielsDeLaPlanification.MODE),
                ReferentielsDeLaPlanification.PRIORITE, referentiel(acces, contexte, ReferentielsDeLaPlanification.PRIORITE),
                ReferentielsDeLaPlanification.COMPETENCE, referentiel(acces, contexte, ReferentielsDeLaPlanification.COMPETENCE),
                ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT,
                referentiel(acces, contexte, ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT));
        return new LectureDeLAgenda(acces.fuseau(contexte), interventions, referentiels,
                new Usagers(usagers, consignes), equipes);
    }

    private static Referentiel referentiel(AccesALaPlanification acces, ContexteAutorisation contexte, String type) {
        return acces.sources().referentiels().referentiel(contexte.etablissement(), type);
    }

    ZoneId fuseau() {
        return fuseau;
    }

    /** Les occurrences par début, puis par rang de priorité. */
    List<VueOccurrence> vues(List<OccurrenceDIntervention> occurrences) {
        return occurrences.stream().filter(occurrence -> interventions.containsKey(occurrence.intervention()))
                .sorted(Comparator.comparing((OccurrenceDIntervention occurrence) -> occurrence.periode().debut())
                        .thenComparing(occurrence -> rang(interventions.get(occurrence.intervention()))))
                .map(this::vue).toList();
    }

    VueOccurrence vue(OccurrenceDIntervention occurrence) {
        InterventionPlanifiee intervention = interventions.get(occurrence.intervention());
        LocalDateTime debut = LocalDateTime.ofInstant(occurrence.periode().debut(), fuseau);
        LocalDateTime fin = LocalDateTime.ofInstant(occurrence.periode().fin(), fuseau);
        var caracteristiques = intervention.caracteristiques();
        return new VueOccurrence(occurrence.identifiant().toString(), intervention.identifiant().toString(),
                occurrence.jour().toString(), HEURE.format(debut), HEURE.format(fin), debut.toString(),
                (int) occurrence.periode().duree().toMinutes(),
                choix(ReferentielsDeLaPlanification.MODE, caracteristiques.mode()),
                choix(ReferentielsDeLOrganisation.SERVICE_OFFERT, caracteristiques.service()),
                choix(ReferentielsDeLaPlanification.PRIORITE, caracteristiques.priorite()), caracteristiques.lieu(),
                occurrence.usager().map(usager -> new VueUsager(usager.toString(),
                        usagers.getOrDefault(usager, "Usager"))).orElse(null),
                new VueChoix(occurrence.equipe().toString(), null, equipes.getOrDefault(occurrence.equipe(), "Équipe")),
                occurrence.participants().stream().map(participant -> new VueParticipant(participant.intervenant(),
                        participant.motifDAcceptation(), participant.avertissementsAcceptes().stream()
                        .map(conflit -> libelle(conflit)).toList())).toList(),
                caracteristiques.competencesRequises().stream()
                        .map(competence -> libelle(ReferentielsDeLaPlanification.COMPETENCE, competence)).sorted().toList(),
                statut(occurrence), libelleStatut(occurrence),
                occurrence.annulationEventuelle().map(annulation -> annulation.motif()).orElse(null),
                intervention.recurrence().map(regle -> recurrenceEnClair(regle)).orElse("Intervention unique"),
                occurrence.retraits().stream().map(this::vueRemplacement).toList(),
                occurrence.usager().map(usager -> consignes.getOrDefault(usager, List.of())).orElse(List.of())
                        .stream().map(consigne -> new VueConsigne(consigne.categorie(), consigne.texte())).toList());
    }

    private VueRemplacement vueRemplacement(Retrait retrait) {
        LocalDateTime le = LocalDateTime.ofInstant(retrait.le(), fuseau);
        return new VueRemplacement(retrait.intervenant(), retrait.remplacant(),
                libelle(ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT, retrait.motif().motif()),
                retrait.motif().precision().orElse(null), retrait.par(), le.toLocalDate() + " " + HEURE.format(le));
    }

    /** Un déplacement en heure locale : « 2026-11-24 09:00–10:00 » quitté pour la nouvelle période. */
    VueDeplacementConsigne vueDeplacement(Deplacement deplacement) {
        LocalDateTime le = LocalDateTime.ofInstant(deplacement.deplaceA(), fuseau);
        return new VueDeplacementConsigne(periodeEnClair(deplacement.de()), periodeEnClair(deplacement.vers()),
                deplacement.deplacePar(), le.toLocalDate() + " " + HEURE.format(le), deplacement.motifDAcceptation(),
                deplacement.estUneDerogation(), deplacement.conflitsAcceptes().stream().map(this::vueConflit).toList());
    }

    private int rang(InterventionPlanifiee intervention) {
        return valeur(ReferentielsDeLaPlanification.PRIORITE, intervention.caracteristiques().priorite())
                .attribut(ReferentielsDeLaPlanification.ATTRIBUT_RANG).map(Integer::parseInt).orElse(Integer.MAX_VALUE);
    }

    private VueChoix choix(String type, IdentifiantValeur id) {
        ValeurDeReferentiel valeur = valeur(type, id);
        return new VueChoix(id.valeur().toString(), valeur.code(), valeur.libelles().francais());
    }

    String libelle(String type, IdentifiantValeur id) {
        return valeur(type, id).libelles().francais();
    }

    /** La valeur, active ou non : une valeur désactivée depuis garde son libellé à l'agenda. */
    private ValeurDeReferentiel valeur(String type, IdentifiantValeur id) {
        return referentiels.get(type).valeur(id);
    }

    private static String statut(OccurrenceDIntervention occurrence) {
        if (!occurrence.estActive()) {
            return "ANNULEE";
        }
        if (occurrence.estSuspendue()) {
            return "SUSPENDUE";
        }
        return occurrence.deplacee() ? "DEPLACEE" : "PREVUE";
    }

    private static String libelleStatut(OccurrenceDIntervention occurrence) {
        if (!occurrence.estActive()) {
            return "Annulée";
        }
        if (occurrence.estSuspendue()) {
            return "Suspendue avec les services de l'usager";
        }
        return occurrence.deplacee() ? "Déplacée" : "Prévue";
    }

    /** « Le lundi 24 novembre 2026 ». */
    String jourEnClair(java.time.LocalDate jour) {
        String texte = JOUR.format(jour);
        return Character.toUpperCase(texte.charAt(0)) + texte.substring(1);
    }

    /** « Chaque semaine (lundi, jeudi), 10 occurrences ». */
    static String recurrenceEnClair(RegleDeRecurrence regle) {
        String rythme = switch (regle.frequence()) {
            case QUOTIDIENNE -> regle.intervalle() == 1 ? "Chaque jour" : "Tous les %d jours".formatted(regle.intervalle());
            case HEBDOMADAIRE -> (regle.intervalle() == 1 ? "Chaque semaine"
                    : "Toutes les %d semaines".formatted(regle.intervalle())) + " ("
                    + regle.jours().stream().sorted().map(LectureDeLAgenda::nomDuJour).collect(Collectors.joining(", "))
                    + ")";
        };
        String fin = regle.jusquAu() != null ? "jusqu'au " + regle.jusquAu() : regle.nombre() + " occurrence(s)";
        return rythme + ", " + fin;
    }

    private static String nomDuJour(DayOfWeek jour) {
        return jour.getDisplayName(TextStyle.FULL, FRANCAIS);
    }

    /** Un conflit en toutes lettres : sa nature, sa gravité, et ce qui le prouve. */
    VueConflit vueConflit(Conflit conflit) {
        return new VueConflit(conflit.intervenant(), conflit.nature().name(), conflit.gravite().name(),
                libelleDeNature(conflit), detail(conflit));
    }

    String libelle(Conflit conflit) {
        return libelleDeNature(conflit) + " : " + detail(conflit);
    }

    /** Le libellé que porte la nature (ADR-0055) : une nature ajoutée se dit sans retoucher l'agenda. */
    private static String libelleDeNature(Conflit conflit) {
        return (conflit.gravite() == GraviteDeConflit.BLOCAGE ? "Bloquant — " : "Avertissement — ")
                + conflit.nature().libelle();
    }

    private String detail(Conflit conflit) {
        if (!conflit.ecarts().isEmpty()) {
            return conflit.ecarts().stream().map(LectureDeLAgenda::ecartEnClair).collect(Collectors.joining("; "));
        }
        if (!conflit.consignes().isEmpty()) {
            return String.join("; ", conflit.consignes());
        }
        if (!conflit.competences().isEmpty()) {
            return conflit.competences().stream()
                    .map(competence -> libelle(ReferentielsDeLaPlanification.COMPETENCE, competence)).sorted()
                    .collect(Collectors.joining(", "));
        }
        if (!conflit.periodes().isEmpty()) {
            return conflit.periodes().stream().map(this::periodeEnClair).collect(Collectors.joining(", "));
        }
        return "aucun de ses rôles connus ne le permet";
    }

    /** La règle franchie et de combien (US-583) : « repos de 9 h entre deux journées, minimum 12 h : il manque 3 h ». */
    static String ecartEnClair(EcartALaRegleDeTravail ecart) {
        String limite = duree(ecart.limite());
        String constate = duree(ecart.constate());
        String de = duree(ecart.ecart());
        return switch (ecart.regle()) {
            case REPOS_MINIMAL -> "repos de " + constate + " entre deux journées (le " + ecart.jour() + "), minimum "
                    + limite + " : il manque " + de;
            case HEURES_PAR_JOUR -> constate + " prévues le " + ecart.jour() + ", maximum " + limite
                    + " par jour : dépassement de " + de;
            case HEURES_PAR_SEMAINE -> constate + " prévues la semaine du " + ecart.jour() + ", maximum " + limite
                    + " par semaine : dépassement de " + de;
        };
    }

    /** « 9 h », « 9 h 30 », « 45 min »; une durée négative (périodes qui se chevauchent) se dit « 0 h ». */
    static String duree(Duration duree) {
        long minutes = Math.max(duree.toMinutes(), 0);
        if (minutes < 60) {
            return minutes == 0 ? "0 h" : minutes + " min";
        }
        long reste = minutes % 60;
        return minutes / 60 + " h" + (reste == 0 ? "" : " " + String.format("%02d", reste));
    }

    private String periodeEnClair(Intervalle periode) {
        LocalDateTime debut = LocalDateTime.ofInstant(periode.debut(), fuseau);
        LocalDateTime fin = LocalDateTime.ofInstant(periode.fin(), fuseau);
        return debut.toLocalDate() + " " + HEURE.format(debut) + "–" + HEURE.format(fin);
    }
}
