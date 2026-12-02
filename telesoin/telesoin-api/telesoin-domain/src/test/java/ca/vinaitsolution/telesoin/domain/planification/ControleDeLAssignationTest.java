package ca.vinaitsolution.telesoin.domain.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective.AbsenceSurLaPeriode;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation.Situation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critère 5.3 — à l'assignation, les chevauchements, indisponibilités, compétences et permissions
 * manquantes sont relevés; chacun avertit ou bloque selon la règle de l'établissement, et un avertissement
 * accepté l'est avec un motif.
 */
@DisplayName("Contrôles à l'assignation (critère 5.3)")
class ControleDeLAssignationTest {

    private static final Instant NEUF_HEURES = Instant.parse("2026-11-24T14:00:00Z");
    private static final Intervalle VISITE = new Intervalle(NEUF_HEURES, NEUF_HEURES.plusSeconds(3600));
    private static final Intervalle QUART = new Intervalle(NEUF_HEURES.minusSeconds(3600),
            NEUF_HEURES.plusSeconds(7 * 3600));
    private static final IdentifiantValeur PERMIS = new IdentifiantValeur(new UUID(4, 1));
    private static final IdentifiantValeur ANGLAIS = new IdentifiantValeur(new UUID(4, 2));
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");

    private static DisponibiliteEffective disponible(Intervalle... plages) {
        return new DisponibiliteEffective("inf.a", QUART, List.of(QUART), List.of(plages), List.of());
    }

    private static Situation situation(List<Intervalle> occupations, DisponibiliteEffective disponibilite,
                                       Set<IdentifiantValeur> detenues, boolean permission) {
        return new Situation("inf.a", VISITE, occupations, disponibilite, detenues, Set.of(PERMIS, ANGLAIS),
                permission, Effectif.seul());
    }

    private static Situation chezUnUsagerAvecConsigne(Effectif effectif) {
        return new Situation("inf.a", VISITE, List.of(), disponible(QUART), Set.of(PERMIS, ANGLAIS),
                Set.of(PERMIS, ANGLAIS), true, effectif);
    }

    private static final String A_DEUX = "Intervention à deux : chien agressif, toujours entrer à deux";

    @Nested
    @DisplayName("Contrôles")
    class Controles {

        @Test
        @DisplayName("disponible, compétent, autorisé, libre : aucun conflit")
        void compatible() {
            List<Intervalle> ailleurs = List.of(new Intervalle(VISITE.fin(), VISITE.fin().plusSeconds(1800)));
            assertThat(ControleDeLAssignation.controler(situation(ailleurs, disponible(QUART), Set.of(PERMIS, ANGLAIS),
                    true), RegleDesConflits.parDefaut())).isEmpty();
        }

        @Test
        @DisplayName("les quatre conflits, dans l'ordre des natures, avec leurs preuves et la gravité par défaut")
        void tousLesConflits() {
            Intervalle chevauchee = new Intervalle(NEUF_HEURES.plusSeconds(1800), NEUF_HEURES.plusSeconds(5400));
            Intervalle avant = new Intervalle(NEUF_HEURES.minusSeconds(1800), NEUF_HEURES.plusSeconds(600));
            Intervalle disponibleEnPartie = new Intervalle(NEUF_HEURES.plusSeconds(1800), QUART.fin());
            List<Conflit> conflits = ControleDeLAssignation.controler(situation(List.of(chevauchee, avant),
                    disponible(disponibleEnPartie), Set.of(PERMIS), false), RegleDesConflits.parDefaut());
            assertThat(conflits).extracting(Conflit::nature).containsExactly(NatureDeConflit.CHEVAUCHEMENT,
                    NatureDeConflit.INDISPONIBILITE, NatureDeConflit.COMPETENCE_MANQUANTE,
                    NatureDeConflit.PERMISSION_MANQUANTE);
            assertThat(conflits.get(0).periodes()).as("par début croissant").containsExactly(avant, chevauchee);
            assertThat(conflits.get(1).periodes()).containsExactly(new Intervalle(NEUF_HEURES,
                    NEUF_HEURES.plusSeconds(1800)));
            assertThat(conflits.get(2).competences()).containsExactly(ANGLAIS);
            assertThat(conflits).extracting(Conflit::gravite).containsExactly(GraviteDeConflit.AVERTISSEMENT,
                    GraviteDeConflit.AVERTISSEMENT, GraviteDeConflit.BLOCAGE, GraviteDeConflit.AVERTISSEMENT);
            assertThat(conflits).allMatch(conflit -> conflit.intervenant().equals("inf.a"));
        }

        @Test
        @DisplayName("une absence qui touche la visite la rend indisponible")
        void absence() {
            Intervalle absence = new Intervalle(NEUF_HEURES, QUART.fin());
            DisponibiliteEffective absent = new DisponibiliteEffective("inf.a", QUART, List.of(QUART),
                    List.of(new Intervalle(QUART.debut(), NEUF_HEURES)),
                    List.of(new AbsenceSurLaPeriode(new UUID(8, 8), PERMIS, absence)));
            assertThat(ControleDeLAssignation.controler(situation(List.of(), absent, Set.of(PERMIS, ANGLAIS), true),
                    RegleDesConflits.parDefaut())).singleElement().satisfies(conflit -> {
                        assertThat(conflit.nature()).isEqualTo(NatureDeConflit.INDISPONIBILITE);
                        assertThat(conflit.periodes()).containsExactly(VISITE);
                    });
        }

        @Test
        @DisplayName("la règle de l'établissement inverse les gravités")
        void regleConfiguree() {
            EnumMap<NatureDeConflit, GraviteDeConflit> inverse = new EnumMap<>(NatureDeConflit.class);
            inverse.put(NatureDeConflit.CHEVAUCHEMENT, GraviteDeConflit.BLOCAGE);
            inverse.put(NatureDeConflit.PERMISSION_MANQUANTE, GraviteDeConflit.BLOCAGE);
            RegleDesConflits regle = new RegleDesConflits(inverse);
            assertThat(regle.gravite(NatureDeConflit.CHEVAUCHEMENT)).isEqualTo(GraviteDeConflit.BLOCAGE);
            assertThat(regle.gravite(NatureDeConflit.INDISPONIBILITE)).as("non fixée : par défaut")
                    .isEqualTo(GraviteDeConflit.AVERTISSEMENT);
            assertThat(new RegleDesConflits(null).gravites()).hasSize(NatureDeConflit.values().length);
            assertThat(NatureDeConflit.COMPETENCE_MANQUANTE.parametre()).isEqualTo("conflitCompetence");
            List<Conflit> conflits = ControleDeLAssignation.controler(situation(List.of(VISITE), disponible(QUART),
                    Set.of(PERMIS, ANGLAIS), false), regle);
            assertThat(conflits).extracting(Conflit::estBloquant).containsExactly(true, true);
        }
    }

    @Nested
    @DisplayName("Consigne qui exige deux intervenants (critère 3.5, ADR-0055)")
    class DeuxIntervenants {

        @Test
        @DisplayName("seul chez un usager dont une consigne en exige deux : conflit bloquant par défaut, consigne dite")
        void seul() {
            List<Conflit> conflits = ControleDeLAssignation.controler(
                    chezUnUsagerAvecConsigne(new Effectif(1, List.of(A_DEUX))), RegleDesConflits.parDefaut());
            assertThat(conflits).singleElement().satisfies(conflit -> {
                assertThat(conflit.nature()).isEqualTo(NatureDeConflit.DEUX_INTERVENANTS_REQUIS);
                assertThat(conflit.gravite()).isEqualTo(GraviteDeConflit.BLOCAGE);
                assertThat(conflit.consignes()).containsExactly(A_DEUX);
                assertThat(conflit.periodes()).isEmpty();
                assertThat(conflit.competences()).isEmpty();
            });
        }

        @Test
        @DisplayName("à deux, ou sans consigne qui l'exige : aucun conflit")
        void aDeuxOuSansConsigne() {
            assertThat(ControleDeLAssignation.controler(chezUnUsagerAvecConsigne(new Effectif(2, List.of(A_DEUX))),
                    RegleDesConflits.parDefaut())).isEmpty();
            assertThat(ControleDeLAssignation.controler(chezUnUsagerAvecConsigne(new Effectif(1, null)),
                    RegleDesConflits.parDefaut())).isEmpty();
            assertThat(ControleDeLAssignation.controler(chezUnUsagerAvecConsigne(null), RegleDesConflits.parDefaut()))
                    .as("sans effectif dit : un intervenant seul, sans consigne").isEmpty();
        }

        @Test
        @DisplayName("l'établissement peut n'en faire qu'un avertissement, sous son paramètre")
        void avertissement() {
            RegleDesConflits regle = new RegleDesConflits(java.util.Map.of(NatureDeConflit.DEUX_INTERVENANTS_REQUIS,
                    GraviteDeConflit.AVERTISSEMENT));
            assertThat(ControleDeLAssignation.controler(chezUnUsagerAvecConsigne(new Effectif(1, List.of(A_DEUX))),
                    regle)).extracting(Conflit::gravite).containsExactly(GraviteDeConflit.AVERTISSEMENT);
            assertThat(NatureDeConflit.DEUX_INTERVENANTS_REQUIS.parametre()).isEqualTo("conflitDeuxIntervenants");
            assertThat(NatureDeConflit.DEUX_INTERVENANTS_REQUIS.parDefaut()).isEqualTo(GraviteDeConflit.BLOCAGE);
            assertThat(NatureDeConflit.DEUX_INTERVENANTS_REQUIS.libelle())
                    .isEqualTo("Une consigne de sécurité exige deux intervenants");
        }

        @Test
        @DisplayName("ajoutée en fin : les autres conflits gardent leur ordre, celui-ci vient après")
        void enFin() {
            // Le permis manque, l'anglais est reconnu mais échu (US-582), deux heures pour une seule permise
            // (US-583) : toutes les natures se lèvent.
            Situation tout = new Situation("inf.a", VISITE, List.of(VISITE), disponible(), Set.of(),
                    Set.of(PERMIS, ANGLAIS), false, new Effectif(1, List.of(A_DEUX)), Set.of(ANGLAIS),
                    new TempsDeTravail(List.of(VISITE), java.time.ZoneOffset.UTC, ReglesDeTravail.enHeures(0, 1, 0)));
            assertThat(ControleDeLAssignation.controler(tout, RegleDesConflits.parDefaut()))
                    .extracting(Conflit::nature).containsExactly(NatureDeConflit.values());
        }

        @Test
        @DisplayName("un effectif compte au moins l'intervenant placé")
        void effectif() {
            assertThatThrownBy(() -> new Effectif(0, List.of(A_DEUX))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au moins");
            assertThat(Effectif.seul().estInsuffisant()).isFalse();
            assertThat(new Effectif(1, List.of(A_DEUX)).estInsuffisant()).isTrue();
            assertThat(new Effectif(3, List.of(A_DEUX)).estInsuffisant()).isFalse();
            assertThat(Effectif.EXIGE).isEqualTo(2);
        }

        @Test
        @DisplayName("chaque nature dit son libellé, et la preuve vide n'en porte aucune")
        void libellesEtPreuves() {
            assertThat(NatureDeConflit.values()).extracting(NatureDeConflit::libelle).doesNotContainNull()
                    .doesNotHaveDuplicates();
            PreuveDeConflit vide = new PreuveDeConflit(null, null, null);
            assertThat(vide).isEqualTo(PreuveDeConflit.aucune());
            assertThat(Conflit.prouve("inf.a", NatureDeConflit.PERMISSION_MANQUANTE, GraviteDeConflit.AVERTISSEMENT,
                    vide).consignes()).isEmpty();
            assertThat(new Conflit("inf.a", NatureDeConflit.DEUX_INTERVENANTS_REQUIS, GraviteDeConflit.BLOCAGE,
                    null, null, null).consignes()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Décision")
    class Decision {

        private final Conflit avertissement = new Conflit("inf.a", NatureDeConflit.CHEVAUCHEMENT,
                GraviteDeConflit.AVERTISSEMENT, List.of(VISITE), null);
        private final Conflit blocage = new Conflit("inf.b", NatureDeConflit.COMPETENCE_MANQUANTE,
                GraviteDeConflit.BLOCAGE, null, Set.of(PERMIS));

        @Test
        @DisplayName("aucun conflit : rien à consigner")
        void sansConflit() {
            assertThat(ControleDeLAssignation.trancher(List.of(), (String) null)).isEmpty();
        }

        @Test
        @DisplayName("un blocage refuse, motif ou non")
        void blocage() {
            assertThatThrownBy(() -> ControleDeLAssignation.trancher(List.of(avertissement, blocage), "urgence"))
                    .isInstanceOfSatisfying(AssignationEnConflit.class, refus -> {
                        assertThat(refus.estBloquee()).isTrue();
                        assertThat(refus.conflits()).containsExactly(avertissement, blocage);
                        assertThat(refus).hasMessageContaining("bloque");
                    });
        }

        @Test
        @DisplayName("un avertissement attend un motif; accepté, il est rendu pour être consigné")
        void avertissement() {
            assertThatThrownBy(() -> ControleDeLAssignation.trancher(List.of(avertissement), (String) null))
                    .isInstanceOfSatisfying(AssignationEnConflit.class, attente -> {
                        assertThat(attente.estBloquee()).isFalse();
                        assertThat(attente).hasMessageContaining("motif");
                    });
            assertThatThrownBy(() -> ControleDeLAssignation.trancher(List.of(avertissement), "  "))
                    .isInstanceOf(AssignationEnConflit.class);
            assertThat(ControleDeLAssignation.trancher(List.of(avertissement), "Seule disponible ce jour-là"))
                    .containsExactly(avertissement);
        }

        @Test
        @DisplayName("US-585 : sans la permission de déroger, un blocage refuse, et le refus ne propose pas de dérogation")
        void derogationSansPermission() {
            AcceptationDesConflits demandee = new AcceptationDesConflits("Urgence", true, false);
            assertThatThrownBy(() -> ControleDeLAssignation.trancherSelon(List.of(blocage), demandee))
                    .isInstanceOfSatisfying(AssignationEnConflit.class, refus -> {
                        assertThat(refus.estBloquee()).isTrue();
                        assertThat(refus.estDerogeable()).isFalse();
                        assertThat(refus).hasMessageNotContaining("déroger");
                    });
        }

        @Test
        @DisplayName("US-585 : avec la permission, un blocage reste refusé tant que la dérogation n'est pas demandée "
                + "et motivée; le refus dit qu'on peut déroger")
        void derogationPermiseMaisIncomplete() {
            for (AcceptationDesConflits incomplete : List.of(new AcceptationDesConflits("Urgence", false, true),
                    new AcceptationDesConflits("  ", true, true), new AcceptationDesConflits(null, true, true))) {
                assertThatThrownBy(() -> ControleDeLAssignation.trancherSelon(List.of(avertissement, blocage),
                        incomplete))
                        .isInstanceOfSatisfying(AssignationEnConflit.class, refus -> {
                            assertThat(refus.estBloquee()).isTrue();
                            assertThat(refus.estDerogeable()).isTrue();
                            assertThat(refus).hasMessageContaining("déroger");
                        });
            }
        }

        @Test
        @DisplayName("US-585 : demandée, permise et motivée, la dérogation lève le blocage, qui garde sa gravité")
        void derogation() {
            AcceptationDesConflits derogation = new AcceptationDesConflits(" Seule infirmière de garde ", true, true);
            assertThat(derogation.motif()).isEqualTo("Seule infirmière de garde");
            assertThat(ControleDeLAssignation.trancherSelon(List.of(avertissement, blocage), derogation))
                    .containsExactly(avertissement, blocage)
                    .anySatisfy(conflit -> assertThat(conflit.gravite()).isEqualTo(GraviteDeConflit.BLOCAGE));
        }

        @Test
        @DisplayName("US-585 : sans conflit bloquant, la dérogation ne dispense pas du motif des avertissements")
        void derogationSansBlocage() {
            assertThatThrownBy(() -> ControleDeLAssignation.trancherSelon(List.of(avertissement),
                    new AcceptationDesConflits(null, true, true)))
                    .isInstanceOfSatisfying(AssignationEnConflit.class, attente -> {
                        assertThat(attente.estBloquee()).isFalse();
                        assertThat(attente.estDerogeable()).isFalse();
                    });
            assertThat(ControleDeLAssignation.trancherSelon(List.of(), new AcceptationDesConflits(null, true, true)))
                    .isEmpty();
        }

        @Test
        @DisplayName("US-585 : un refus non bloquant n'est jamais dérogeable, même construit comme tel")
        void refusNonBloquant() {
            assertThat(new AssignationEnConflit(List.of(avertissement), false, true).estDerogeable()).isFalse();
        }
    }

    @Nested
    @DisplayName("Consignation")
    class Consignation {

        private final Conflit avertissement = new Conflit("inf.a", NatureDeConflit.INDISPONIBILITE,
                GraviteDeConflit.AVERTISSEMENT, List.of(VISITE), Set.of());

        @Test
        @DisplayName("le participant garde les avertissements acceptés et leur motif")
        void participant() {
            Participant accepte = new Participant("inf.a", "pilote", MAINTENANT, "  Remplacement urgent ",
                    List.of(avertissement));
            assertThat(accepte.motifDAcceptation()).isEqualTo("Remplacement urgent");
            assertThat(accepte.avertissementsAcceptes()).containsExactly(avertissement);
        }

        @Test
        @DisplayName("un participant sans auteur ou sans motif pour ses conflits acceptés est refusé")
        void refuses() {
            List<Conflit> acceptes = List.of(avertissement);
            assertThatThrownBy(() -> new Participant(null, "p", MAINTENANT, null, null))
                    .hasMessageContaining("intervenant");
            assertThatThrownBy(() -> new Participant(" ", "p", MAINTENANT, null, null))
                    .hasMessageContaining("intervenant");
            assertThatThrownBy(() -> new Participant("i", null, MAINTENANT, null, null)).hasMessageContaining("auteur");
            assertThatThrownBy(() -> new Participant("i", " ", MAINTENANT, null, null)).hasMessageContaining("auteur");
            assertThatThrownBy(() -> new Participant("i", "p", null, null, null)).hasMessageContaining("auteur");
            assertThatThrownBy(() -> new Participant("i", "p", MAINTENANT, null, acceptes))
                    .hasMessageContaining("motif est obligatoire");
            assertThatThrownBy(() -> new Participant("i", "p", MAINTENANT, " ", acceptes))
                    .hasMessageContaining("motif est obligatoire");
            assertThatThrownBy(() -> new Participant("i", "p", MAINTENANT, "x".repeat(513), acceptes))
                    .hasMessageContaining("512");
            Conflit bloquant = new Conflit("i", NatureDeConflit.PERMISSION_MANQUANTE, GraviteDeConflit.BLOCAGE, null,
                    null);
            assertThatThrownBy(() -> new Participant("i", "p", MAINTENANT, null, List.of(bloquant)))
                    .hasMessageContaining("motif est obligatoire");
        }

        @Test
        @DisplayName("US-585 : un participant qui a levé un conflit bloquant est une dérogation, motif gardé")
        void derogation() {
            Conflit bloquant = new Conflit("i", NatureDeConflit.PERMISSION_MANQUANTE, GraviteDeConflit.BLOCAGE, null,
                    null);
            Participant derogation = new Participant("i", "p", MAINTENANT, "Seule disponible",
                    List.of(avertissement, bloquant));
            assertThat(derogation.estUneDerogation()).isTrue();
            assertThat(derogation.motifDAcceptation()).isEqualTo("Seule disponible");
            assertThat(new Participant("i", "p", MAINTENANT, "motif", List.of(avertissement)).estUneDerogation())
                    .isFalse();
        }

        @Test
        @DisplayName("un conflit nomme son intervenant, sa nature et sa gravité")
        void conflit() {
            assertThatThrownBy(() -> new Conflit(null, NatureDeConflit.CHEVAUCHEMENT, GraviteDeConflit.BLOCAGE, null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Conflit(" ", NatureDeConflit.CHEVAUCHEMENT, GraviteDeConflit.BLOCAGE, null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Conflit("i", null, GraviteDeConflit.BLOCAGE, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Conflit("i", NatureDeConflit.CHEVAUCHEMENT, null, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une compétence reconnue nomme son intervenant, sa compétence, son auteur et sa date")
        void competence() {
            IdentifiantEtablissement ici = IdentifiantEtablissement.capitaleNationale();
            assertThat(new CompetenceDIntervenant(ici, " inf.a ", PERMIS, "pilote", MAINTENANT).intervenant())
                    .isEqualTo("inf.a");
            assertThatThrownBy(() -> new CompetenceDIntervenant(null, "i", PERMIS, "p", MAINTENANT))
                    .hasMessageContaining("sa compétence");
            assertThatThrownBy(() -> new CompetenceDIntervenant(ici, null, PERMIS, "p", MAINTENANT))
                    .hasMessageContaining("sa compétence");
            assertThatThrownBy(() -> new CompetenceDIntervenant(ici, " ", PERMIS, "p", MAINTENANT))
                    .hasMessageContaining("sa compétence");
            assertThatThrownBy(() -> new CompetenceDIntervenant(ici, "i", null, "p", MAINTENANT))
                    .hasMessageContaining("sa compétence");
            assertThatThrownBy(() -> new CompetenceDIntervenant(ici, "i", PERMIS, null, MAINTENANT))
                    .hasMessageContaining("attribuée");
            assertThatThrownBy(() -> new CompetenceDIntervenant(ici, "i", PERMIS, " ", MAINTENANT))
                    .hasMessageContaining("attribuée");
            assertThatThrownBy(() -> new CompetenceDIntervenant(ici, "i", PERMIS, "p", null))
                    .hasMessageContaining("attribuée");
        }
    }
}
