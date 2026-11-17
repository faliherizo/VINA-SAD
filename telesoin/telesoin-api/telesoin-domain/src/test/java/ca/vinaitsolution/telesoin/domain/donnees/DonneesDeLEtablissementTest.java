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
import org.junit.jupiter.params.provider.ValueSource;

/**
 * FONC-S03, FONC-S04, FONC-T07 — paquet d'export, sa preuve, et le registre des demandes de
 * transmission avec le délai fixé par l'organisme.
 */
@DisplayName("Données de l'établissement : paquet et demandes de transmission")
class DonneesDeLEtablissementTest {

    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    /** 17 novembre, 10 h à Québec. */
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), QUEBEC);
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final Empreinte EMPREINTE = new Empreinte("a".repeat(64));
    private static final UUID PAQUET = UUID.fromString("0f0f0f0f-0000-4000-8000-000000000001");

    private static FichierDuPaquet fichier(String nom, long lignes) {
        return new FichierDuPaquet(nom, lignes, 120, EMPREINTE);
    }

    private static EnTeteDuPaquet entete() {
        return new EnTeteDuPaquet(PAQUET, CAPITALE, HORLOGE.instant(), "admin.cn");
    }

    private static ContenuDuPaquet contenu() {
        return new ContenuDuPaquet("045-donnees-de-l-etablissement",
                List.of(fichier("donnees/usager.csv", 3), fichier("manifeste.json", 0)), EMPREINTE, 4096);
    }

    private static Consignation consignation() {
        return new Consignation(UUID.randomUUID(), CAPITALE, "admin.cn", HORLOGE.instant());
    }

    private static TermesDeLaDemande termes(LocalDate recueLe, LocalDate echeance) {
        return new TermesDeLaDemande("Dossiers des usagers suivis en 2026", recueLe, echeance);
    }

    private static DemandeDeTransmission demandeEcheantLe(LocalDate echeance) {
        return DemandeDeTransmission.consigner(consignation(),
                termes(LocalDate.of(2026, 11, 10), echeance), HORLOGE);
    }

    @Nested
    @DisplayName("Paquet")
    class Paquet {

        @Test
        @DisplayName("compte les lignes de tous ses fichiers et constitue la remise de sa demande")
        void lignesEtRemise() {
            PaquetDeDonnees paquet = new PaquetDeDonnees(entete(), contenu(), Optional.of(UUID.randomUUID()));

            assertThat(paquet.contenu().lignes()).isEqualTo(3);
            assertThat(paquet.remise()).isEqualTo(new Remise(PAQUET, HORLOGE.instant(), EMPREINTE));
        }

        @Test
        @DisplayName("sans demande, la demande servie est absente — jamais nulle")
        void sansDemande() {
            assertThat(new PaquetDeDonnees(entete(), contenu(), null).demande()).isEmpty();
        }

        @Test
        @DisplayName("la liste des fichiers est figée")
        void fichiersFiges() {
            assertThatThrownBy(() -> contenu().fichiers().add(fichier("x.csv", 1)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("refuse un paquet incomplet")
        void incomplet() {
            assertThatThrownBy(() -> new PaquetDeDonnees(null, contenu(), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PaquetDeDonnees(entete(), null, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse un en-tête sans identifiant, établissement, date ou auteur")
        void enteteIncomplet() {
            Instant maintenant = HORLOGE.instant();
            assertThatThrownBy(() -> new EnTeteDuPaquet(null, CAPITALE, maintenant, "a"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EnTeteDuPaquet(PAQUET, null, maintenant, "a"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EnTeteDuPaquet(PAQUET, CAPITALE, null, "a"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EnTeteDuPaquet(PAQUET, CAPITALE, maintenant, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EnTeteDuPaquet(PAQUET, CAPITALE, maintenant, " "))
                    .hasMessageContaining("compte");
        }

        @Test
        @DisplayName("refuse un contenu sans version, sans fichier, sans empreinte ou vide")
        void contenuIncomplet() {
            List<FichierDuPaquet> fichiers = List.of(fichier("manifeste.json", 0));
            assertThatThrownBy(() -> new ContenuDuPaquet(null, fichiers, EMPREINTE, 1))
                    .hasMessageContaining("version");
            assertThatThrownBy(() -> new ContenuDuPaquet(" ", fichiers, EMPREINTE, 1))
                    .hasMessageContaining("version");
            assertThatThrownBy(() -> new ContenuDuPaquet("045", null, EMPREINTE, 1))
                    .hasMessageContaining("manifeste");
            assertThatThrownBy(() -> new ContenuDuPaquet("045", List.of(), EMPREINTE, 1))
                    .hasMessageContaining("manifeste");
            assertThatThrownBy(() -> new ContenuDuPaquet("045", fichiers, null, 1))
                    .hasMessageContaining("empreinte");
            assertThatThrownBy(() -> new ContenuDuPaquet("045", fichiers, EMPREINTE, 0))
                    .hasMessageContaining("taille");
        }

        @Test
        @DisplayName("refuse un fichier sans nom, aux comptes négatifs ou sans empreinte")
        void fichierInvalide() {
            assertThatThrownBy(() -> new FichierDuPaquet(null, 0, 0, EMPREINTE)).hasMessageContaining("nom");
            assertThatThrownBy(() -> new FichierDuPaquet(" ", 0, 0, EMPREINTE)).hasMessageContaining("nom");
            assertThatThrownBy(() -> new FichierDuPaquet("a.csv", -1, 0, EMPREINTE))
                    .hasMessageContaining("négatifs");
            assertThatThrownBy(() -> new FichierDuPaquet("a.csv", 0, -1, EMPREINTE))
                    .hasMessageContaining("négatifs");
            assertThatThrownBy(() -> new FichierDuPaquet("a.csv", 0, 0, null)).hasMessageContaining("empreinte");
        }

        @Test
        @DisplayName("refuse une remise sans paquet, sans date ou sans empreinte")
        void remiseIncomplete() {
            Instant maintenant = HORLOGE.instant();
            assertThatThrownBy(() -> new Remise(null, maintenant, EMPREINTE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Remise(PAQUET, null, EMPREINTE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Remise(PAQUET, maintenant, null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Demande de transmission")
    class Demande {

        @Test
        @DisplayName("avant l'échéance : en cours, avec les jours restants")
        void enCours() {
            DemandeDeTransmission demande = demandeEcheantLe(LocalDate.of(2026, 11, 20));

            assertThat(demande.estRemise()).isFalse();
            assertThat(demande.situation(HORLOGE)).isEqualTo(SituationDeLaDemande.EN_COURS);
            assertThat(demande.joursRestants(HORLOGE)).isEqualTo(3);
        }

        @Test
        @DisplayName("le jour de l'échéance : encore en cours, zéro jour restant")
        void jourDeLEcheance() {
            DemandeDeTransmission demande = demandeEcheantLe(LocalDate.of(2026, 11, 17));

            assertThat(demande.situation(HORLOGE)).isEqualTo(SituationDeLaDemande.EN_COURS);
            assertThat(demande.joursRestants(HORLOGE)).isZero();
        }

        @Test
        @DisplayName("passé l'échéance sans remise : dépassée, jours restants négatifs")
        void depassee() {
            DemandeDeTransmission demande = demandeEcheantLe(LocalDate.of(2026, 11, 15));

            assertThat(demande.situation(HORLOGE)).isEqualTo(SituationDeLaDemande.ECHEANCE_DEPASSEE);
            assertThat(demande.joursRestants(HORLOGE)).isEqualTo(-2);
        }

        @Test
        @DisplayName("remise à 21 h à Québec le jour de l'échéance : dans le délai, bien qu'il soit le lendemain en UTC")
        void remiseLeSoirDeLEcheance() {
            DemandeDeTransmission demande = demandeEcheantLe(LocalDate.of(2026, 11, 17))
                    .remettre(new Remise(PAQUET, Instant.parse("2026-11-18T02:00:00Z"), EMPREINTE));

            assertThat(demande.estRemise()).isTrue();
            assertThat(demande.situation(HORLOGE)).isEqualTo(SituationDeLaDemande.REMISE_DANS_LE_DELAI);
        }

        @Test
        @DisplayName("remise après l'échéance : remise en retard")
        void remiseEnRetard() {
            DemandeDeTransmission demande = demandeEcheantLe(LocalDate.of(2026, 11, 15))
                    .remettre(new Remise(PAQUET, HORLOGE.instant(), EMPREINTE));

            assertThat(demande.situation(HORLOGE)).isEqualTo(SituationDeLaDemande.REMISE_EN_RETARD);
        }

        @Test
        @DisplayName("une demande n'est remise qu'une fois")
        void uneSeuleRemise() {
            DemandeDeTransmission remise = demandeEcheantLe(LocalDate.of(2026, 11, 20))
                    .remettre(new Remise(PAQUET, HORLOGE.instant(), EMPREINTE));

            assertThatThrownBy(() -> remise.remettre(new Remise(UUID.randomUUID(), HORLOGE.instant(), EMPREINTE)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà reçu sa remise");
        }

        @Test
        @DisplayName("une demande ne peut pas avoir été reçue dans le futur")
        void receptionFuture() {
            TermesDeLaDemande demain = termes(LocalDate.of(2026, 11, 18), LocalDate.of(2026, 11, 30));

            assertThatThrownBy(() -> DemandeDeTransmission.consigner(consignation(), demain, HORLOGE))
                    .hasMessageContaining("future");
        }

        @Test
        @DisplayName("sans remise, la remise est absente — jamais nulle; consignation et termes sont exigés")
        void construction() {
            assertThat(new DemandeDeTransmission(consignation(),
                    termes(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 2)), null).remise()).isEmpty();
            TermesDeLaDemande termes = termes(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 2));
            assertThatThrownBy(() -> new DemandeDeTransmission(null, termes, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeTransmission(consignation(), null, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Termes et consignation")
    class Termes {

        @Test
        @DisplayName("l'objet est épuré de ses blancs; l'échéance peut être le jour de la réception")
        void objetEpure() {
            TermesDeLaDemande termes = new TermesDeLaDemande("  Dossiers 2026  ", LocalDate.of(2026, 11, 1),
                    LocalDate.of(2026, 11, 1));

            assertThat(termes.objet()).isEqualTo("Dossiers 2026");
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   "})
        @DisplayName("refuse un objet vide")
        void objetVide(String objet) {
            LocalDate jour = LocalDate.of(2026, 11, 1);
            assertThatThrownBy(() -> new TermesDeLaDemande(objet, jour, jour)).hasMessageContaining("objet");
        }

        @Test
        @DisplayName("refuse un objet absent ou trop long")
        void objetAbsentOuTropLong() {
            LocalDate jour = LocalDate.of(2026, 11, 1);
            String tropLong = "x".repeat(TermesDeLaDemande.LONGUEUR_MAXIMALE_DE_L_OBJET + 1);
            assertThatThrownBy(() -> new TermesDeLaDemande(null, jour, jour)).hasMessageContaining("objet");
            assertThatThrownBy(() -> new TermesDeLaDemande(tropLong, jour, jour)).hasMessageContaining("500");
            assertThat(new TermesDeLaDemande("x".repeat(500), jour, jour).objet()).hasSize(500);
        }

        @Test
        @DisplayName("refuse des dates absentes, ou une échéance antérieure à la réception")
        void dates() {
            LocalDate jour = LocalDate.of(2026, 11, 2);
            assertThatThrownBy(() -> new TermesDeLaDemande("o", null, jour)).hasMessageContaining("réception");
            assertThatThrownBy(() -> new TermesDeLaDemande("o", jour, null)).hasMessageContaining("réception");
            assertThatThrownBy(() -> new TermesDeLaDemande("o", jour, jour.minusDays(1)))
                    .hasMessageContaining("précéder");
        }

        @Test
        @DisplayName("refuse une consignation sans identifiant, établissement, date ou auteur")
        void consignationIncomplete() {
            UUID id = UUID.randomUUID();
            Instant a = HORLOGE.instant();
            assertThatThrownBy(() -> new Consignation(null, CAPITALE, "x", a)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Consignation(id, null, "x", a)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Consignation(id, CAPITALE, "x", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Consignation(id, CAPITALE, null, a)).hasMessageContaining("compte");
            assertThatThrownBy(() -> new Consignation(id, CAPITALE, " ", a)).hasMessageContaining("compte");
        }
    }
}
