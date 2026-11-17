package ca.vinaitsolution.telesoin.domain.tache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Invariantes de la tâche de suivi (section 8 de l'avis, décision AD-25).
 *
 * <p>Deux propriétés portent tout le reste : une tâche a toujours un porteur, et une tâche ne
 * disparaît jamais sans motif. Les tests ci-dessous les éprouvent par leurs violations, seule façon
 * de vérifier qu'une règle refuse effectivement quelque chose.
 */
@DisplayName("Tâche de suivi")
class TacheTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement SQ_CN =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-08-18T12:00:00Z");
    private static final Instant DEMAIN = MAINTENANT.plus(Duration.ofDays(1));

    private static Tache ouvrir(String assigneA, IdentifiantEquipe equipe) {
        return Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN, "Rappeler l'usager", DEMAIN,
                assigneA, equipe, OrigineTache.MANUELLE, null, "inf.tremblay"), MAINTENANT);
    }

    @Nested
    @DisplayName("Ouverture")
    class Ouverture {

        @Test
        @DisplayName("porte son origine, son auteur et son échéance")
        void ouvertureNominale() {
            Tache tache = ouvrir("inf.tremblay", null);

            assertThat(tache.etat()).isEqualTo(EtatTache.A_FAIRE);
            assertThat(tache.origine()).isEqualTo(OrigineTache.MANUELLE);
            assertThat(tache.assigneA()).contains("inf.tremblay");
            assertThat(tache.equipeAssignee()).isEmpty();
            assertThat(tache.faitDeclencheur()).isEmpty();
            assertThat(tache.creePar()).isEqualTo("inf.tremblay");
            assertThat(tache.creeeA()).isEqualTo(MAINTENANT);
            assertThat(tache.identifiant()).isNotNull();
            assertThat(tache.usager()).isEqualTo(USAGER);
            assertThat(tache.etablissement()).isEqualTo(SQ_CN);
        }

        @Test
        @DisplayName("accepte une équipe comme porteur à défaut d'intervenant nommé")
        void porteeParUneEquipe() {
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());

            Tache tache = ouvrir(null, equipe);

            assertThat(tache.assigneA()).isEmpty();
            assertThat(tache.equipeAssignee()).contains(equipe);
        }

        @Test
        @DisplayName("refuse une tâche sans porteur : personne ne la ferait")
        void refuseSansPorteur() {
            assertThatThrownBy(() -> ouvrir(null, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("intervenant ou, à défaut, par une équipe");
            assertThatThrownBy(() -> ouvrir("   ", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une tâche sans échéance : elle ne remonterait jamais dans la file")
        void refuseSansEcheance() {
            assertThatThrownBy(() -> Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN, "Sans date",
                    null, "inf.tremblay", null, OrigineTache.MANUELLE, null, "inf.tremblay"),
                    MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("échéance");
        }

        @Test
        @DisplayName("refuse une tâche sans usager, sans établissement ou sans auteur")
        void refuseLesChampsManquants() {
            assertThatThrownBy(() -> Tache.ouvrir(new Tache.Ouverture(null, SQ_CN, "X", DEMAIN,
                    "a", null, OrigineTache.MANUELLE, null, "auteur"), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Tache.ouvrir(new Tache.Ouverture(USAGER, null, "X", DEMAIN,
                    "a", null, OrigineTache.MANUELLE, null, "auteur"), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN, "X", DEMAIN,
                    "a", null, OrigineTache.MANUELLE, null, " "), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("imputable");
        }

        @Test
        @DisplayName("refuse un libellé vide ou démesuré")
        void libelleBorne() {
            assertThatThrownBy(() -> Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN, " ", DEMAIN,
                    "a", null, OrigineTache.MANUELLE, null, "auteur"), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("libellé");

            assertThatThrownBy(() -> Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN,
                    "x".repeat(501), DEMAIN, "a", null, OrigineTache.MANUELLE, null, "auteur"),
                    MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("500 caractères");
        }

        @Test
        @DisplayName("retombe sur l'origine manuelle lorsqu'aucune n'est précisée")
        void origineParDefaut() {
            Tache tache = Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN, "X", DEMAIN,
                    "inf.tremblay", null, null, null, "inf.tremblay"), MAINTENANT);

            assertThat(tache.origine()).isEqualTo(OrigineTache.MANUELLE);
        }

        @Test
        @DisplayName("conserve le fait qui l'a déclenchée, pour permettre le dédoublonnage")
        void conserveLeFait() {
            UUID alerte = UUID.randomUUID();

            Tache tache = Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN, "Traiter", DEMAIN,
                    "inf.tremblay", null, OrigineTache.ALERTE, alerte, "inf.tremblay"), MAINTENANT);

            assertThat(tache.faitDeclencheur()).contains(alerte);
            assertThat(tache.origine().libelle()).isEqualTo("Dérivée d'une alerte");
        }
    }

    @Nested
    @DisplayName("Cycle de vie")
    class CycleDeVie {

        @Test
        @DisplayName("démarre puis s'achève, en consignant son auteur de clôture")
        void nominal() {
            Tache tache = ouvrir("inf.tremblay", null);

            tache.demarrer();
            assertThat(tache.etat()).isEqualTo(EtatTache.EN_COURS);

            tache.terminer("inf.lavoie", DEMAIN);
            assertThat(tache.etat()).isEqualTo(EtatTache.FAITE);
            assertThat(tache.cloturePar()).contains("inf.lavoie");
            assertThat(tache.clotureeA()).contains(DEMAIN);
            assertThat(tache.motifDeCloture()).isEmpty();
        }

        @Test
        @DisplayName("s'annule avec un motif, jamais sans")
        void annulation() {
            Tache tache = ouvrir("inf.tremblay", null);

            assertThatThrownBy(() -> tache.annuler("  ", "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("écarté ou oublié");
            assertThatThrownBy(() -> tache.annuler(null, "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);

            tache.annuler("  Usager rappelé entre-temps  ", "inf.tremblay", MAINTENANT);

            assertThat(tache.etat()).isEqualTo(EtatTache.ANNULEE);
            assertThat(tache.motifDeCloture()).contains("Usager rappelé entre-temps");
        }

        @Test
        @DisplayName("ne se rouvre pas une fois terminale")
        void etatTerminal() {
            Tache faite = ouvrir("inf.tremblay", null);
            faite.terminer("inf.tremblay", MAINTENANT);

            assertThatThrownBy(faite::demarrer)
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà");
            assertThatThrownBy(() -> faite.terminer("inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> faite.annuler("Trop tard", "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);

            Tache annulee = ouvrir("inf.tremblay", null);
            annulee.annuler("Sans objet", "inf.tremblay", MAINTENANT);
            assertThatThrownBy(annulee::demarrer).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("se réassigne et se reporte")
        void reassignationEtReport() {
            Tache tache = ouvrir("inf.tremblay", null);

            tache.assigner("inf.lavoie", null);
            assertThat(tache.assigneA()).contains("inf.lavoie");

            Instant apres = DEMAIN.plus(Duration.ofDays(3));
            tache.reporterA(apres);
            assertThat(tache.echeance()).isEqualTo(apres);

            tache.renommer("Nouveau libellé");
            assertThat(tache.libelle()).isEqualTo("Nouveau libellé");
        }

        @Test
        @DisplayName("est en retard dès que son échéance est passée, jamais une fois close")
        void retard() {
            Tache tache = ouvrir("inf.tremblay", null);

            assertThat(tache.estEnRetardA(MAINTENANT)).isFalse();
            assertThat(tache.estEnRetardA(DEMAIN.plus(Duration.ofHours(1)))).isTrue();

            tache.terminer("inf.tremblay", DEMAIN);
            assertThat(tache.estEnRetardA(DEMAIN.plus(Duration.ofDays(10))))
                    .as("une tâche faite n'est plus en retard, elle est faite")
                    .isFalse();
        }

        @Test
        @DisplayName("se reconstitue depuis la persistance dans son état exact")
        void reconstitution() {
            UUID identifiant = UUID.randomUUID();
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());

            Tache tache = Tache.reconstituer(identifiant, USAGER, SQ_CN, OrigineTache.PARC,
                    null, "magasin", MAINTENANT,
                    new Tache.EtatPersisteTache(EtatTache.ANNULEE, "Récupérer l'appareil", DEMAIN,
                            null, equipe, "Appareil rendu", "magasin", DEMAIN));

            assertThat(tache.identifiant()).isEqualTo(identifiant);
            assertThat(tache.etat()).isEqualTo(EtatTache.ANNULEE);
            assertThat(tache.equipeAssignee()).contains(equipe);
            assertThat(tache.motifDeCloture()).contains("Appareil rendu");
            assertThat(tache.assigneA()).isEmpty();
        }
    }

    @Nested
    @DisplayName("États et origines")
    class EnumerationsLisibles {

        @Test
        @DisplayName("distinguent les états terminaux des états ouverts")
        void etatsTerminaux() {
            assertThat(EtatTache.A_FAIRE.estTerminale()).isFalse();
            assertThat(EtatTache.EN_COURS.estTerminale()).isFalse();
            assertThat(EtatTache.FAITE.estTerminale()).isTrue();
            assertThat(EtatTache.ANNULEE.estTerminale()).isTrue();
        }

        @Test
        @DisplayName("portent toutes un libellé lisible : aucun écran n'a à les traduire")
        void libelles() {
            for (EtatTache etat : EtatTache.values()) {
                assertThat(etat.libelle()).isNotBlank();
            }
            for (OrigineTache origine : OrigineTache.values()) {
                assertThat(origine.libelle()).isNotBlank();
            }
        }
    }
}
