package ca.vinaitsolution.telesoin.domain.billetterie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Demande de soutien numérotée et suivie (Devis 14.1, 14.2; Contrat 10.19; ADR-0105)")
class BilletDeSoutienTest {

    static final Instant H0 = Instant.parse("2026-11-24T14:00:00Z");
    static final IdentifiantEtablissement CN = IdentifiantEtablissement.capitaleNationale();
    static final NumeroDeReference NUMERO = NumeroDeReference.de(2026, 123);
    static final SaisieDeLaDemande SAISIE = new SaisieDeLaDemande(CategorieDeDemande.ANOMALIE, "Agenda vide",
            "L'agenda de l'équipe ne s'affiche plus depuis ce matin.", PrioriteDeSoutien.P2);
    static final OccurrenceDIncident OCCURRENCE = new OccurrenceDIncident(new EmpreinteDAlerte("a1b2c3d4e5f60718"),
            H0, "TelesoinSondeSynthetiqueEnEchec", "La sonde échoue.");

    private static final AtomicLong FAITS = new AtomicLong();

    static Geste geste(String par, long minutes) {
        return new Geste(new UUID(0, FAITS.incrementAndGet()), par, H0.plusSeconds(minutes * 60));
    }

    static BilletDeSoutien ouvert() {
        return BilletDeSoutien.ouvrir(new Ouverture(UUID.randomUUID(), NUMERO, geste("louise", 0)), CN, SAISIE);
    }

    static BilletDeSoutien resolu() {
        return ouvert().qualifier(geste("soutien.a", 5), PrioriteDeSoutien.P3)
                .prendreEnCharge(geste("soutien.a", 10)).resoudre(geste("soutien.a", 60), "Index reconstruit.");
    }

    @Nested
    @DisplayName("Numéro de référence")
    class Numero {

        @Test
        @DisplayName("SOU-AAAA-NNNNNN, l'année puis le rang sur six chiffres")
        void forme() {
            assertThat(NumeroDeReference.de(2026, 123).valeur()).isEqualTo("SOU-2026-000123");
            assertThat(NumeroDeReference.de(2027, 999_999).annee()).isEqualTo(2027);
            assertThat(new NumeroDeReference("SOU-2026-000001").annee()).isEqualTo(2026);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"SOU-2026-000000", "SOU-26-000001", "XYZ-2026-000001", "SOU-2026-0000012"})
        @DisplayName("toute autre forme est refusée")
        void malforme(String valeur) {
            assertThatThrownBy(() -> new NumeroDeReference(valeur)).isInstanceOf(RegleMetierViolee.class);
        }

        @ParameterizedTest
        @CsvSource({"1999, 1", "10000, 1", "2026, 0", "2026, 1000000"})
        @DisplayName("une année ou un rang hors des bornes est refusé")
        void bornes(int annee, long rang) {
            assertThatThrownBy(() -> NumeroDeReference.de(annee, rang)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Saisie et faits")
    class Saisie {

        @Test
        @DisplayName("objet et description sont épurés; catégorie et gravité sont exigées")
        void saisie() {
            assertThat(new SaisieDeLaDemande(CategorieDeDemande.UTILISATION, "  Objet ", " Description  ",
                    PrioriteDeSoutien.P4)).extracting(SaisieDeLaDemande::objet, SaisieDeLaDemande::description)
                    .containsExactly("Objet", "Description");
            assertThatThrownBy(() -> new SaisieDeLaDemande(null, "o", "d", PrioriteDeSoutien.P4))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SaisieDeLaDemande(CategorieDeDemande.UTILISATION, "o", "d", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SaisieDeLaDemande(CategorieDeDemande.UTILISATION, null, "d",
                    PrioriteDeSoutien.P4)).hasMessageContaining("objet");
            assertThatThrownBy(() -> new SaisieDeLaDemande(CategorieDeDemande.UTILISATION, "x".repeat(201), "d",
                    PrioriteDeSoutien.P4)).hasMessageContaining("objet");
            assertThatThrownBy(() -> new SaisieDeLaDemande(CategorieDeDemande.UTILISATION, "o", null,
                    PrioriteDeSoutien.P4)).hasMessageContaining("description");
            assertThatThrownBy(() -> new SaisieDeLaDemande(CategorieDeDemande.UTILISATION, "o", "x".repeat(4001),
                    PrioriteDeSoutien.P4)).hasMessageContaining("description");
        }

        @Test
        @DisplayName("libellés des catégories et définitions des priorités; seuls P1 et P2 sont des urgences")
        void listes() {
            assertThat(CategorieDeDemande.SECURITE.libelle()).isEqualTo("Sécurité ou confidentialité");
            assertThat(PrioriteDeSoutien.P1.definition()).contains("inopérante");
            assertThat(PrioriteDeSoutien.P1.estUrgente()).isTrue();
            assertThat(PrioriteDeSoutien.P2.estUrgente()).isTrue();
            assertThat(PrioriteDeSoutien.P3.estUrgente()).isFalse();
            assertThat(PrioriteDeSoutien.P4.estUrgente()).isFalse();
        }

        @Test
        @DisplayName("un fait porte son auteur et son instant; texte, priorité et note interne selon sa nature")
        void faits() {
            UUID id = UUID.randomUUID();
            assertThat(new EvenementDuBillet(id, NatureDeLEvenement.OUVERTURE, "a", H0, null, false,
                    Optional.empty()).texte()).isEmpty();
            assertThatThrownBy(() -> new EvenementDuBillet(null, NatureDeLEvenement.OUVERTURE, "a", H0, "", false,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EvenementDuBillet(id, null, "a", H0, "", false, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EvenementDuBillet(id, NatureDeLEvenement.OUVERTURE, null, H0, "", false,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EvenementDuBillet(id, NatureDeLEvenement.OUVERTURE, " ", H0, "", false,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EvenementDuBillet(id, NatureDeLEvenement.OUVERTURE, "a", null, "", false,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EvenementDuBillet(id, NatureDeLEvenement.OUVERTURE, "a", H0, "", false,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EvenementDuBillet(id, NatureDeLEvenement.COMMENTAIRE, "a", H0, "  ", false,
                    Optional.empty())).hasMessageContaining("texte");
            assertThatThrownBy(() -> new EvenementDuBillet(id, NatureDeLEvenement.OUVERTURE, "a", H0,
                    "x".repeat(4001), false, Optional.empty())).hasMessageContaining("texte");
            assertThatThrownBy(() -> new EvenementDuBillet(id, NatureDeLEvenement.QUALIFICATION, "a", H0, "", false,
                    Optional.empty())).hasMessageContaining("priorité");
            assertThatThrownBy(() -> new EvenementDuBillet(id, NatureDeLEvenement.OUVERTURE, "a", H0, "", false,
                    Optional.of(PrioriteDeSoutien.P1))).hasMessageContaining("priorité");
            assertThatThrownBy(() -> new EvenementDuBillet(id, NatureDeLEvenement.RESOLUTION, "a", H0, "fait", true,
                    Optional.empty())).hasMessageContaining("interne");
        }

        @Test
        @DisplayName("geste, ouverture et occurrence portent ce qui les identifie")
        void identites() {
            assertThatThrownBy(() -> new Geste(null, "a", H0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Geste(UUID.randomUUID(), null, H0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Geste(UUID.randomUUID(), "", H0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Geste(UUID.randomUUID(), "a", null)).isInstanceOf(RegleMetierViolee.class);
            Geste geste = geste("a", 0);
            assertThatThrownBy(() -> new Ouverture(null, NUMERO, geste)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Ouverture(UUID.randomUUID(), null, geste))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Ouverture(UUID.randomUUID(), NUMERO, null))
                    .isInstanceOf(RegleMetierViolee.class);
            EmpreinteDAlerte empreinte = OCCURRENCE.empreinte();
            assertThat(new OccurrenceDIncident(empreinte, H0, "A", null).resume()).isEmpty();
            assertThatThrownBy(() -> new OccurrenceDIncident(null, H0, "A", ""))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OccurrenceDIncident(empreinte, null, "A", ""))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OccurrenceDIncident(empreinte, H0, null, ""))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OccurrenceDIncident(empreinte, H0, " ", ""))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Cycle de la demande")
    class Cycle {

        @Test
        @DisplayName("ouverte par une personne : numérotée, ouverte, sans priorité ni prise en charge")
        void ouverture() {
            BilletDeSoutien billet = ouvert();
            assertThat(billet.numero()).isEqualTo(NUMERO);
            assertThat(billet.identifiant()).isNotNull();
            assertThat(billet.etablissement()).contains(CN);
            assertThat(billet.demandeur()).isEqualTo("louise");
            assertThat(billet.saisie()).isEqualTo(SAISIE);
            assertThat(billet.incident()).isEmpty();
            assertThat(billet.etat()).isEqualTo(EtatDuBillet.OUVERT);
            assertThat(billet.ouvertA()).isEqualTo(H0);
            assertThat(billet.priorite()).isEmpty();
            assertThat(billet.prisEnChargeA()).isEmpty();
            assertThat(billet.resoluA()).isEmpty();
            assertThat(billet.incidentRetabliA()).isEmpty();
            assertThat(billet.dernier().nature()).isEqualTo(NatureDeLEvenement.OUVERTURE);
        }

        @Test
        @DisplayName("qualifiée, prise en charge, commentée, résolue puis fermée; l'historique ne fait que s'allonger")
        void cycleComplet() {
            BilletDeSoutien billet = ouvert().qualifier(geste("soutien.a", 5), PrioriteDeSoutien.P3)
                    .prendreEnCharge(geste("soutien.a", 10))
                    .commenter(geste("soutien.a", 20), "Piste : index de l'agenda.", true)
                    .commenter(geste("louise", 25), "Merci.", false)
                    .qualifier(geste("soutien.a", 30), PrioriteDeSoutien.P2);
            assertThat(billet.etat()).isEqualTo(EtatDuBillet.PRIS_EN_CHARGE);
            assertThat(billet.priorite()).contains(PrioriteDeSoutien.P2);
            assertThat(billet.prisEnChargeA()).contains(H0.plusSeconds(600));
            assertThat(billet.evenementsPublics()).hasSize(billet.evenements().size() - 1)
                    .noneMatch(EvenementDuBillet::interne);

            BilletDeSoutien resolu = billet.resoudre(geste("soutien.a", 60), "Index reconstruit.");
            assertThat(resolu.etat()).isEqualTo(EtatDuBillet.RESOLU);
            assertThat(resolu.resoluA()).contains(H0.plusSeconds(3600));
            BilletDeSoutien ferme = resolu.fermer(geste("louise", 90));
            assertThat(ferme.etat()).isEqualTo(EtatDuBillet.FERME);
            assertThat(ferme.resoluA()).contains(H0.plusSeconds(3600));
            assertThat(ferme.evenements()).hasSize(8).startsWith(billet.evenements().toArray(EvenementDuBillet[]::new));
        }

        @Test
        @DisplayName("un geste hors de son état est refusé")
        void transitionsRefusees() {
            BilletDeSoutien billet = ouvert();
            assertThatThrownBy(() -> billet.resoudre(geste("s", 1), "x")).hasMessageContaining("prise en charge");
            assertThatThrownBy(() -> billet.fermer(geste("s", 1))).hasMessageContaining("résolue se ferme");
            assertThatThrownBy(() -> billet.rouvrir(geste("s", 1), "x", Optional.empty()))
                    .hasMessageContaining("résolue se rouvre");
            BilletDeSoutien pris = billet.prendreEnCharge(geste("s", 1));
            assertThatThrownBy(() -> pris.prendreEnCharge(geste("s", 2))).hasMessageContaining("ouverte se prend");
            BilletDeSoutien resolu = pris.resoudre(geste("s", 3), "fait");
            assertThatThrownBy(() -> resolu.qualifier(geste("s", 4), PrioriteDeSoutien.P1))
                    .hasMessageContaining("non résolue");
            assertThatThrownBy(() -> resolu.qualifier(geste("s", 4), null)).hasMessageContaining("niveau");
            BilletDeSoutien ferme = resolu.fermer(geste("s", 5));
            assertThatThrownBy(() -> ferme.commenter(geste("s", 6), "x", false)).hasMessageContaining("fermée");
            assertThatThrownBy(() -> ferme.rattacher(geste("s", 6), OCCURRENCE)).hasMessageContaining("fermée");
            assertThat(ferme.noterLeRetablissement(geste(BilletDeSoutien.SUPERVISION, 7)).etat())
                    .isEqualTo(EtatDuBillet.FERME);
        }

        @Test
        @DisplayName("une suite de faits impossible est refusée à la construction")
        void reconstructionRefusee() {
            Ouverture ouverture = new Ouverture(UUID.randomUUID(), NUMERO, geste("louise", 0));
            EvenementDuBillet ouvertureFait = EvenementDuBillet.simple(UUID.randomUUID(), NatureDeLEvenement.OUVERTURE,
                    "louise", H0);
            EvenementDuBillet prise = EvenementDuBillet.simple(UUID.randomUUID(), NatureDeLEvenement.PRISE_EN_CHARGE,
                    "s", H0);
            Optional<IdentifiantEtablissement> cn = Optional.of(CN);
            assertThatThrownBy(() -> new BilletDeSoutien(ouverture, cn, SAISIE, Optional.empty(), List.of(prise)))
                    .hasMessageContaining("commence par son ouverture");
            assertThatThrownBy(() -> new BilletDeSoutien(ouverture, cn, SAISIE, Optional.empty(),
                    List.of(ouvertureFait, ouvertureFait))).hasMessageContaining("qu'une fois");
            assertThatThrownBy(() -> new BilletDeSoutien(ouverture, cn, SAISIE, Optional.empty(), List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new BilletDeSoutien(ouverture, cn, SAISIE, Optional.empty(), null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new BilletDeSoutien(null, cn, SAISIE, Optional.empty(), List.of(ouvertureFait)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new BilletDeSoutien(ouverture, null, SAISIE, Optional.empty(),
                    List.of(ouvertureFait))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new BilletDeSoutien(ouverture, cn, null, Optional.empty(),
                    List.of(ouvertureFait))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new BilletDeSoutien(ouverture, cn, SAISIE, null, List.of(ouvertureFait)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new BilletDeSoutien(ouverture, Optional.empty(), SAISIE, Optional.empty(),
                    List.of(ouvertureFait))).hasMessageContaining("supervision");
        }
    }

    @Nested
    @DisplayName("Réouverture")
    class Reouverture {

        @Test
        @DisplayName("sans délai fixé : une demande résolue se rouvre, une demande fermée non")
        void sansDelai() {
            BilletDeSoutien rouvert = resolu().rouvrir(geste("louise", 600), "Le problème revient.", Optional.empty());
            assertThat(rouvert.etat()).isEqualTo(EtatDuBillet.PRIS_EN_CHARGE);
            assertThat(rouvert.resoluA()).isEmpty();
            BilletDeSoutien ferme = resolu().fermer(geste("louise", 70));
            assertThatThrownBy(() -> ferme.rouvrir(geste("louise", 80), "Encore.", Optional.empty()))
                    .hasMessageContaining("fermée ne se rouvre pas");
        }

        @Test
        @DisplayName("avec un délai : rouverte, même fermée, jusqu'au délai après la résolution; au-delà, refusée")
        void avecDelai() {
            Optional<Duration> septJours = Optional.of(Duration.ofDays(7));
            BilletDeSoutien ferme = resolu().fermer(geste("louise", 70));
            assertThat(ferme.rouvrir(geste("louise", 60 + 7 * 24 * 60), "Encore.", septJours).etat())
                    .isEqualTo(EtatDuBillet.PRIS_EN_CHARGE);
            assertThatThrownBy(() -> ferme.rouvrir(geste("louise", 61 + 7 * 24 * 60), "Encore.", septJours))
                    .hasMessageContaining("délai de réouverture est écoulé");
            assertThatThrownBy(() -> ferme.rouvrir(geste("louise", 80), " ", septJours))
                    .hasMessageContaining("texte");
        }
    }

    @Nested
    @DisplayName("Demandes de la supervision")
    class Supervision {

        @Test
        @DisplayName("une alerte P1 ouvre une demande sans établissement, catégorie incident, qualifiée d'emblée")
        void ouverture() {
            BilletDeSoutien billet = BilletDeSoutien.ouvrirPourUnIncident(new Ouverture(UUID.randomUUID(), NUMERO,
                    geste(BilletDeSoutien.SUPERVISION, 0)), OCCURRENCE, PrioriteDeSoutien.P1, UUID.randomUUID());
            assertThat(billet.etablissement()).isEmpty();
            assertThat(billet.incident()).contains(OCCURRENCE);
            assertThat(billet.saisie().categorie()).isEqualTo(CategorieDeDemande.INCIDENT);
            assertThat(billet.saisie().objet()).isEqualTo("Alerte TelesoinSondeSynthetiqueEnEchec");
            assertThat(billet.saisie().description()).isEqualTo("La sonde échoue.");
            assertThat(billet.priorite()).contains(PrioriteDeSoutien.P1);
            assertThat(billet.etat()).isEqualTo(EtatDuBillet.OUVERT);
            assertThat(billet.demandeur()).isEqualTo(BilletDeSoutien.SUPERVISION);
        }

        @Test
        @DisplayName("sans résumé de la règle, la description nomme l'alerte; occurrence et priorité sont exigées")
        void sansResume() {
            OccurrenceDIncident sansResume = new OccurrenceDIncident(OCCURRENCE.empreinte(), H0, "RegleX", "");
            Ouverture ouverture = new Ouverture(UUID.randomUUID(), NUMERO, geste(BilletDeSoutien.SUPERVISION, 0));
            assertThat(BilletDeSoutien.ouvrirPourUnIncident(ouverture, sansResume, PrioriteDeSoutien.P2,
                    UUID.randomUUID()).saisie().description()).isEqualTo("Alerte de la supervision : RegleX");
            assertThatThrownBy(() -> BilletDeSoutien.ouvrirPourUnIncident(ouverture, null, PrioriteDeSoutien.P2,
                    UUID.randomUUID())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> BilletDeSoutien.ouvrirPourUnIncident(ouverture, sansResume, null,
                    UUID.randomUUID())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> BilletDeSoutien.ouvrirPourUnIncident(ouverture, sansResume,
                    PrioriteDeSoutien.P2, null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une nouvelle occurrence se rattache; le rétablissement se note sans résoudre la demande")
        void rattachementEtRetablissement() {
            BilletDeSoutien billet = BilletDeSoutien.ouvrirPourUnIncident(new Ouverture(UUID.randomUUID(), NUMERO,
                    geste(BilletDeSoutien.SUPERVISION, 0)), OCCURRENCE, PrioriteDeSoutien.P1, UUID.randomUUID());
            BilletDeSoutien suivi = billet.rattacher(geste(BilletDeSoutien.SUPERVISION, 30), new OccurrenceDIncident(
                            OCCURRENCE.empreinte(), H0.plusSeconds(1800), OCCURRENCE.alerte(), ""))
                    .noterLeRetablissement(geste(BilletDeSoutien.SUPERVISION, 45));
            assertThat(suivi.evenements()).extracting(EvenementDuBillet::nature).endsWith(
                    NatureDeLEvenement.RATTACHEMENT_D_INCIDENT, NatureDeLEvenement.RETABLISSEMENT_D_INCIDENT);
            assertThat(suivi.evenements().get(2).texte()).contains("TelesoinSondeSynthetiqueEnEchec");
            assertThat(suivi.incidentRetabliA()).contains(H0.plusSeconds(2700));
            assertThat(suivi.etat()).isEqualTo(EtatDuBillet.OUVERT);
        }
    }
}
