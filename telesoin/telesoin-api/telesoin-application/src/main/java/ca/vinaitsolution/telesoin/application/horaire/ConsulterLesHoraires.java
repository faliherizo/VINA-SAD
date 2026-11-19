package ca.vinaitsolution.telesoin.application.horaire;

import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VueAbsence;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VueEquipe;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VueException;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VueHoraire;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VueIntervenant;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VueJourDEquipe;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VueMembreDuJour;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VuePortDAttache;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VueQuart;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VueSecteur;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VueSemaineDEquipe;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VueVersion;
import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.domain.horaire.Absence;
import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.CalculDeDisponibilite;
import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.ExceptionDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.HoraireType;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.horaire.ReferentielsDesHoraires;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lecture des horaires (critère 5.1 du Devis, ADR-0033) : son propre horaire et sa semaine, celui d'un
 * intervenant de ses équipes, et la semaine d'une équipe — une liste par jour, lisible sur un téléphone.
 *
 * <p>La semaine va du lundi au dimanche, au calendrier de l'établissement. L'horaire montre les
 * versions — en vigueur, à venir, remplacées —, puis les exceptions et absences depuis un mois : ce qui
 * est plus ancien a servi, et n'aide plus à planifier.
 */
public class ConsulterLesHoraires {

    /** Ce que l'écran remonte dans le passé : un mois d'exceptions et d'absences. */
    static final int JOURS_D_HISTORIQUE = 31;
    /** Ce qu'il montre à venir : un an d'exceptions et d'absences prévues. */
    static final int JOURS_A_VENIR = 366;

    private final AccesAuxHoraires acces;
    private final CalculerLesDisponibilites calcul;

    public ConsulterLesHoraires(SourcesDesHoraires sources) {
        this.acces = new AccesAuxHoraires(sources);
        this.calcul = new CalculerLesDisponibilites(sources);
    }

    /** Son propre horaire, et la semaine qui contient ce jour (aujourd'hui à défaut). */
    public VueHoraire monHoraire(ContexteAutorisation contexte, LocalDate semaine) {
        AccesAuxHoraires.exigerMonHoraire(contexte);
        return horaireDe(contexte, contexte.identifiantUtilisateur(), semaine);
    }

    /** L'horaire d'un intervenant de ses équipes. */
    public VueHoraire horaire(ContexteAutorisation contexte, String intervenant, LocalDate semaine) {
        acces.exigerLaLectureDe(contexte, intervenant);
        return horaireDe(contexte, intervenant.strip(), semaine);
    }

    /** Les intervenants que la personne peut lire : membres des équipes et intervenants attachés. */
    public List<VueIntervenant> intervenants(ContexteAutorisation contexte) {
        AccesAuxHoraires.exigerLaVueDEquipe(contexte);
        List<Equipe> equipes = acces.sources().organisation().equipes(contexte, null).stream()
                .filter(Equipe::estActive).toList();
        return acces.intervenantsConnus(contexte).stream()
                .filter(intervenant -> acces.couvre(contexte, AccesAuxHoraires.EQUIPE, intervenant))
                .map(intervenant -> new VueIntervenant(intervenant, equipes.stream()
                        .filter(equipe -> equipe.compte(intervenant)).map(Equipe::libelle).sorted().toList(),
                        portDAttache(contexte, intervenant)))
                .toList();
    }

    /** Les équipes actives dont la personne peut voir la semaine. */
    public List<VueEquipe> equipes(ContexteAutorisation contexte) {
        AccesAuxHoraires.exigerLaVueDEquipe(contexte);
        return acces.sources().organisation().equipes(contexte, null).stream().filter(Equipe::estActive)
                .filter(equipe -> acces.couvreLEquipe(contexte, AccesAuxHoraires.EQUIPE, equipe))
                .sorted(Comparator.comparing(Equipe::libelle))
                .map(equipe -> new VueEquipe(equipe.identifiant().valeur().toString(), equipe.libelle())).toList();
    }

    /** La semaine d'une équipe : pour chaque jour, chaque membre, son statut, ses heures et ses absences. */
    public VueSemaineDEquipe semaineDEquipe(ContexteAutorisation contexte, UUID identifiant, LocalDate semaine) {
        AccesAuxHoraires.exigerLaVueDEquipe(contexte);
        Equipe equipe = acces.equipe(contexte, identifiant, AccesAuxHoraires.EQUIPE);
        LocalDate lundi = lundi(contexte, semaine);
        Map<String, DisponibiliteEffective> disponibilites = calcul.de(contexte, new TreeSet<>(equipe.membres()),
                lundi, lundi.plusDays(6));
        MiseEnFormeDesHoraires forme = forme(contexte);
        List<VueJourDEquipe> jours = new ArrayList<>();
        for (LocalDate date = lundi; date.isBefore(lundi.plusDays(7)); date = date.plusDays(1)) {
            LocalDate jour = date;
            List<VueMembreDuJour> membres = disponibilites.values().stream().map(disponibilite -> {
                VuesDesHoraires.VueJour vue = forme.jour(jour, disponibilite);
                return new VueMembreDuJour(disponibilite.intervenant(), vue.statut(), vue.libelleStatut(),
                        vue.disponibles(), vue.absences());
            }).toList();
            int disponibles = (int) membres.stream().filter(membre -> !membre.disponibles().isEmpty()).count();
            jours.add(new VueJourDEquipe(jour, MiseEnFormeDesHoraires.libelleDuJour(jour), disponibles, membres));
        }
        return new VueSemaineDEquipe(new VueEquipe(equipe.identifiant().valeur().toString(), equipe.libelle()),
                acces.fuseau(contexte).getId(), lundi, lundi.plusDays(6), jours);
    }

    private VueHoraire horaireDe(ContexteAutorisation contexte, String intervenant, LocalDate semaine) {
        LocalDate aujourdHui = acces.aujourdHui(contexte);
        LocalDate lundi = lundi(contexte, semaine);
        ZoneId fuseau = acces.fuseau(contexte);
        LocalDate depuis = aujourdHui.minusDays(JOURS_D_HISTORIQUE);
        LocalDate jusquA = aujourdHui.plusDays(JOURS_A_VENIR);
        SourcesDesHoraires sources = acces.sources();
        List<HoraireType> versions = sources.horaires().versionsDe(contexte, intervenant);
        List<ExceptionDHoraire> exceptions = sources.exceptions().entre(contexte, List.of(intervenant),
                min(depuis, lundi.minusDays(1)), max(jusquA, lundi.plusDays(6)));
        List<Absence> absences = sources.absences().sur(contexte, List.of(intervenant),
                new Intervalle(min(depuis, lundi.minusDays(1)).atStartOfDay(fuseau).toInstant(),
                        max(jusquA, lundi.plusDays(7)).atStartOfDay(fuseau).toInstant()));
        DisponibiliteEffective semaineCalculee = CalculDeDisponibilite.calculer(
                new CalculDeDisponibilite.Donnees(intervenant, versions, exceptions, absences), fuseau, lundi,
                lundi.plusDays(6));
        Function<IdentifiantValeur, ValeurDeReferentiel> types = types(contexte);
        MiseEnFormeDesHoraires forme = new MiseEnFormeDesHoraires(fuseau, type -> types.apply(type).libelles().francais());
        Optional<HoraireType> enVigueur = HoraireType.enVigueurLe(versions, aujourdHui);
        Map<String, Territoire> territoires = sources.organisation().territoires(contexte).stream()
                .collect(Collectors.toMap(Territoire::code, Function.identity()));
        Intervalle recent = new Intervalle(depuis.atStartOfDay(fuseau).toInstant(),
                jusquA.atStartOfDay(fuseau).toInstant());
        return new VueHoraire(intervenant, portDAttache(contexte, intervenant), fuseau.getId(), lundi,
                MiseEnFormeDesHoraires.duree(semaineCalculee.dureePrevue()),
                MiseEnFormeDesHoraires.duree(semaineCalculee.dureeDisponible()),
                lundi.datesUntil(lundi.plusDays(7)).map(date -> forme.jour(date, semaineCalculee)).toList(),
                versions.stream().sorted(Comparator.comparingInt(HoraireType::version).reversed())
                        .map(version -> vueVersion(version, enVigueur, aujourdHui, version.secteurs().stream()
                                .map(territoires::get).filter(Objects::nonNull)
                                .toList()))
                        .toList(),
                exceptions.stream().filter(exception -> !exception.date().isBefore(depuis))
                        .sorted(Comparator.comparing(ExceptionDHoraire::date)).map(ConsulterLesHoraires::vueException)
                        .toList(),
                absences.stream().filter(absence -> absence.periode().chevauche(recent))
                        .sorted(Comparator.comparing(absence -> absence.periode().debut()))
                        .map(absence -> vueAbsence(absence, types, forme)).toList());
    }

    static VueVersion vueVersion(HoraireType version, Optional<HoraireType> enVigueur, LocalDate aujourdHui,
                                 List<Territoire> secteurs) {
        String statut;
        String libelle;
        if (enVigueur.filter(version::equals).isPresent()) {
            statut = "EN_VIGUEUR";
            libelle = "En vigueur";
        } else if (version.dateEffet().isAfter(aujourdHui)) {
            statut = "A_VENIR";
            libelle = "À venir";
        } else {
            statut = "REMPLACEE";
            libelle = "Remplacée";
        }
        return new VueVersion(version.identifiant().toString(), version.version(), version.dateEffet(), version.auteur(),
                version.consigneA(), statut, libelle,
                version.quarts().stream().map(quart -> new VueQuart(quart.jour().name(), quart.libelleDuJour(),
                        MiseEnFormeDesHoraires.plage(quart.plage()))).toList(),
                secteurs.stream().map(territoire -> new VueSecteur(territoire.code(), territoire.libelle(),
                        territoire.actif())).toList());
    }

    static VueException vueException(ExceptionDHoraire exception) {
        return new VueException(exception.identifiant().toString(), exception.date(),
                exception.plages().stream().map(MiseEnFormeDesHoraires::plage).toList(), exception.motif(),
                exception.auteur(), !exception.estActive(),
                exception.annulationEventuelle().map(Annulation::motif).orElse(null));
    }

    static VueAbsence vueAbsence(Absence absence, Function<IdentifiantValeur, ValeurDeReferentiel> types,
                                 MiseEnFormeDesHoraires forme) {
        return new VueAbsence(absence.identifiant().toString(), absence.intervenant(),
                VueChoix.de(types.apply(absence.type())), absence.periode().debut(), absence.periode().fin(),
                forme.periode(absence.periode()), absence.motif(), absence.declareePar(), !absence.estActive(),
                absence.annulationEventuelle().map(Annulation::motif).orElse(null));
    }

    private VuePortDAttache portDAttache(ContexteAutorisation contexte, String intervenant) {
        return acces.sources().ports().de(contexte, intervenant)
                .flatMap(port -> acces.sources().organisation().pointDeService(contexte, port.codeUnite()))
                .map(ConsulterLesHoraires::vuePort).orElse(null);
    }

    private static VuePortDAttache vuePort(PointDeService unite) {
        return new VuePortDAttache(unite.code(), unite.libelle(), unite.codeTerritoire());
    }

    private Function<IdentifiantValeur, ValeurDeReferentiel> types(ContexteAutorisation contexte) {
        return acces.sources().referentiels().resolveur(contexte.etablissement(), ReferentielsDesHoraires.TYPE_D_ABSENCE);
    }

    private MiseEnFormeDesHoraires forme(ContexteAutorisation contexte) {
        Function<IdentifiantValeur, ValeurDeReferentiel> types = types(contexte);
        return new MiseEnFormeDesHoraires(acces.fuseau(contexte), type -> types.apply(type).libelles().francais());
    }

    private LocalDate lundi(ContexteAutorisation contexte, LocalDate semaine) {
        LocalDate jour = semaine == null ? acces.aujourdHui(contexte) : semaine;
        return jour.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static LocalDate min(LocalDate premiere, LocalDate seconde) {
        return premiere.isBefore(seconde) ? premiere : seconde;
    }

    private static LocalDate max(LocalDate premiere, LocalDate seconde) {
        return premiere.isAfter(seconde) ? premiere : seconde;
    }
}
