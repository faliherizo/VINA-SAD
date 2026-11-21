package ca.vinaitsolution.telesoin.domain.continuite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critères 2.7, 5.11 et 5.12 — suspension et reprise des services d'un usager, périmètre et rapport d'un
 * transfert de charge (ADR-0044).
 */
@DisplayName("Continuité : suspension, reprise et transfert de charge")
class ContinuiteTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate AUJOURD_HUI = LocalDate.of(2026, 11, 23);
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(new UUID(2, 2));
    private static final IdentifiantUsager AUTRE = new IdentifiantUsager(new UUID(2, 3));
    private static final IdentifiantValeur SOINS = new IdentifiantValeur(new UUID(3, 1));
    private static final IdentifiantValeur AIDE = new IdentifiantValeur(new UUID(3, 2));
    private static final MotifDeChangement HOSPITALISATION = MotifDeChangement.de(new IdentifiantValeur(new UUID(4, 1)),
            null);
    private static final Geste GESTE = new Geste("pilote", MAINTENANT);
    private static final UUID ID = new UUID(5, 5);

    private static OccurrenceDIntervention occurrence(LocalDate jour, IdentifiantUsager usager, String intervenant) {
        Instant debut = jour.atTime(14, 0).toInstant(java.time.ZoneOffset.UTC);
        return new OccurrenceDIntervention(UUID.randomUUID(), new UUID(9, 9), ICI, new IdentifiantEquipe(new UUID(1, 1)),
                Optional.ofNullable(usager), jour, new Intervalle(debut, debut.plusSeconds(3600)), false, null,
                List.of(new Participant(intervenant, "pilote", MAINTENANT, null, List.of())));
    }

    private static SuspensionDesServices suspension(LocalDate du, LocalDate au, Set<IdentifiantValeur> services) {
        return SuspensionDesServices.nouvelle(ID, ICI, USAGER, new SuspensionDesServices.Visee(HOSPITALISATION,
                new SuspensionDesServices.Periode(du, Optional.ofNullable(au)), services, GESTE), AUJOURD_HUI);
    }

    private static Reprise reprise(LocalDate le) {
        return new Reprise(le, Optional.of(" Retour à domicile "), GESTE);
    }

    @Nested
    @DisplayName("Geste et reprise")
    class GesteEtReprise {

        @Test
        @DisplayName("un geste nomme son auteur et sa date")
        void geste() {
            assertThatThrownBy(() -> new Geste(null, MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Geste(" ", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Geste("p", null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une reprise a son jour et son auteur; la note est rognée, facultative et bornée")
        void reprise() {
            assertThat(ContinuiteTest.reprise(AUJOURD_HUI).note()).contains("Retour à domicile");
            assertThat(new Reprise(AUJOURD_HUI, null, GESTE).note()).isEmpty();
            assertThat(new Reprise(AUJOURD_HUI, Optional.of("  "), GESTE).note()).isEmpty();
            assertThatThrownBy(() -> new Reprise(null, null, GESTE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Reprise(AUJOURD_HUI, null, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Reprise(AUJOURD_HUI, Optional.of("x".repeat(513)), GESTE))
                    .hasMessageContaining("512");
        }
    }

    @Nested
    @DisplayName("Suspension des services (critère 5.11)")
    class Suspension {

        @Test
        @DisplayName("une période commence un jour et finit au plus tôt ce jour-là, ou jusqu'à la reprise")
        void periode() {
            assertThatThrownBy(() -> new SuspensionDesServices.Periode(null, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SuspensionDesServices.Periode(AUJOURD_HUI,
                    Optional.of(AUJOURD_HUI.minusDays(1)))).hasMessageContaining("ne précède pas");
            SuspensionDesServices.Periode ouverte = new SuspensionDesServices.Periode(AUJOURD_HUI, null);
            assertThat(ouverte.contient(AUJOURD_HUI.plusYears(1))).isTrue();
            assertThat(ouverte.contient(AUJOURD_HUI.minusDays(1))).isFalse();
            SuspensionDesServices.Periode bornee = new SuspensionDesServices.Periode(AUJOURD_HUI,
                    Optional.of(AUJOURD_HUI.plusDays(2)));
            assertThat(bornee.contient(AUJOURD_HUI.plusDays(2))).isTrue();
            assertThat(bornee.contient(AUJOURD_HUI.plusDays(3))).isFalse();
        }

        @Test
        @DisplayName("une suspension a un usager, un motif, une période et un auteur; jamais dans le passé")
        void exigences() {
            SuspensionDesServices.Periode periode = new SuspensionDesServices.Periode(AUJOURD_HUI, null);
            assertThatThrownBy(() -> new SuspensionDesServices.Visee(null, periode, null, GESTE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SuspensionDesServices.Visee(HOSPITALISATION, null, null, GESTE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SuspensionDesServices.Visee(HOSPITALISATION, periode, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> suspension(AUJOURD_HUI.minusDays(1), null, Set.of()))
                    .hasMessageContaining("passé");
            assertThatThrownBy(() -> new SuspensionDesServices(null, ICI, USAGER, HOSPITALISATION, periode, null,
                    GESTE, null, null, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SuspensionDesServices(ID, null, USAGER, HOSPITALISATION, periode, null,
                    GESTE, null, null, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SuspensionDesServices(ID, ICI, null, HOSPITALISATION, periode, null,
                    GESTE, null, null, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SuspensionDesServices(ID, ICI, USAGER, null, periode, null,
                    GESTE, null, null, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SuspensionDesServices(ID, ICI, USAGER, HOSPITALISATION, null, null,
                    GESTE, null, null, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SuspensionDesServices(ID, ICI, USAGER, HOSPITALISATION, periode, null,
                    null, null, null, null)).isInstanceOf(RegleMetierViolee.class);
            SuspensionDesServices minimale = new SuspensionDesServices(ID, ICI, USAGER, HOSPITALISATION, periode, null,
                    GESTE, null, null, null);
            assertThat(minimale.services()).isEmpty();
            assertThat(minimale.reprise()).isEmpty();
            assertThat(minimale.suspendues()).isEmpty();
            assertThat(minimale.reprises()).isEmpty();
        }

        @Test
        @DisplayName("vise les occurrences prévues et à venir de l'usager, dans la période, des services visés")
        void vise() {
            SuspensionDesServices touteLaSuite = suspension(AUJOURD_HUI, AUJOURD_HUI.plusDays(7), Set.of());
            LocalDate demain = AUJOURD_HUI.plusDays(1);
            assertThat(touteLaSuite.vise(occurrence(demain, USAGER, "a"), SOINS, MAINTENANT)).isTrue();
            assertThat(touteLaSuite.vise(occurrence(demain, AUTRE, "a"), SOINS, MAINTENANT)).isFalse();
            assertThat(touteLaSuite.vise(occurrence(demain, null, "a"), SOINS, MAINTENANT)).isFalse();
            assertThat(touteLaSuite.vise(occurrence(AUJOURD_HUI.plusDays(8), USAGER, "a"), SOINS, MAINTENANT)).isFalse();
            assertThat(touteLaSuite.vise(occurrence(AUJOURD_HUI, USAGER, "a"), SOINS,
                    MAINTENANT.plusSeconds(86_400))).as("déjà commencée").isFalse();
            OccurrenceDIntervention annulee = occurrence(demain, USAGER, "a")
                    .annuler(new Annulation("p", MAINTENANT, "m"));
            assertThat(touteLaSuite.vise(annulee, SOINS, MAINTENANT)).isFalse();
            SuspensionDesServices soinsSeulement = suspension(AUJOURD_HUI, null, Set.of(SOINS));
            assertThat(soinsSeulement.vise(occurrence(demain, USAGER, "a"), SOINS, MAINTENANT)).isTrue();
            assertThat(soinsSeulement.vise(occurrence(demain, USAGER, "a"), AIDE, MAINTENANT)).isFalse();
        }

        @Test
        @DisplayName("garde les occurrences touchées; en cours jusqu'à sa reprise ou sa fin")
        void touchant() {
            UUID une = new UUID(8, 1);
            SuspensionDesServices touchee = suspension(AUJOURD_HUI, AUJOURD_HUI.plusDays(2), Set.of())
                    .touchant(List.of(une));
            assertThat(touchee.suspendues()).containsExactly(une);
            assertThat(touchee.estEnCours(AUJOURD_HUI.plusDays(2))).isTrue();
            assertThat(touchee.estEnCours(AUJOURD_HUI.plusDays(3))).isFalse();
            assertThat(suspension(AUJOURD_HUI, null, Set.of()).estEnCours(AUJOURD_HUI.plusYears(2))).isTrue();
        }

        @Test
        @DisplayName("reprend une fois, à compter d'un jour ni passé, ni avant son début, ni après sa fin")
        void reprendre() {
            SuspensionDesServices ouverte = suspension(AUJOURD_HUI.plusDays(1), null, Set.of());
            assertThatThrownBy(() -> ouverte.reprendre(null, AUJOURD_HUI)).hasMessageContaining("quel jour");
            assertThatThrownBy(() -> ouverte.reprendre(reprise(AUJOURD_HUI), AUJOURD_HUI))
                    .hasMessageContaining("pas avant le début");
            assertThatThrownBy(() -> ouverte.reprendre(reprise(AUJOURD_HUI.plusDays(1)), AUJOURD_HUI.plusDays(2)))
                    .hasMessageContaining("aujourd'hui ou plus tard");
            SuspensionDesServices reprise = ouverte.reprendre(reprise(AUJOURD_HUI.plusDays(5)), AUJOURD_HUI);
            assertThat(reprise.reprise()).isPresent();
            assertThat(reprise.estEnCours(AUJOURD_HUI)).isFalse();
            assertThatThrownBy(() -> reprise.reprendre(reprise(AUJOURD_HUI.plusDays(6)), AUJOURD_HUI))
                    .hasMessageContaining("déjà repris");
            SuspensionDesServices bornee = suspension(AUJOURD_HUI, AUJOURD_HUI.plusDays(3), Set.of());
            assertThatThrownBy(() -> bornee.reprendre(reprise(AUJOURD_HUI.plusDays(4)), AUJOURD_HUI))
                    .hasMessageContaining("d'elle-même");
            assertThatThrownBy(() -> bornee.reprendre(reprise(AUJOURD_HUI.plusDays(5)), AUJOURD_HUI.plusDays(5)))
                    .hasMessageContaining("pris fin");
            assertThat(bornee.reprendre(reprise(AUJOURD_HUI.plusDays(3)), AUJOURD_HUI).reprise()).isPresent();
        }

        @Test
        @DisplayName("la reprise rend les occurrences qu'elle tient, à compter de son jour; la liste se garde")
        void rend() {
            SuspensionDesServices ouverte = suspension(AUJOURD_HUI, null, Set.of());
            OccurrenceDIntervention avant = occurrence(AUJOURD_HUI.plusDays(1), USAGER, "a").suspendre(ID);
            OccurrenceDIntervention apres = occurrence(AUJOURD_HUI.plusDays(3), USAGER, "a").suspendre(ID);
            OccurrenceDIntervention autreSuspension = occurrence(AUJOURD_HUI.plusDays(3), USAGER, "a")
                    .suspendre(new UUID(6, 6));
            OccurrenceDIntervention libre = occurrence(AUJOURD_HUI.plusDays(3), USAGER, "a");
            assertThat(ouverte.rend(apres)).as("pas encore reprise").isFalse();
            SuspensionDesServices reprise = ouverte.reprendre(reprise(AUJOURD_HUI.plusDays(2)), AUJOURD_HUI);
            assertThat(reprise.rend(avant)).isFalse();
            assertThat(reprise.rend(apres)).isTrue();
            assertThat(reprise.rend(autreSuspension)).isFalse();
            assertThat(reprise.rend(libre)).isFalse();
            assertThat(reprise.rend(apres.annuler(new Annulation("p", MAINTENANT, "m")))).isFalse();
            assertThat(reprise.rendant(List.of(apres.identifiant())).reprises()).containsExactly(apres.identifiant());
        }
    }

    @Nested
    @DisplayName("Transfert de charge (critères 2.7 et 5.12)")
    class Transfert {

        private final PerimetreDuTransfert enBloc = new PerimetreDuTransfert(" inf.a ", "inf.b", null,
                AUJOURD_HUI.plusDays(1));

        @Test
        @DisplayName("d'un intervenant à un autre, à une date d'effet qui n'est pas passée")
        void perimetre() {
            assertThat(enBloc.sortant()).isEqualTo("inf.a");
            assertThat(enBloc.estEnBloc()).isTrue();
            assertThat(new PerimetreDuTransfert("a", "b", Optional.of(USAGER), AUJOURD_HUI).estEnBloc()).isFalse();
            assertThatThrownBy(() -> new PerimetreDuTransfert(null, "b", null, AUJOURD_HUI))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PerimetreDuTransfert(" ", "b", null, AUJOURD_HUI))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PerimetreDuTransfert("a", null, null, AUJOURD_HUI))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PerimetreDuTransfert("a", " ", null, AUJOURD_HUI))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PerimetreDuTransfert("a", " a", null, AUJOURD_HUI))
                    .hasMessageContaining("à un autre");
            assertThatThrownBy(() -> new PerimetreDuTransfert("a", "b", null, null)).hasMessageContaining("date");
            assertThatThrownBy(() -> enBloc.exigerAVenir(AUJOURD_HUI.plusDays(2))).hasMessageContaining("aujourd'hui");
            enBloc.exigerAVenir(AUJOURD_HUI.plusDays(1));
        }

        @Test
        @DisplayName("vise les occurrences prévues à venir de l'intervenant, à compter de la date d'effet")
        void vise() {
            LocalDate effet = AUJOURD_HUI.plusDays(1);
            assertThat(enBloc.vise(occurrence(effet, USAGER, "inf.a"), MAINTENANT)).isTrue();
            assertThat(enBloc.vise(occurrence(effet, null, "inf.a"), MAINTENANT)).isTrue();
            assertThat(enBloc.vise(occurrence(AUJOURD_HUI, USAGER, "inf.a"), MAINTENANT)).isFalse();
            assertThat(enBloc.vise(occurrence(effet, USAGER, "inf.c"), MAINTENANT)).isFalse();
            assertThat(enBloc.vise(occurrence(effet, USAGER, "inf.a"), MAINTENANT.plusSeconds(200_000)))
                    .as("déjà commencée").isFalse();
            assertThat(enBloc.vise(occurrence(effet, USAGER, "inf.a").suspendre(ID), MAINTENANT)).isFalse();
            PerimetreDuTransfert suivi = new PerimetreDuTransfert("inf.a", "inf.b", Optional.of(USAGER), effet);
            assertThat(suivi.vise(occurrence(effet, USAGER, "inf.a"), MAINTENANT)).isTrue();
            assertThat(suivi.vise(occurrence(effet, AUTRE, "inf.a"), MAINTENANT)).isFalse();
            assertThat(suivi.vise(occurrence(effet, null, "inf.a"), MAINTENANT)).isFalse();
        }

        @Test
        @DisplayName("un élément de charge a une nature, un identifiant et un libellé; un empêchement le laisse en place")
        void element() {
            ElementDeCharge tache = new ElementDeCharge(NatureDeCharge.TACHE, ID, null, "Rappeler", null);
            assertThat(tache.usager()).isEmpty();
            assertThat(tache.estTransferable()).isTrue();
            assertThat(new ElementDeCharge(NatureDeCharge.TACHE, ID, null, "Rappeler", Optional.of(" "))
                    .estTransferable()).isTrue();
            ElementDeCharge empeche = tache.empeche("Hors de l'équipe");
            assertThat(empeche.estTransferable()).isFalse();
            assertThat(empeche.empechement()).contains("Hors de l'équipe");
            assertThatThrownBy(() -> new ElementDeCharge(null, ID, null, "x", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDeCharge(NatureDeCharge.TACHE, null, null, "x", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDeCharge(NatureDeCharge.TACHE, ID, null, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDeCharge(NatureDeCharge.TACHE, ID, null, " ", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(NatureDeCharge.OCCURRENCE.libelle()).isEqualTo("Intervention planifiée");
            assertThat(NatureDeCharge.DEMANDE.libelle()).isEqualTo("Demande de services");
        }

        @Test
        @DisplayName("un transfert exécuté compte ce qui est passé et ce qui est resté; jamais vide")
        void rapport() {
            ElementDeCharge passe = new ElementDeCharge(NatureDeCharge.TACHE, ID, null, "Rappeler", null);
            ElementDeCharge reste = passe.empeche("Hors de l'équipe");
            TransfertDeCharge transfert = new TransfertDeCharge(ID, ICI, enBloc, HOSPITALISATION,
                    Optional.of("  Seule disponible "), GESTE, List.of(passe, reste));
            assertThat(transfert.transferes()).isEqualTo(1);
            assertThat(transfert.laissesEnPlace()).isEqualTo(1);
            assertThat(transfert.motifDAcceptation()).contains("Seule disponible");
            assertThat(new TransfertDeCharge(ID, ICI, enBloc, HOSPITALISATION, null, GESTE, List.of(passe))
                    .motifDAcceptation()).isEmpty();
            assertThat(new TransfertDeCharge(ID, ICI, enBloc, HOSPITALISATION, Optional.of(" "), GESTE,
                    List.of(passe)).motifDAcceptation()).isEmpty();
            assertThatThrownBy(() -> new TransfertDeCharge(ID, ICI, enBloc, HOSPITALISATION, null, GESTE, null))
                    .hasMessageContaining("Rien à transférer");
            assertThatThrownBy(() -> new TransfertDeCharge(ID, ICI, enBloc, HOSPITALISATION, null, GESTE,
                    List.of(reste))).hasMessageContaining("Rien à transférer");
            assertThatThrownBy(() -> new TransfertDeCharge(null, ICI, enBloc, HOSPITALISATION, null, GESTE,
                    List.of(passe))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TransfertDeCharge(ID, null, enBloc, HOSPITALISATION, null, GESTE,
                    List.of(passe))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TransfertDeCharge(ID, ICI, null, HOSPITALISATION, null, GESTE,
                    List.of(passe))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TransfertDeCharge(ID, ICI, enBloc, null, null, GESTE,
                    List.of(passe))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TransfertDeCharge(ID, ICI, enBloc, HOSPITALISATION, null, null,
                    List.of(passe))).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
