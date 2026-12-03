package ca.vinaitsolution.telesoin.domain.bdd.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.planification.AcceptationDesConflits;
import ca.vinaitsolution.telesoin.domain.planification.AssignationEnConflit;
import ca.vinaitsolution.telesoin.domain.planification.Caracteristiques;
import ca.vinaitsolution.telesoin.domain.planification.CompetenceDIntervenant;
import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation;
import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation.Situation;
import ca.vinaitsolution.telesoin.domain.planification.Deplacement;
import ca.vinaitsolution.telesoin.domain.planification.EcheanceDeCompetence;
import ca.vinaitsolution.telesoin.domain.planification.EcheancesDesCompetences;
import ca.vinaitsolution.telesoin.domain.planification.Effectif;
import ca.vinaitsolution.telesoin.domain.planification.EtatDEcheance;
import ca.vinaitsolution.telesoin.domain.planification.FenetreHoraire;
import ca.vinaitsolution.telesoin.domain.planification.FrequenceDeRecurrence;
import ca.vinaitsolution.telesoin.domain.planification.GraviteDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.NatureDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.planification.RegleDeRecurrence;
import ca.vinaitsolution.telesoin.domain.planification.RegleDeTravail;
import ca.vinaitsolution.telesoin.domain.planification.ReglesDeTravail;
import ca.vinaitsolution.telesoin.domain.planification.TempsDeTravail;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Mais;
import io.cucumber.java.fr.Quand;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Étapes de « Récurrence bornée et conflits d'assignation » (US-405, CE-01 à CE-12), de « Dérogation tracée » (US-585,
 * déplacement consigné compris), de « Compétences à échéance » (US-582) et de
 * « Règles de travail » (US-583), sur le domaine seul.
 * Instants fixes : le domaine reçoit le temps, il ne le lit pas.
 */
public class EtapesDeLaRecurrenceEtDesConflits {

    private static final IdentifiantValeur PERMIS = new IdentifiantValeur(new UUID(4, 1));
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant NEUF_HEURES = Instant.parse("2026-11-24T14:00:00Z");
    private static final Intervalle VISITE = new Intervalle(NEUF_HEURES, NEUF_HEURES.plusSeconds(45 * 60));
    private static final Intervalle QUART = new Intervalle(NEUF_HEURES.minusSeconds(3600),
            NEUF_HEURES.plusSeconds(7 * 3600));

    private Caracteristiques caracteristiques;
    private LocalDate premierJour;
    private RegleDeRecurrence regle;
    private List<OccurrenceDIntervention> occurrences;
    private RuntimeException refus;

    private List<Intervalle> occupations = List.of();
    private List<Intervalle> disponibles = List.of(QUART);
    private Set<IdentifiantValeur> detenues = Set.of(PERMIS);
    private boolean permission = true;
    private List<String> consignesADeux = List.of();
    private int participants = 1;
    private List<Conflit> conflits;
    private Conflit aTrancher;
    private List<Conflit> acceptes;
    private boolean peutDeroger;
    private List<CompetenceDIntervenant> reconnues = List.of();
    private List<EcheanceDeCompetence> releve;
    private ReglesDeTravail reglesDeTravail = ReglesDeTravail.aucune();
    private final List<Intervalle> dejaPrevues = new java.util.ArrayList<>();
    private String motifDonne;
    private Deplacement deplacement;

    @Etantdonné("une visite de {int} minutes entre {word} et {word} à compter du {string}")
    public void uneVisite(int minutes, String debut, String fin, String jour) {
        IdentifiantValeur valeur = new IdentifiantValeur(new UUID(3, 1));
        caracteristiques = new Caracteristiques(valeur, valeur, valeur, "Domicile", Duration.ofMinutes(minutes),
                new FenetreHoraire(LocalTime.parse(debut), LocalTime.parse(fin)), Set.of());
        premierJour = LocalDate.parse(jour);
    }

    @Etantdonné("une récurrence chaque semaine le mardi et le vendredi pour {int} occurrences")
    public void hebdomadaire(int nombre) {
        regle = new RegleDeRecurrence(FrequenceDeRecurrence.HEBDOMADAIRE, 1,
                Set.of(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY), null, nombre);
    }

    @Etantdonné("une récurrence quotidienne jusqu'à {int} jours plus tard")
    public void quotidienneJusqua(int jours) {
        regle = new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, null, premierJour.plusDays(jours), null);
    }

    @Quand("une récurrence quotidienne sans fin est construite")
    public void sansFin() {
        refus = capturer(() -> new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, null, null, null));
    }

    @Quand("les occurrences sont matérialisées au fuseau {string}")
    public void materialiser(String fuseau) {
        AtomicLong compteur = new AtomicLong();
        InterventionPlanifiee intervention = new InterventionPlanifiee(new UUID(9, 9),
                IdentifiantEtablissement.capitaleNationale(), new IdentifiantEquipe(new UUID(1, 1)), Optional.empty(),
                caracteristiques, premierJour, Optional.of(regle), null, "pilote", NEUF_HEURES);
        refus = capturer(() -> occurrences = intervention.occurrences(ZoneId.of(fuseau),
                () -> new UUID(7, compteur.incrementAndGet())));
    }

    @Alors("les occurrences tombent les {string} à {word}")
    public void occurrencesAttendues(String jours, String heure) {
        assertThat(occurrences).extracting(occurrence -> occurrence.jour().toString())
                .containsExactlyElementsOf(Arrays.stream(jours.split(", ")).toList());
        assertThat(occurrences).allSatisfy(occurrence -> assertThat(LocalDateTime.ofInstant(
                occurrence.periode().debut(), ZoneId.of("America/Toronto")).toLocalTime())
                .isEqualTo(LocalTime.parse(heure)));
    }

    @Alors("elle est refusée avec le message {string}")
    public void refusee(String message) {
        assertThat(refus).isNotNull().hasMessageContaining(message);
    }

    @Etantdonné("une intervenante disponible, compétente, autorisée et libre")
    public void compatible() {
        occupations = List.of();
        disponibles = List.of(QUART);
        detenues = Set.of(PERMIS);
        permission = true;
        consignesADeux = List.of();
        participants = 1;
    }

    @Mais("son usager a la consigne {string}, d'une catégorie qui exige deux intervenants")
    public void consigneADeux(String consigne) {
        consignesADeux = List.of(consigne);
    }

    @Etantdonné("une autre intervenante est assignée avec elle")
    public void aDeux() {
        participants = 2;
    }

    @Quand("l'assignation est contrôlée selon une règle où la consigne à deux avertit")
    public void controlerConsigneADeuxAvertie() {
        controler(new RegleDesConflits(Map.of(NatureDeConflit.DEUX_INTERVENANTS_REQUIS,
                GraviteDeConflit.AVERTISSEMENT)));
    }

    @Alors("le conflit dit la consigne {string}")
    public void consigneDite(String consigne) {
        assertThat(conflits).singleElement().satisfies(conflit -> assertThat(conflit.consignes())
                .containsExactly(consigne));
    }

    @Mais("elle est déjà assignée à une visite qui chevauche")
    public void chevauche() {
        occupations = List.of(new Intervalle(NEUF_HEURES.plusSeconds(1800), NEUF_HEURES.plusSeconds(5400)));
    }

    @Mais("la visite tombe hors de ses heures disponibles")
    public void horsHoraire() {
        disponibles = List.of(new Intervalle(VISITE.fin(), QUART.fin()));
    }

    @Mais("il lui manque une compétence requise")
    public void sansCompetence() {
        detenues = Set.of();
    }

    @Mais("ses rôles connus ne lui permettent pas la visite")
    public void sansPermission() {
        permission = false;
    }

    @Quand("l'assignation est contrôlée selon la règle par défaut")
    public void controlerParDefaut() {
        controler(RegleDesConflits.parDefaut());
    }

    @Quand("l'assignation est contrôlée selon une règle où le chevauchement bloque")
    public void controlerChevauchementBloquant() {
        controler(new RegleDesConflits(Map.of(NatureDeConflit.CHEVAUCHEMENT, GraviteDeConflit.BLOCAGE)));
    }

    private void controler(RegleDesConflits regleDesConflits) {
        DisponibiliteEffective disponibilite = new DisponibiliteEffective("inf.a", QUART, List.of(QUART),
                disponibles, List.of());
        conflits = ControleDeLAssignation.controler(new Situation("inf.a", VISITE, occupations, disponibilite,
                detenues, Set.of(PERMIS), permission, new Effectif(participants, consignesADeux)), regleDesConflits);
    }

    @Alors("aucun conflit n'est relevé")
    public void aucunConflit() {
        assertThat(conflits).isEmpty();
    }

    @Alors("un seul conflit {word} de gravité {word} est relevé")
    public void unConflit(String nature, String gravite) {
        assertThat(conflits).singleElement().satisfies(conflit -> {
            assertThat(conflit.nature()).isEqualTo(NatureDeConflit.valueOf(nature));
            assertThat(conflit.gravite()).isEqualTo(GraviteDeConflit.valueOf(gravite));
        });
    }

    @Etantdonné("un avertissement de chevauchement")
    public void avertissement() {
        aTrancher = new Conflit("inf.a", NatureDeConflit.CHEVAUCHEMENT, GraviteDeConflit.AVERTISSEMENT,
                List.of(VISITE), Set.of());
    }

    @Etantdonné("un blocage pour compétence manquante")
    public void blocage() {
        aTrancher = new Conflit("inf.a", NatureDeConflit.COMPETENCE_MANQUANTE, GraviteDeConflit.BLOCAGE, List.of(),
                Set.of(PERMIS));
    }

    @Quand("la décision est prise sans motif")
    public void sansMotif() {
        refus = capturer(() -> acceptes = ControleDeLAssignation.trancher(List.of(aTrancher), (String) null));
    }

    @Quand("la décision est prise avec le motif {string}")
    public void avecMotif(String motif) {
        refus = capturer(() -> acceptes = ControleDeLAssignation.trancher(List.of(aTrancher), motif));
    }

    @Alors("l'assignation attend un motif, sans être bloquée")
    public void enAttente() {
        assertThat(refus).isInstanceOfSatisfying(AssignationEnConflit.class,
                attente -> assertThat(attente.estBloquee()).isFalse());
    }

    @Alors("l'avertissement est rendu pour être consigné")
    public void consigne() {
        assertThat(refus).isNull();
        assertThat(acceptes).containsExactly(aTrancher);
    }

    @Alors("l'assignation est bloquée")
    public void bloquee() {
        assertThat(refus).isInstanceOfSatisfying(AssignationEnConflit.class,
                bloque -> assertThat(bloque.estBloquee()).isTrue());
        assertThatThrownBy(() -> ControleDeLAssignation.trancher(List.of(aTrancher), (String) null))
                .isInstanceOf(AssignationEnConflit.class);
    }

    @Etantdonné("une personne qui n'a pas la permission de déroger")
    public void sansPermissionDeDeroger() {
        peutDeroger = false;
    }

    @Etantdonné("une personne qui a la permission de déroger")
    public void avecPermissionDeDeroger() {
        peutDeroger = true;
    }

    @Quand("elle demande la dérogation avec le motif {string}")
    public void deroger(String motif) {
        trancherAvec(new AcceptationDesConflits(motif, true, peutDeroger));
    }

    @Quand("elle demande la dérogation sans motif")
    public void derogerSansMotif() {
        trancherAvec(new AcceptationDesConflits(null, true, peutDeroger));
    }

    @Quand("elle tranche avec le motif {string} sans demander la dérogation")
    public void sansDemander(String motif) {
        trancherAvec(new AcceptationDesConflits(motif, false, peutDeroger));
    }

    private void trancherAvec(AcceptationDesConflits acceptation) {
        motifDonne = acceptation.motif();
        refus = capturer(() -> acceptes = ControleDeLAssignation.trancherSelon(List.of(aTrancher), acceptation));
    }

    @Alors("l'assignation est bloquée, sans dérogation possible")
    public void bloqueeSansDerogation() {
        assertThat(refus).isInstanceOfSatisfying(AssignationEnConflit.class, bloque -> {
            assertThat(bloque.estBloquee()).isTrue();
            assertThat(bloque.estDerogeable()).isFalse();
        });
    }

    @Alors("l'assignation est bloquée, et la dérogation lui est offerte")
    public void bloqueeDerogeable() {
        assertThat(refus).isInstanceOfSatisfying(AssignationEnConflit.class, bloque -> {
            assertThat(bloque.estBloquee()).isTrue();
            assertThat(bloque.estDerogeable()).isTrue();
        });
    }

    @Alors("le conflit est rendu pour être consigné avec sa gravité {word}")
    public void renduAvecSaGravite(String gravite) {
        assertThat(refus).isNull();
        assertThat(acceptes).singleElement().satisfies(conflit -> assertThat(conflit.gravite())
                .isEqualTo(GraviteDeConflit.valueOf(gravite)));
    }

    @Alors("le participant consigné avec ce motif est une dérogation")
    public void participantDerogation() {
        Participant participant = new Participant("inf.a", "pilote", NEUF_HEURES, motifDonne, acceptes);
        assertThat(participant.estUneDerogation()).isTrue();
        assertThat(participant.motifDAcceptation()).isEqualTo(motifDonne);
    }

    @Etantdonné("un blocage d'indisponibilité au déplacement")
    public void blocageAuDeplacement() {
        aTrancher = new Conflit("inf.a", NatureDeConflit.INDISPONIBILITE, GraviteDeConflit.BLOCAGE,
                List.of(VISITE), Set.of());
    }

    @Alors("le déplacement consigné garde le motif {string} et le conflit en gravité {word}")
    public void deplacementConsigne(String motif, String gravite) {
        assertThat(refus).isNull();
        deplacement = new Deplacement(VISITE, QUART, "pilote", NEUF_HEURES, motifDonne, acceptes);
        assertThat(deplacement.motifDAcceptation()).isEqualTo(motif);
        assertThat(deplacement.conflitsAcceptes()).singleElement().satisfies(conflit -> assertThat(conflit.gravite())
                .isEqualTo(GraviteDeConflit.valueOf(gravite)));
    }

    @Alors("ce déplacement est une dérogation")
    public void deplacementDerogation() {
        assertThat(deplacement.estUneDerogation()).isTrue();
    }

    @Quand("le déplacement est consigné sans motif avec ce conflit accepté")
    public void deplacementSansMotif() {
        refus = capturer(() -> deplacement = new Deplacement(VISITE, QUART, "pilote", NEUF_HEURES, null,
                List.of(aTrancher)));
    }

    @Alors("le déplacement est refusé : le motif est obligatoire")
    public void deplacementRefuse() {
        assertThat(refus).hasMessageContaining("le motif est obligatoire");
        assertThat(deplacement).isNull();
    }

    @Quand("un déplacement sans conflit est consigné avec le motif {string}")
    public void deplacementSansConflit(String motif) {
        deplacement = new Deplacement(VISITE, QUART, "pilote", NEUF_HEURES, motif, List.of());
    }

    @Alors("le déplacement est consigné sans motif, et ce n'est pas une dérogation")
    public void deplacementSansMotifGarde() {
        assertThat(deplacement.motifDAcceptation()).isNull();
        assertThat(deplacement.estUneDerogation()).isFalse();
    }

    @Etantdonné("une intervenante dont le permis est valide jusqu'au {string}")
    public void permisJusquau(String jour) {
        compatible();
        reconnues = List.of(reconnue(PERMIS, LocalDate.parse(jour)));
    }

    @Etantdonné("une intervenante dont le permis n'a pas de date de validité")
    public void permisSansDate() {
        compatible();
        reconnues = List.of(reconnue(PERMIS, null));
    }

    @Quand("l'assignation à une visite du {string} est contrôlée selon la règle par défaut")
    public void controlerLeJour(String jour) {
        controlerAuJour(LocalDate.parse(jour), RegleDesConflits.parDefaut());
    }

    @Quand("l'assignation à une visite du {string} est contrôlée selon une règle où la compétence échue bloque")
    public void controlerLeJourEchueBloquante(String jour) {
        controlerAuJour(LocalDate.parse(jour), new RegleDesConflits(Map.of(NatureDeConflit.COMPETENCE_ECHUE,
                GraviteDeConflit.BLOCAGE)));
    }

    /** Comme le contrôleur de l'application : les compétences reconnues, jugées au jour de l'occurrence. */
    private void controlerAuJour(LocalDate jour, RegleDesConflits regleDesConflits) {
        DisponibiliteEffective disponibilite = new DisponibiliteEffective("inf.a", QUART, List.of(QUART),
                disponibles, List.of());
        Set<IdentifiantValeur> valides = reconnues.stream().filter(competence -> competence.estValideLe(jour))
                .map(CompetenceDIntervenant::competence).collect(java.util.stream.Collectors.toSet());
        Set<IdentifiantValeur> echues = reconnues.stream().filter(competence -> !competence.estValideLe(jour))
                .map(CompetenceDIntervenant::competence).collect(java.util.stream.Collectors.toSet());
        conflits = ControleDeLAssignation.controler(new Situation("inf.a", VISITE, occupations, disponibilite,
                valides, Set.of(PERMIS), permission, new Effectif(participants, consignesADeux), echues),
                regleDesConflits);
    }

    @Etantdonné("des compétences valides jusqu'au {string}, au {string}, au {string} et une sans date")
    public void plusieursEcheances(String premiere, String deuxieme, String troisieme) {
        reconnues = List.of(reconnue(PERMIS, LocalDate.parse(premiere)),
                reconnue(new IdentifiantValeur(new UUID(4, 2)), LocalDate.parse(deuxieme)),
                reconnue(new IdentifiantValeur(new UUID(4, 3)), LocalDate.parse(troisieme)),
                reconnue(new IdentifiantValeur(new UUID(4, 4)), null));
    }

    @Quand("les échéances sont relevées le {string} sur {int} jours")
    public void relever(String jour, int jours) {
        List<CompetenceDIntervenant> lesReconnues = reconnues;
        refus = capturer(() -> releve = EcheancesDesCompetences.releve(lesReconnues, LocalDate.parse(jour), jours));
    }

    @Alors("le relevé compte {int} lignes")
    public void lignesDuReleve(int nombre) {
        assertThat(refus).isNull();
        assertThat(releve).hasSize(nombre);
    }

    @Alors("la ligne {int} est {string} à {int} jours")
    public void ligneDuReleve(int rang, String etat, int jours) {
        EcheanceDeCompetence ligne = releve.get(rang - 1);
        assertThat(ligne.etat()).isEqualTo(EtatDEcheance.valueOf(etat));
        assertThat(ligne.jours()).isEqualTo(jours);
    }

    @Alors("le relevé est refusé avec le message {string}")
    public void releveRefuse(String message) {
        assertThat(refus).isNotNull().hasMessageContaining(message);
    }

    @Quand("une compétence valide jusqu'au {string} est reconnue le {string}")
    public void reconnueDejaEchue(String jusquau, String le) {
        refus = capturer(() -> reconnues = List.of(new CompetenceDIntervenant(IdentifiantEtablissement
                .capitaleNationale(), "inf.a", PERMIS, "pilote", LocalDate.parse(le).atStartOfDay(ZoneId.of("UTC"))
                .toInstant(), Optional.of(LocalDate.parse(jusquau)))));
    }

    @Alors("elle n'est pas valide le {string}")
    public void pasValide(String jour) {
        assertThat(refus).isNull();
        assertThat(reconnues.getFirst().estValideLe(LocalDate.parse(jour))).isFalse();
    }

    @Etantdonné("aucune règle de travail")
    public void aucuneRegleDeTravail() {
        reglesDeTravail = ReglesDeTravail.aucune();
    }

    @Etantdonné("des règles de travail de {int} heures de repos, {int} heures par jour et {int} heures par semaine")
    public void reglesDeTravail(int repos, int parJour, int parSemaine) {
        reglesDeTravail = ReglesDeTravail.enHeures(repos, parJour, parSemaine);
    }

    @Quand("des règles de travail de {int} heures de repos sont construites")
    public void reglesNegatives(int repos) {
        refus = capturer(() -> ReglesDeTravail.enHeures(repos, 0, 0));
    }

    @Etantdonné("{int} heures déjà prévues le {string} à partir de {word}")
    public void heuresPrevues(int heures, String jour, String debut) {
        dejaPrevues.add(periode(jour, debut, heures * 60L));
    }

    @Etantdonné("{int} minutes déjà prévues le {string} à partir de {word}")
    public void minutesPrevues(int minutes, String jour, String debut) {
        dejaPrevues.add(periode(jour, debut, minutes));
    }

    @Etantdonné("{int} minutes déjà prévues chaque jour du {string} au {string} à partir de {word}")
    public void minutesChaqueJour(int minutes, String du, String au, String debut) {
        for (LocalDate jour = LocalDate.parse(du); !jour.isAfter(LocalDate.parse(au)); jour = jour.plusDays(1)) {
            dejaPrevues.add(periode(jour.toString(), debut, minutes));
        }
    }

    @Quand("une visite de {int} minutes le {string} à {word} est contrôlée")
    public void visiteControlee(int minutes, String jour, String debut) {
        controlerLeTravail(periode(jour, debut, minutes), RegleDesConflits.parDefaut());
    }

    @Quand("une visite de {int} minutes le {string} à {word} est contrôlée selon une règle où la règle de travail "
            + "bloque")
    public void visiteControleeBloquante(int minutes, String jour, String debut) {
        controlerLeTravail(periode(jour, debut, minutes), new RegleDesConflits(Map.of(NatureDeConflit.REGLE_DE_TRAVAIL,
                GraviteDeConflit.BLOCAGE)));
    }

    @Alors("l'écart est {string} de {int} minutes pour une limite de {int} minutes")
    public void ecartConstate(String regle, int constate, int limite) {
        assertThat(conflits).singleElement().satisfies(conflit -> assertThat(conflit.ecarts()).singleElement()
                .satisfies(ecart -> {
                    assertThat(ecart.regle()).isEqualTo(RegleDeTravail.valueOf(regle));
                    assertThat(ecart.constate()).isEqualTo(Duration.ofMinutes(constate));
                    assertThat(ecart.limite()).isEqualTo(Duration.ofMinutes(limite));
                }));
    }

    private void controlerLeTravail(Intervalle visite, RegleDesConflits regleDesConflits) {
        DisponibiliteEffective disponibilite = new DisponibiliteEffective("inf.a", visite, List.of(visite),
                List.of(visite), List.of());
        conflits = ControleDeLAssignation.controler(new Situation("inf.a", visite, List.of(), disponibilite,
                Set.of(), Set.of(), true, Effectif.seul(), Set.of(), new TempsDeTravail(dejaPrevues, TORONTO,
                reglesDeTravail)), regleDesConflits);
    }

    private static Intervalle periode(String jour, String debut, long minutes) {
        Instant depart = LocalDate.parse(jour).atTime(LocalTime.parse(debut)).atZone(TORONTO).toInstant();
        return new Intervalle(depart, depart.plus(Duration.ofMinutes(minutes)));
    }

    private static CompetenceDIntervenant reconnue(IdentifiantValeur competence, LocalDate jusquau) {
        return new CompetenceDIntervenant(IdentifiantEtablissement.capitaleNationale(), "inf.a", competence, "pilote",
                NEUF_HEURES, Optional.ofNullable(jusquau));
    }

    private static RuntimeException capturer(Runnable geste) {
        try {
            geste.run();
            return null;
        } catch (RuntimeException refus) {
            return refus;
        }
    }
}
