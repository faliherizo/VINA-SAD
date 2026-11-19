package ca.vinaitsolution.telesoin.application.horaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.HorairesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.application.horaire.GererLesAbsences.CommandeAbsence;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires.CommandeException;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires.CommandeHoraire;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires.CommandePause;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires.CommandePlage;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires.CommandeQuart;
import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.horaire.ReferentielsDesHoraires;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critère 5.1 — horaires, exceptions, absences et disponibilité, par permission et dans la portée des
 * équipes, au fuseau de l'établissement (America/Toronto). Aujourd'hui : lundi 23 novembre 2026.
 */
@DisplayName("Horaires, absences et disponibilités (critère 5.1)")
class HorairesApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 23);
    private static final String GERER = "horaires.horaires.gerer";
    private static final String EQUIPE = "horaires.equipe.consulter";

    private final ContexteAutorisation pilote = en("pilote", Role.ROLE_TS_PILOTAGE);
    private final ContexteAutorisation infA = en("inf.a", Role.ROLE_TS_INTERVENANT);
    private final ContexteAutorisation parc = en("parc", Role.ROLE_TS_PARC);
    private final ContexteAutorisation piloteDEquipe = pilote.avecPermissions(Set.of(GERER, EQUIPE,
            "horaires.mon-horaire.consulter", "horaires.absences.declarer")).avecPortee(Set.of(GERER, EQUIPE));

    private ReferentielsDEssai referentiels;
    private GererLesHoraires horaires;
    private GererLesAbsences absences;
    private ConsulterLesHoraires consulter;
    private CalculerLesDisponibilites disponibilites;
    private UUID equipeSad;
    private UUID autreEquipe;
    private UUID maladie;

    private static ContexteAutorisation en(String identifiant, Role role) {
        return new ContexteAutorisation(identifiant, ICI, Set.of(), EnumSet.of(role));
    }

    @BeforeEach
    void preparer() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        SocleOrganisationnelEnMemoire.Ports ports = new SocleOrganisationnelEnMemoire.Ports();
        referentiels = new ReferentielsDEssai();
        organisation.enregistrerTerritoire(new Territoire("HAUTE-GASPESIE", ICI, "La Haute-Gaspésie"));
        organisation.enregistrerTerritoire(new Territoire("ANCIEN", ICI, "Ancien secteur").desactive());
        organisation.enregistrerPointDeService(new PointDeService("UNITE-1", ICI, "HAUTE-GASPESIE", "CLSC de Sainte-Anne",
                null));
        equipeSad = UUID.randomUUID();
        autreEquipe = UUID.randomUUID();
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(equipeSad), ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "inf.b", "pilote")));
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(autreEquipe), ICI, "UNITE-1", "Nuit",
                Set.of("inf.c")));
        ports.enregistrer(new PortDAttache(ICI, "inf.a", "UNITE-1"));
        ports.enregistrer(new PortDAttache(ICI, "inf.d", "UNITE-1"));
        AtomicLong compteur = new AtomicLong();
        SourcesDesHoraires sources = new SourcesDesHoraires(new HorairesEnMemoire.Horaires(),
                new HorairesEnMemoire.Exceptions(), new HorairesEnMemoire.Absences(), organisation, ports,
                referentiels.consultation(), etablissement -> Clock.fixed(MAINTENANT, TORONTO),
                () -> new UUID(0xE1, compteur.incrementAndGet()));
        horaires = new GererLesHoraires(sources);
        absences = new GererLesAbsences(sources);
        consulter = new ConsulterLesHoraires(sources);
        disponibilites = new CalculerLesDisponibilites(sources);
        maladie = referentiels.valeur(ICI, ReferentielsDesHoraires.TYPE_D_ABSENCE, "MALADIE");
    }

    private static CommandeQuart quart(DayOfWeek jour, String debut, String fin, CommandePause... pauses) {
        return new CommandeQuart(jour, LocalTime.parse(debut), LocalTime.parse(fin), List.of(pauses));
    }

    private static CommandeHoraire semaineDeJour(LocalDate effet, List<String> secteurs) {
        CommandePause diner = new CommandePause(LocalTime.of(12, 0), LocalTime.of(12, 30));
        return new CommandeHoraire(effet, List.of(quart(DayOfWeek.MONDAY, "08:00", "16:00", diner),
                quart(DayOfWeek.TUESDAY, "08:00", "16:00", diner), quart(DayOfWeek.WEDNESDAY, "08:00", "16:00", diner),
                quart(DayOfWeek.THURSDAY, "08:00", "16:00", diner), quart(DayOfWeek.FRIDAY, "08:00", "16:00", diner)),
                secteurs);
    }

    private CommandeAbsence absence(String debut, String fin) {
        return new CommandeAbsence(maladie, LocalDateTime.parse(debut), LocalDateTime.parse(fin), "Rendez-vous");
    }

    @Nested
    @DisplayName("Horaire type")
    class HoraireType {

        @Test
        @DisplayName("une version datée, ses quarts, sa pause et ses secteurs; la semaine se lit jour par jour")
        void fixerEtLire() {
            VuesDesHoraires.VueVersion version = horaires.fixerLHoraire(pilote, "inf.a",
                    semaineDeJour(LUNDI, List.of("haute-gaspesie")));
            assertThat(version.version()).isEqualTo(1);
            assertThat(version.statut()).as("datée d'aujourd'hui : en vigueur dès l'inscription").isEqualTo("EN_VIGUEUR");
            assertThat(version.secteurs()).extracting(VuesDesHoraires.VueSecteur::code).containsExactly("HAUTE-GASPESIE");
            assertThat(version.quarts().getFirst().libelleJour()).isEqualTo("lundi");
            assertThat(version.quarts().getFirst().plage().pauses()).containsExactly(
                    new VuesDesHoraires.VuePause("12:00", "12:30"));
            horaires.fixerLHoraire(pilote, "inf.a", new CommandeHoraire(LUNDI.plusDays(7),
                    List.of(quart(DayOfWeek.SUNDAY, "22:00", "06:00")), null));

            VuesDesHoraires.VueHoraire horaire = consulter.horaire(pilote, "inf.a", LUNDI.plusDays(3));

            assertThat(horaire.semaine()).as("la semaine commence le lundi").isEqualTo(LUNDI);
            assertThat(horaire.fuseau()).isEqualTo("America/Toronto");
            assertThat(horaire.portDAttache()).isEqualTo(new VuesDesHoraires.VuePortDAttache("UNITE-1",
                    "CLSC de Sainte-Anne", "HAUTE-GASPESIE"));
            assertThat(horaire.versions()).extracting(VuesDesHoraires.VueVersion::statut)
                    .containsExactly("A_VENIR", "EN_VIGUEUR");
            assertThat(horaire.versions().getFirst().quarts().getFirst().plage().finLeLendemain()).isTrue();
            assertThat(horaire.heuresPrevues()).isEqualTo("37 h 30");
            assertThat(horaire.jours()).hasSize(7);
            assertThat(horaire.jours().getFirst()).satisfies(lundi -> {
                assertThat(lundi.libelle()).isEqualTo("lundi 23 novembre");
                assertThat(lundi.statut()).isEqualTo(VuesDesHoraires.DISPONIBLE);
                assertThat(lundi.libelleStatut()).isEqualTo("Disponible");
                assertThat(lundi.disponibles()).containsExactly(new VuesDesHoraires.VuePeriode("08:00", "12:00"),
                        new VuesDesHoraires.VuePeriode("12:30", "16:00"));
            });
            assertThat(horaire.jours().get(5).statut()).isEqualTo(VuesDesHoraires.AUCUN_QUART);
            assertThat(horaire.jours().get(5).libelleStatut()).isEqualTo("Aucun quart prévu");
            VuesDesHoraires.VueHoraire suivante = consulter.horaire(pilote, "inf.a", LUNDI.plusDays(7));
            assertThat(suivante.jours().getLast().disponibles()).as("le quart du dimanche soir finit à minuit ce jour-là")
                    .containsExactly(new VuesDesHoraires.VuePeriode("22:00", "24:00"));
        }

        @Test
        @DisplayName("une version remplacée reste lisible, marquée comme telle")
        void remplacee() {
            horaires.fixerLHoraire(pilote, "inf.a", semaineDeJour(LUNDI, List.of()));
            horaires.fixerLHoraire(pilote, "inf.a", semaineDeJour(LUNDI, List.of()));

            assertThat(consulter.horaire(pilote, "inf.a", null).versions()).extracting(VuesDesHoraires.VueVersion::statut)
                    .containsExactly("EN_VIGUEUR", "REMPLACEE");
        }

        @Test
        @DisplayName("pas de rétroactivité, ni de secteur inconnu ou désactivé, ni de commande vide")
        void refus() {
            assertThatThrownBy(() -> horaires.fixerLHoraire(pilote, "inf.a", semaineDeJour(LUNDI.minusDays(1), List.of())))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rétroactivement");
            assertThatThrownBy(() -> horaires.fixerLHoraire(pilote, "inf.a", semaineDeJour(LUNDI, List.of("NULLE-PART"))))
                    .hasMessageContaining("n'est pas un territoire");
            java.util.List<String> sansCode = new java.util.ArrayList<>();
            sansCode.add(null);
            assertThatThrownBy(() -> horaires.fixerLHoraire(pilote, "inf.a", semaineDeJour(LUNDI, sansCode)))
                    .hasMessageContaining("n'est pas un territoire");
            assertThatThrownBy(() -> horaires.fixerLHoraire(pilote, "inf.a", semaineDeJour(LUNDI, List.of("ANCIEN"))))
                    .hasMessageContaining("désactivé");
            assertThatThrownBy(() -> horaires.fixerLHoraire(pilote, "inf.a", null)).hasMessageContaining("date d'effet");
            assertThat(horaires.fixerLHoraire(pilote, "inf.a", new CommandeHoraire(LUNDI, null, null)).quarts())
                    .as("un horaire sans quart est permis").isEmpty();
        }

        @Test
        @DisplayName("refus par défaut : permission, intervenant connu, portée d'équipe")
        void droits() {
            CommandeHoraire commande = semaineDeJour(LUNDI, List.of());
            assertThatThrownBy(() -> horaires.fixerLHoraire(infA, "inf.a", commande)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> horaires.fixerLHoraire(parc, "inf.a", commande)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> horaires.fixerLHoraire(pilote, "inconnu", commande))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> horaires.fixerLHoraire(pilote, null, commande))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> horaires.fixerLHoraire(piloteDEquipe, "inf.c", commande))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("aucune de vos équipes");
            assertThat(horaires.fixerLHoraire(piloteDEquipe, "inf.b", commande).version()).isEqualTo(1);
            assertThat(horaires.fixerLHoraire(pilote, "inf.d", commande).version())
                    .as("attaché à une unité sans équipe : connu").isEqualTo(1);
            assertThatThrownBy(() -> consulter.horaire(infA, "inf.b", null)).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Exceptions")
    class Exceptions {

        @Test
        @DisplayName("un jour non travaillé, puis annulé : la journée redevient disponible")
        void jourNonTravaille() {
            horaires.fixerLHoraire(pilote, "inf.a", semaineDeJour(LUNDI, List.of()));
            VuesDesHoraires.VueException conge = horaires.prevoirUneException(pilote, "inf.a",
                    new CommandeException(LUNDI.plusDays(1), null, "Échange de quart"));
            horaires.prevoirUneException(pilote, "inf.a", new CommandeException(LUNDI.plusDays(2),
                    List.of(new CommandePlage(LocalTime.of(6, 0), LocalTime.of(10, 0))), "Formation"));

            VuesDesHoraires.VueHoraire avant = consulter.horaire(pilote, "inf.a", LUNDI);
            assertThat(avant.jours().get(1).statut()).isEqualTo(VuesDesHoraires.AUCUN_QUART);
            assertThat(avant.jours().get(2).disponibles()).containsExactly(new VuesDesHoraires.VuePeriode("06:00", "10:00"));
            assertThat(avant.exceptions()).hasSize(2);
            assertThatThrownBy(() -> horaires.prevoirUneException(pilote, "inf.a",
                    new CommandeException(LUNDI.plusDays(1), null, "Encore"))).hasMessageContaining("déjà prévue");

            VuesDesHoraires.VueException annulee = horaires.annulerUneException(pilote, conge.identifiant(), "Remis");
            assertThat(annulee.annulee()).isTrue();
            assertThat(annulee.motifAnnulation()).isEqualTo("Remis");
            assertThat(consulter.horaire(pilote, "inf.a", LUNDI).jours().get(1).statut())
                    .isEqualTo(VuesDesHoraires.DISPONIBLE);
            assertThatThrownBy(() -> horaires.annulerUneException(pilote, conge.identifiant(), "Encore"))
                    .hasMessageContaining("déjà annulée");
            assertThat(horaires.prevoirUneException(pilote, "inf.a", new CommandeException(LUNDI.plusDays(1), null,
                    "Nouvel échange")).annulee()).as("une fois l'autre annulée, une nouvelle se prévoit").isFalse();
        }

        @Test
        @DisplayName("refus : jour passé, commande vide, exception introuvable ou hors de la portée")
        void refus() {
            assertThatThrownBy(() -> horaires.prevoirUneException(pilote, "inf.a",
                    new CommandeException(LUNDI.minusDays(1), null, "m"))).hasMessageContaining("jour passé");
            assertThatThrownBy(() -> horaires.prevoirUneException(pilote, "inf.a", null)).hasMessageContaining("motif");
            assertThatThrownBy(() -> horaires.annulerUneException(pilote, "pas-un-uuid", "m"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> horaires.annulerUneException(pilote, UUID.randomUUID().toString(), "m"))
                    .isInstanceOf(RessourceIntrouvable.class);
            VuesDesHoraires.VueException nuit = horaires.prevoirUneException(pilote, "inf.c",
                    new CommandeException(LUNDI, null, "Congé"));
            assertThatThrownBy(() -> horaires.annulerUneException(piloteDEquipe, nuit.identifiant(), "m"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> horaires.annulerUneException(infA, nuit.identifiant(), "m"))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Absences")
    class Absences {

        @Test
        @DisplayName("l'intervenant déclare son absence partielle : la journée est disponible en partie")
        void absencePartielle() {
            horaires.fixerLHoraire(pilote, "inf.a", semaineDeJour(LUNDI, List.of()));

            VuesDesHoraires.VueAbsence declaree = absences.declarerMonAbsence(infA,
                    absence("2026-11-24T13:00", "2026-11-24T15:00"));

            assertThat(declaree.intervenant()).isEqualTo("inf.a");
            assertThat(declaree.declareePar()).isEqualTo("inf.a");
            assertThat(declaree.type().libelle()).isEqualTo("Maladie");
            assertThat(declaree.periode()).isEqualTo("2026-11-24 13:00 → 2026-11-24 15:00");
            VuesDesHoraires.VueHoraire mien = consulter.monHoraire(infA, null);
            assertThat(mien.jours().get(1)).satisfies(mardi -> {
                assertThat(mardi.statut()).isEqualTo(VuesDesHoraires.PARTIEL);
                assertThat(mardi.libelleStatut()).isEqualTo("Disponible en partie");
                assertThat(mardi.absences()).containsExactly(new VuesDesHoraires.VueAbsenceDuJour("Maladie", "13:00",
                        "15:00"));
            });
            assertThat(mien.heuresDisponibles()).isEqualTo("35 h 30");
            assertThat(mien.absences()).hasSize(1);
            assertThatThrownBy(() -> absences.declarerMonAbsence(infA, absence("2026-11-24T14:00", "2026-11-24T16:00")))
                    .hasMessageContaining("couvre déjà");

            VuesDesHoraires.VueAbsence annulee = absences.annuler(infA, declaree.identifiant(), "Rendez-vous déplacé");
            assertThat(annulee.annulee()).isTrue();
            assertThat(annulee.motifAnnulation()).isEqualTo("Rendez-vous déplacé");
            assertThat(consulter.monHoraire(infA, LUNDI).jours().get(1).statut()).isEqualTo(VuesDesHoraires.DISPONIBLE);
            assertThat(absences.declarerMonAbsence(infA, absence("2026-11-24T14:00", "2026-11-24T16:00")).annulee())
                    .as("l'absence annulée ne bloque plus").isFalse();
        }

        @Test
        @DisplayName("le pilotage déclare une journée entière; un jour sans quart avec une absence est « Absent »")
        void journeeEntiere() {
            horaires.fixerLHoraire(pilote, "inf.b", semaineDeJour(LUNDI, List.of()));
            absences.declarer(pilote, "inf.b", absence("2026-11-25T00:00", "2026-11-26T00:00"));
            absences.declarer(pilote, "inf.b", absence("2026-11-28T00:00", "2026-11-29T00:00"));

            VuesDesHoraires.VueHoraire horaire = consulter.horaire(pilote, "inf.b", LUNDI);

            assertThat(horaire.jours().get(2).statut()).isEqualTo(VuesDesHoraires.ABSENT);
            assertThat(horaire.jours().get(2).libelleStatut()).isEqualTo("Absent");
            assertThat(horaire.jours().get(2).absences().getFirst().fin()).isEqualTo("24:00");
            assertThat(horaire.jours().get(5).statut()).isEqualTo(VuesDesHoraires.ABSENT);
        }

        @Test
        @DisplayName("refus : sans permission, l'absence d'un collègue, une période vide, un type absent")
        void refus() {
            VuesDesHoraires.VueAbsence deB = absences.declarer(pilote, "inf.b", absence("2026-11-24T08:00",
                    "2026-11-24T09:00"));
            assertThatThrownBy(() -> absences.annuler(infA, deB.identifiant(), "m")).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> absences.declarer(infA, "inf.b", absence("2026-11-25T08:00", "2026-11-25T09:00")))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> absences.declarerMonAbsence(parc, absence("2026-11-25T08:00", "2026-11-25T09:00")))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> absences.declarerMonAbsence(infA, null)).hasMessageContaining("début et une fin");
            assertThatThrownBy(() -> absences.declarerMonAbsence(infA, new CommandeAbsence(maladie,
                    LocalDateTime.parse("2026-11-25T08:00"), null, null))).hasMessageContaining("début et une fin");
            assertThatThrownBy(() -> absences.declarerMonAbsence(infA, new CommandeAbsence(maladie, null,
                    LocalDateTime.parse("2026-11-25T08:00"), null))).hasMessageContaining("début et une fin");
            assertThatThrownBy(() -> absences.declarerMonAbsence(infA, new CommandeAbsence(null,
                    LocalDateTime.parse("2026-11-25T08:00"), LocalDateTime.parse("2026-11-25T09:00"), null)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> absences.declarerMonAbsence(infA, absence("2026-11-25T09:00", "2026-11-25T08:00")))
                    .hasMessageContaining("finit après son début");
            assertThatThrownBy(() -> absences.annuler(pilote, "x", "m")).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> absences.annuler(pilote, UUID.randomUUID().toString(), "m"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThat(absences.annuler(pilote, deB.identifiant(), "Erreur de saisie").annulee())
                    .as("le pilotage annule celle de son équipe").isTrue();
        }

        @Test
        @DisplayName("sans la déclaration, sa propre absence s'annule seulement par qui gère les horaires")
        void annulerSansDeclaration() {
            VuesDesHoraires.VueAbsence sienne = absences.declarerMonAbsence(pilote, absence("2026-11-24T08:00",
                    "2026-11-24T09:00"));
            ContexteAutorisation sansDeclaration = pilote.avecPermissions(Set.of(GERER));
            assertThat(absences.annuler(sansDeclaration, sienne.identifiant(), "Erreur").annulee()).isTrue();
        }
    }

    @Nested
    @DisplayName("Lectures d'équipe et disponibilité offerte à la planification")
    class Lectures {

        @Test
        @DisplayName("intervenants et équipes, dans la portée de la personne")
        void intervenantsEtEquipes() {
            assertThat(consulter.intervenants(pilote)).extracting(VuesDesHoraires.VueIntervenant::identifiant)
                    .containsExactly("inf.a", "inf.b", "inf.c", "inf.d", "pilote");
            assertThat(consulter.intervenants(pilote).getFirst().equipes()).containsExactly("Équipe SAD");
            assertThat(consulter.intervenants(pilote).get(2).portDAttache()).isNull();
            assertThat(consulter.intervenants(piloteDEquipe)).extracting(VuesDesHoraires.VueIntervenant::identifiant)
                    .containsExactly("inf.a", "inf.b", "pilote");
            assertThat(consulter.equipes(pilote)).extracting(VuesDesHoraires.VueEquipe::libelle)
                    .containsExactly("Nuit", "Équipe SAD");
            assertThat(consulter.equipes(piloteDEquipe)).extracting(VuesDesHoraires.VueEquipe::libelle)
                    .containsExactly("Équipe SAD");
            assertThatThrownBy(() -> consulter.intervenants(infA)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> consulter.equipes(infA)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> consulter.monHoraire(parc, null)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("la semaine d'une équipe : une liste par jour, un statut écrit par membre")
        void semaineDEquipe() {
            horaires.fixerLHoraire(pilote, "inf.a", semaineDeJour(LUNDI, List.of()));
            absences.declarer(pilote, "inf.a", absence("2026-11-23T13:00", "2026-11-23T14:00"));

            VuesDesHoraires.VueSemaineDEquipe semaine = consulter.semaineDEquipe(pilote, equipeSad, LUNDI.plusDays(4));

            assertThat(semaine.equipe().libelle()).isEqualTo("Équipe SAD");
            assertThat(semaine.du()).isEqualTo(LUNDI);
            assertThat(semaine.au()).isEqualTo(LUNDI.plusDays(6));
            assertThat(semaine.fuseau()).isEqualTo("America/Toronto");
            assertThat(semaine.jours()).hasSize(7);
            VuesDesHoraires.VueJourDEquipe lundi = semaine.jours().getFirst();
            assertThat(lundi.libelle()).isEqualTo("lundi 23 novembre");
            assertThat(lundi.disponibles()).isEqualTo(1);
            assertThat(lundi.membres()).extracting(VuesDesHoraires.VueMembreDuJour::intervenant)
                    .containsExactly("inf.a", "inf.b", "pilote");
            assertThat(lundi.membres().getFirst().statut()).isEqualTo(VuesDesHoraires.PARTIEL);
            assertThat(lundi.membres().get(1).statut()).isEqualTo(VuesDesHoraires.AUCUN_QUART);
            assertThat(consulter.semaineDEquipe(piloteDEquipe, equipeSad, null).jours()).hasSize(7);
            assertThatThrownBy(() -> consulter.semaineDEquipe(piloteDEquipe, autreEquipe, null))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> consulter.semaineDEquipe(pilote, UUID.randomUUID(), null))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("le port offert à la planification : couverture, manques et absences d'une visite")
        void portDeDisponibilite() {
            horaires.fixerLHoraire(pilote, "inf.a", semaineDeJour(LUNDI, List.of()));
            absences.declarerMonAbsence(infA, absence("2026-11-24T13:00", "2026-11-24T15:00"));
            Intervalle visite = new Intervalle(LocalDateTime.parse("2026-11-24T14:00").atZone(TORONTO).toInstant(),
                    LocalDateTime.parse("2026-11-24T15:30").atZone(TORONTO).toInstant());

            DisponibiliteEffective mardi = disponibilites.sur(pilote, "inf.a", visite);

            assertThat(mardi.couvre(visite)).isFalse();
            assertThat(mardi.absencesSur(visite)).hasSize(1);
            assertThat(disponibilites.de(pilote, "inf.a", LUNDI, LUNDI).couvre(new Intervalle(
                    LocalDateTime.parse("2026-11-23T09:00").atZone(TORONTO).toInstant(),
                    LocalDateTime.parse("2026-11-23T10:00").atZone(TORONTO).toInstant()))).isTrue();
            assertThat(disponibilites.de(pilote, Set.of("inf.a", "inconnu"), LUNDI, LUNDI).get("inconnu").prevues())
                    .as("un intervenant sans horaire n'a rien de prévu").isEmpty();
            assertThatThrownBy(() -> disponibilites.de(pilote, "inf.a", LUNDI, LUNDI.plusDays(92)))
                    .hasMessageContaining("92 jours");
            assertThatThrownBy(() -> disponibilites.de(pilote, "inf.a", null, LUNDI)).hasMessageContaining("92 jours");
            assertThatThrownBy(() -> disponibilites.de(pilote, "inf.a", LUNDI, null)).hasMessageContaining("92 jours");
            assertThatThrownBy(() -> disponibilites.de(pilote, "inf.a", LUNDI, LUNDI.minusDays(1)))
                    .hasMessageContaining("92 jours");
        }

        @Test
        @DisplayName("changement d'heure : la semaine du 1er novembre 2026 compte un quart de nuit de 9 h")
        void changementDHeure() {
            LocalDate dansLePasse = LocalDate.of(2026, 10, 26);
            SourcesDesHoraires sources = new SourcesDesHoraires(new HorairesEnMemoire.Horaires(),
                    new HorairesEnMemoire.Exceptions(), new HorairesEnMemoire.Absences(), new DepotsEnMemoire.Organisation(),
                    new SocleOrganisationnelEnMemoire.Ports(), referentiels.consultation(),
                    etablissement -> Clock.fixed(Instant.parse("2026-10-20T12:00:00Z"), TORONTO), UUID::randomUUID);
            sources.ports().enregistrer(new PortDAttache(ICI, "inf.n", "UNITE-1"));
            new GererLesHoraires(sources).fixerLHoraire(pilote, "inf.n", new CommandeHoraire(dansLePasse,
                    List.of(quart(DayOfWeek.SATURDAY, "22:00", "06:00")), List.of()));

            VuesDesHoraires.VueHoraire horaire = new ConsulterLesHoraires(sources).horaire(pilote, "inf.n", dansLePasse);

            assertThat(horaire.heuresPrevues()).isEqualTo("9 h 00");
            assertThat(horaire.jours().getLast().disponibles()).containsExactly(new VuesDesHoraires.VuePeriode("00:00",
                    "06:00"));
        }
    }
}
