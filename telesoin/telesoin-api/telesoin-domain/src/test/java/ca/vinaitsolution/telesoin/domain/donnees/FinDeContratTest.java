package ca.vinaitsolution.telesoin.domain.donnees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** FONC-S05 (Contrat 10.05, 10.06) — échéance de 30 jours, remise du paquet, accusé de l'organisme. */
@DisplayName("Fin de contrat : échéance, remise et accusé de réception")
class FinDeContratTest {

    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    /** 17 novembre 2026, 10 h à Québec. */
    private static final Instant ENGAGEMENT = Instant.parse("2026-11-17T15:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(ENGAGEMENT, QUEBEC);
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final Empreinte EMPREINTE = new Empreinte("a".repeat(64));
    private static final UUID PAQUET = UUID.fromString("0f0f0f0f-0000-4000-8000-000000000005");

    private static Clock le(String instant) {
        return Clock.fixed(Instant.parse(instant), QUEBEC);
    }

    private static FinDeContrat engagee() {
        return FinDeContrat.engager(CAPITALE, "exploitation", Optional.empty(), HORLOGE);
    }

    private static PaquetDeDonnees paquet(IdentifiantEtablissement etablissement, Instant produitA) {
        return new PaquetDeDonnees(new EnTeteDuPaquet(PAQUET, etablissement, produitA, "exploitation"),
                new ContenuDuPaquet("049-fin-de-contrat",
                        List.of(new FichierDuPaquet("manifeste.json", 0, 10, EMPREINTE)), EMPREINTE, 4096),
                Optional.empty());
    }

    private static FinDeContrat remiseLe(Instant a) {
        return engagee().remettre(paquet(CAPITALE, ENGAGEMENT), "Dépôt sécurisé de l'organisme", "exploitation", a);
    }

    @Nested
    @DisplayName("échéance de l'extraction")
    class Echeance {

        @Test
        @DisplayName("sans contrat consigné, le délai de 30 jours court de l'engagement")
        void depuisLEngagement() {
            FinDeContrat fin = engagee();

            assertThat(FinDeContrat.DELAI_D_EXTRACTION_EN_JOURS).isEqualTo(30);
            assertThat(fin.engagement().expiration()).isEqualTo(LocalDate.of(2026, 11, 17));
            assertThat(fin.engagement().echeance()).isEqualTo(LocalDate.of(2026, 12, 17));
            assertThat(fin.engagement().engageeA()).isEqualTo(ENGAGEMENT);
            assertThat(fin.engagement().engageePar()).isEqualTo("exploitation");
            assertThat(fin.joursRestants(HORLOGE)).isEqualTo(30);
            assertThat(fin.situation(HORLOGE)).isEqualTo(SituationDeLExtraction.EN_COURS);
        }

        @Test
        @DisplayName("un contrat déjà expiré fixe l'échéance : engager tard ne prolonge pas le délai")
        void depuisLExpirationPassee() {
            FinDeContrat fin = FinDeContrat.engager(CAPITALE, "exploitation",
                    Optional.of(LocalDate.of(2026, 10, 31)), HORLOGE);

            assertThat(fin.engagement().expiration()).isEqualTo(LocalDate.of(2026, 10, 31));
            assertThat(fin.engagement().echeance()).isEqualTo(LocalDate.of(2026, 11, 30));
            assertThat(fin.joursRestants(HORLOGE)).isEqualTo(13);
        }

        @Test
        @DisplayName("une résiliation avant terme : la fin du contrat est l'engagement")
        void resiliationAvantTerme() {
            FinDeContrat fin = FinDeContrat.engager(CAPITALE, "exploitation",
                    Optional.of(LocalDate.of(2030, 3, 31)), HORLOGE);

            assertThat(fin.engagement().expiration()).isEqualTo(LocalDate.of(2026, 11, 17));
        }

        @Test
        @DisplayName("le jour de l'échéance est dans le délai; le lendemain, il est dépassé")
        void depassement() {
            assertThat(engagee().joursRestants(le("2026-12-18T04:00:00Z"))).isZero();
            assertThat(engagee().situation(le("2026-12-18T04:00:00Z"))).isEqualTo(SituationDeLExtraction.EN_COURS);
            assertThat(engagee().joursRestants(le("2026-12-19T15:00:00Z"))).isEqualTo(-2);
            assertThat(engagee().situation(le("2026-12-19T15:00:00Z")))
                    .isEqualTo(SituationDeLExtraction.ECHEANCE_DEPASSEE);
        }

        @Test
        @DisplayName("une remise le soir de l'échéance à Québec est dans le délai; le lendemain, en retard")
        void remiseDansOuHorsDuDelai() {
            assertThat(remiseLe(Instant.parse("2026-12-18T02:00:00Z")).situation(HORLOGE))
                    .isEqualTo(SituationDeLExtraction.REMISE_DANS_LE_DELAI);
            assertThat(remiseLe(Instant.parse("2026-12-18T15:00:00Z")).situation(HORLOGE))
                    .isEqualTo(SituationDeLExtraction.REMISE_EN_RETARD);
        }
    }

    @Nested
    @DisplayName("remise du paquet")
    class Remise {

        @Test
        @DisplayName("la remise reprend le paquet et son empreinte, le moyen déclaré, l'auteur et la date")
        void consignee() {
            Instant a = Instant.parse("2026-11-20T15:00:00Z");
            FinDeContrat fin = engagee().remettre(paquet(CAPITALE, ENGAGEMENT.plusSeconds(60)),
                    "  Dépôt sécurisé de l'organisme ", "exploitation", a);

            RemiseDeFinDeContrat remise = fin.remise().orElseThrow();
            assertThat(remise.paquet()).isEqualTo(PAQUET);
            assertThat(remise.empreinte()).isEqualTo(EMPREINTE);
            assertThat(remise.remiseA()).isEqualTo(a);
            assertThat(remise.remisePar()).isEqualTo("exploitation");
            assertThat(remise.moyen()).isEqualTo("Dépôt sécurisé de l'organisme");
            assertThat(fin.estRemise()).isTrue();
            assertThat(fin.accuse()).isEmpty();
        }

        @Test
        @DisplayName("se consigne une fois; après elle, aucun nouveau paquet de fin de contrat")
        void uneFois() {
            FinDeContrat remise = remiseLe(ENGAGEMENT);

            assertThatThrownBy(() -> remise.remettre(paquet(CAPITALE, ENGAGEMENT), "Clé chiffrée", "x", ENGAGEMENT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà remis");
            assertThatThrownBy(remise::exigerQueLaRemiseResteAFaire)
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("se consigne une fois");
            engagee().exigerQueLaRemiseResteAFaire();
        }

        @Test
        @DisplayName("un paquet d'un autre établissement est refusé")
        void autreEtablissement() {
            assertThatThrownBy(() -> engagee().remettre(paquet(new IdentifiantEtablissement("SQ-EST"), ENGAGEMENT),
                    "Clé chiffrée", "exploitation", ENGAGEMENT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("autre établissement");
        }

        @Test
        @DisplayName("un paquet produit avant l'engagement n'est pas l'état final : refusé")
        void anterieurALEngagement() {
            assertThatThrownBy(() -> engagee().remettre(paquet(CAPITALE, ENGAGEMENT.minusSeconds(1)),
                    "Clé chiffrée", "exploitation", ENGAGEMENT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("précède l'engagement");
        }
    }

    @Nested
    @DisplayName("accusé de réception et clôture définitive")
    class AccuseEtCloture {

        @Test
        @DisplayName("l'organisme accuse réception avec l'empreinte recalculée, son nom et sa fonction")
        void accuse() {
            Instant a = Instant.parse("2026-11-25T15:00:00Z");
            FinDeContrat fin = remiseLe(ENGAGEMENT).accuser(EMPREINTE, " Marie Tremblay ", "Responsable des archives", a);

            AccuseDeReception accuse = fin.accuse().orElseThrow();
            assertThat(accuse.accuseA()).isEqualTo(a);
            assertThat(accuse.signataire()).isEqualTo("Marie Tremblay");
            assertThat(accuse.fonction()).isEqualTo("Responsable des archives");
        }

        @Test
        @DisplayName("refusé, d'un même message, sans remise, avec une autre empreinte ou une seconde fois")
        void refus() {
            FinDeContrat accusee = remiseLe(ENGAGEMENT).accuser(EMPREINTE, "M. T.", "Archiviste", ENGAGEMENT);

            assertThatThrownBy(() -> engagee().accuser(EMPREINTE, "M. T.", "Archiviste", ENGAGEMENT))
                    .isInstanceOf(AccuseDeReceptionRefuse.class).hasMessageContaining("recalculez l'empreinte");
            assertThatThrownBy(() -> remiseLe(ENGAGEMENT).accuser(new Empreinte("b".repeat(64)), "M. T.", "Archiviste",
                    ENGAGEMENT)).isInstanceOf(AccuseDeReceptionRefuse.class);
            assertThatThrownBy(() -> accusee.accuser(EMPREINTE, "M. T.", "Archiviste", ENGAGEMENT))
                    .isInstanceOf(AccuseDeReceptionRefuse.class);
        }

        @Test
        @DisplayName("la clôture définitive exige la remise, non l'accusé que l'organisme pourrait retenir")
        void clotureDefinitive() {
            assertThatThrownBy(() -> engagee().exigerLaRemise())
                    .isInstanceOf(RemiseDeFinDeContratManquante.class).hasMessageContaining("Contrat 10.06");
            remiseLe(ENGAGEMENT).exigerLaRemise();
        }
    }

    @Nested
    @DisplayName("invariantes")
    class Invariantes {

        private final EngagementDeFinDeContrat engagement = engagee().engagement();

        @Test
        @DisplayName("une fin de contrat porte son établissement, son engagement, et n'accuse pas sans remise")
        void finDeContrat() {
            assertThatThrownBy(() -> new FinDeContrat(null, engagement, Optional.empty(), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FinDeContrat(CAPITALE, null, Optional.empty(), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FinDeContrat(CAPITALE, engagement, Optional.empty(),
                    Optional.of(new AccuseDeReception(ENGAGEMENT, "M. T.", "Archiviste"))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("suit une remise");
            FinDeContrat sansOptionnels = new FinDeContrat(CAPITALE, engagement, null, null);
            assertThat(sansOptionnels.remise()).isEmpty();
            assertThat(sansOptionnels.accuse()).isEmpty();
        }

        @Test
        @DisplayName("l'engagement porte ses dates et son auteur; l'échéance ne précède pas l'expiration")
        void engagement() {
            LocalDate jour = LocalDate.of(2026, 11, 17);
            assertThatThrownBy(() -> new EngagementDeFinDeContrat(null, "x", jour, jour)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EngagementDeFinDeContrat(ENGAGEMENT, "x", null, jour)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EngagementDeFinDeContrat(ENGAGEMENT, "x", jour, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EngagementDeFinDeContrat(ENGAGEMENT, null, jour, jour)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EngagementDeFinDeContrat(ENGAGEMENT, " ", jour, jour)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EngagementDeFinDeContrat(ENGAGEMENT, "x", jour, jour.minusDays(1)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("précéder l'expiration");
            assertThat(new EngagementDeFinDeContrat(ENGAGEMENT, "x", jour, jour).echeance()).isEqualTo(jour);
        }

        @Test
        @DisplayName("une remise nomme son paquet, son empreinte, sa date, son auteur et son moyen")
        void remise() {
            assertThatThrownBy(() -> new RemiseDeFinDeContrat(null, EMPREINTE, ENGAGEMENT, "x", "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RemiseDeFinDeContrat(PAQUET, null, ENGAGEMENT, "x", "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RemiseDeFinDeContrat(PAQUET, EMPREINTE, null, "x", "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RemiseDeFinDeContrat(PAQUET, EMPREINTE, ENGAGEMENT, null, "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RemiseDeFinDeContrat(PAQUET, EMPREINTE, ENGAGEMENT, " ", "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RemiseDeFinDeContrat(PAQUET, EMPREINTE, ENGAGEMENT, "x", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("moyen");
            assertThatThrownBy(() -> new RemiseDeFinDeContrat(PAQUET, EMPREINTE, ENGAGEMENT, "x", " "))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RemiseDeFinDeContrat(PAQUET, EMPREINTE, ENGAGEMENT, "x",
                    "m".repeat(RemiseDeFinDeContrat.LONGUEUR_MAXIMALE_DU_MOYEN + 1)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("200 caractères");
            assertThat(new RemiseDeFinDeContrat(PAQUET, EMPREINTE, ENGAGEMENT, "x",
                    "m".repeat(RemiseDeFinDeContrat.LONGUEUR_MAXIMALE_DU_MOYEN)).moyen()).hasSize(200);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = " ")
        @DisplayName("un accusé nomme sa personne et sa fonction")
        void accuseSansAuteur(String vide) {
            assertThatThrownBy(() -> new AccuseDeReception(ENGAGEMENT, vide, "Archiviste"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nom de la personne");
            assertThatThrownBy(() -> new AccuseDeReception(ENGAGEMENT, "M. T.", vide))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("fonction");
        }

        @Test
        @DisplayName("un accusé porte sa date; nom et fonction tiennent en 128 caractères")
        void accuseBornes() {
            assertThatThrownBy(() -> new AccuseDeReception(null, "M. T.", "Archiviste"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccuseDeReception(ENGAGEMENT, "n".repeat(AccuseDeReception.LONGUEUR_MAXIMALE + 1),
                    "Archiviste")).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("128");
            assertThat(new AccuseDeReception(ENGAGEMENT, "n".repeat(AccuseDeReception.LONGUEUR_MAXIMALE), "A")
                    .signataire()).hasSize(128);
        }
    }
}
