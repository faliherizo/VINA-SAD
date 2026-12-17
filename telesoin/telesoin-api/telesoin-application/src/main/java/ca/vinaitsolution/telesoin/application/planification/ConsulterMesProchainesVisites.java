package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Les prochaines visites de la personne suivie, pour elle-même ou son proche consenti (US-594, maquette M11; Devis
 * 5.8; écart E-M1, ADR-0193) : quand vient-on, pour quel service, et quel métier.
 *
 * <p><strong>Minimisation.</strong> La personne n'a pas les droits de l'agenda; elle n'en reçoit donc pas la vue. Ni
 * adresse — c'est la sienne —, ni équipe, ni priorité, ni nom de l'intervenante : le profil ne tient qu'un nom affiché
 * d'un seul tenant, d'où l'on ne peut tirer un prénom sans risquer d'y laisser le nom de famille. Le métier suffit à
 * savoir qui ouvrir. L'heure est donnée « vers » la demi-heure, la tournée pouvant bouger dans sa fenêtre.
 *
 * <p>Une visite annulée reste dite, signalée, pour que la personne ne l'attende pas; une visite suspendue avec ses
 * services n'est pas dite : elle n'aura pas lieu tant que les services ne reprennent pas, et sa reprise la redira.
 * L'accès est celui du dossier en lecture : la personne elle-même, son proche consenti, ou un professionnel qui
 * consulte ce dossier.
 */
public class ConsulterMesProchainesVisites {

    /**
     * Au-delà, l'écran d'accueil n'a rien à en faire : une série récurrente en matérialise des mois. La borne vaut pour
     * les visites prévues, et à part pour les annulées : comptées ensemble, une suite d'annulations chassait de la
     * liste la visite qui, elle, aura lieu, et l'écran disait « aucune visite prévue ».
     */
    static final int AU_PLUS = 10;

    private static final Comparator<OccurrenceDIntervention> PAR_DEBUT =
            Comparator.comparing(occurrence -> occurrence.periode().debut());

    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");

    private final AccesALaPlanification acces;
    private final DepotProfils profils;

    public ConsulterMesProchainesVisites(SourcesDeLaPlanification sources, DepotProfils profils) {
        this.acces = new AccesALaPlanification(sources);
        this.profils = profils;
    }

    /**
     * Une visite à venir, telle que la personne peut la lire.
     *
     * @param jour       jour civil à l'heure de l'établissement, ISO-8601
     * @param vers       heure de début ramenée à la demi-heure, « HH:mm »
     * @param profession métier de l'intervenante assignée; absent tant que personne n'est assigné ou n'a rien déclaré
     * @param deplacee   l'heure a changé depuis la planification
     */
    public record ProchaineVisite(String identifiant, String jour, String vers, int dureeMinutes, String service,
                                  String mode, String profession, boolean deplacee, boolean annulee) {
    }

    @Journalise(ActeJournalise.CONSULTER_L_ESPACE_USAGER)
    public List<ProchaineVisite> pourLaPersonne(ContexteAutorisation contexte, IdentifiantUsager usager) {
        SourcesDeLaPlanification sources = acces.sources();
        sources.dossiers().portee().exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);
        Instant maintenant = sources.calendrier().horlogeDe(contexte.etablissement()).instant();
        List<OccurrenceDIntervention> aVenir = retenues(sources.interventions().deLUsager(contexte, usager).stream()
                .filter(occurrence -> occurrence.periode().fin().isAfter(maintenant))
                .filter(occurrence -> !occurrence.estSuspendue())
                .sorted(PAR_DEBUT).toList());
        if (aVenir.isEmpty()) {
            return List.of();
        }
        Map<UUID, InterventionPlanifiee> series = sources.interventions().interventions(contexte,
                aVenir.stream().map(OccurrenceDIntervention::intervention).collect(Collectors.toSet()));
        Function<OccurrenceDIntervention, String> profession = professions(contexte, aVenir);
        ZoneId fuseau = acces.fuseau(contexte);
        return aVenir.stream().filter(occurrence -> series.containsKey(occurrence.intervention()))
                .map(occurrence -> visite(contexte, occurrence, series.get(occurrence.intervention()), fuseau,
                        profession))
                .toList();
    }

    /**
     * Les {@link #AU_PLUS} premières visites prévues, et les annulées qui tombent avant la dernière d'entre elles (au
     * plus autant) : une annulation plus lointaine que la liste ne change rien à ce que la personne attend.
     */
    private static List<OccurrenceDIntervention> retenues(List<OccurrenceDIntervention> parDebut) {
        List<OccurrenceDIntervention> prevues = parDebut.stream()
                .filter(occurrence -> occurrence.annulationEventuelle().isEmpty()).limit(AU_PLUS).toList();
        Instant borne = prevues.size() < AU_PLUS ? Instant.MAX : prevues.getLast().periode().debut();
        List<OccurrenceDIntervention> annulees = parDebut.stream()
                .filter(occurrence -> occurrence.annulationEventuelle().isPresent())
                .filter(occurrence -> !occurrence.periode().debut().isAfter(borne)).limit(AU_PLUS).toList();
        return Stream.concat(prevues.stream(), annulees.stream()).sorted(PAR_DEBUT).toList();
    }

    private ProchaineVisite visite(ContexteAutorisation contexte, OccurrenceDIntervention occurrence,
                                   InterventionPlanifiee serie, ZoneId fuseau,
                                   Function<OccurrenceDIntervention, String> profession) {
        LocalDateTime debut = LocalDateTime.ofInstant(occurrence.periode().debut(), fuseau);
        LocalDateTime vers = debut.withMinute(debut.getMinute() < 30 ? 0 : 30);
        var caracteristiques = serie.caracteristiques();
        return new ProchaineVisite(occurrence.identifiant().toString(), debut.toLocalDate().toString(),
                HEURE.format(vers), (int) occurrence.periode().duree().toMinutes(),
                libelle(contexte, ReferentielsDeLOrganisation.SERVICE_OFFERT).apply(caracteristiques.service()),
                libelle(contexte, ReferentielsDeLaPlanification.MODE).apply(caracteristiques.mode()),
                profession.apply(occurrence), occurrence.deplacee(), occurrence.annulationEventuelle().isPresent());
    }

    private Function<IdentifiantValeur, String> libelle(
            ContexteAutorisation contexte, String type) {
        Referentiel referentiel = acces.sources().referentiels().referentiel(contexte.etablissement(), type);
        return valeur -> referentiel.valeur(valeur).libelles().francais();
    }

    /** Le métier du premier participant de chaque visite, les profils lus en une fois. */
    private Function<OccurrenceDIntervention, String> professions(ContexteAutorisation contexte,
                                                                 List<OccurrenceDIntervention> occurrences) {
        List<String> intervenants = occurrences.stream()
                .flatMap(occurrence -> occurrence.participants().stream().findFirst().stream())
                .map(Participant::intervenant).distinct().toList();
        if (intervenants.isEmpty()) {
            return occurrence -> null;
        }
        Referentiel metiers = acces.sources().referentiels().referentiel(contexte.etablissement(),
                ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION);
        Map<String, String> parIntervenant = profils.parIdentifiants(intervenants, contexte.etablissement()).stream()
                .flatMap(profil -> profil.libelleProfession(metiers)
                        .map(libelle -> Map.entry(profil.identifiantUtilisateur(), libelle)).stream())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (premier, second) -> premier));
        return occurrence -> occurrence.participants().stream().findFirst()
                .map(participant -> parIntervenant.get(participant.intervenant())).orElse(null);
    }
}
