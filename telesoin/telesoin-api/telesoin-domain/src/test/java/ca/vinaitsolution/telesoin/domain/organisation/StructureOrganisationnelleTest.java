package ca.vinaitsolution.telesoin.domain.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Invariantes de la structure organisationnelle (section 8 de l'avis, décision AD-21).
 *
 * <p>Ces règles sont testées ici plutôt qu'à travers l'API parce qu'elles ne dépendent d'aucune
 * infrastructure : ce sont des propriétés du modèle, et elles doivent tenir quel que soit le chemin
 * emprunté pour y arriver.
 */
@DisplayName("Structure organisationnelle")
class StructureOrganisationnelleTest {

    private static final IdentifiantEtablissement SQ_CN =
            IdentifiantEtablissement.capitaleNationale();

    private static Equipe equipeAvec(String... membres) {
        return Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()), SQ_CN, "clsc-limoilou",
                "Équipe MPOC", Set.of(membres));
    }

    @Nested
    @DisplayName("Territoire")
    class Territoires {

        @Test
        @DisplayName("normalise son code en majuscules pour que la casse ne crée pas de doublon")
        void normaliseLeCode() {
            assertThat(new Territoire("qc-nord", SQ_CN, "  Québec nord  ").code()).isEqualTo("QC-NORD");
            assertThat(new Territoire("qc-nord", SQ_CN, "  Québec nord  ").libelle())
                    .isEqualTo("Québec nord");
        }

        @Test
        @DisplayName("exige un code, un établissement et un libellé")
        void exigeSesChamps() {
            assertThatThrownBy(() -> new Territoire(null, SQ_CN, "Nord"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("code");
            assertThatThrownBy(() -> new Territoire("  ", SQ_CN, "Nord"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Territoire("NORD", null, "Nord"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("établissement");
            assertThatThrownBy(() -> new Territoire("NORD", SQ_CN, " "))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("libellé");
        }
    }

    @Nested
    @DisplayName("Point de service")
    class PointsDeService {

        @Test
        @DisplayName("normalise ses codes et conserve son adresse")
        void normalise() {
            PointDeService point =
                    new PointDeService("clsc-1", SQ_CN, "qc-nord", " CLSC ", "1re Avenue");

            assertThat(point.code()).isEqualTo("CLSC-1");
            assertThat(point.codeTerritoire()).isEqualTo("QC-NORD");
            assertThat(point.libelle()).isEqualTo("CLSC");
            assertThat(point.adresse()).isEqualTo("1re Avenue");
        }

        @Test
        @DisplayName("exige un rattachement à un territoire")
        void exigeUnTerritoire() {
            assertThatThrownBy(() -> new PointDeService("CLSC", SQ_CN, null, "CLSC", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("territoire");
            assertThatThrownBy(() -> new PointDeService("CLSC", SQ_CN, "  ", "CLSC", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("exige un code, un établissement et un libellé")
        void exigeSesChamps() {
            assertThatThrownBy(() -> new PointDeService(" ", SQ_CN, "NORD", "CLSC", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("code");
            assertThatThrownBy(() -> new PointDeService("CLSC", null, "NORD", "CLSC", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("établissement");
            assertThatThrownBy(() -> new PointDeService("CLSC", SQ_CN, "NORD", null, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("libellé");
        }
    }

    @Nested
    @DisplayName("Équipe")
    class Equipes {

        @Test
        @DisplayName("se constitue avec au moins un membre et démarre active")
        void constitution() {
            Equipe equipe = equipeAvec("inf.tremblay");

            assertThat(equipe.estActive()).isTrue();
            assertThat(equipe.compte("inf.tremblay")).isTrue();
            assertThat(equipe.compte("inconnu")).isFalse();
            assertThat(equipe.codePointDeService()).isEqualTo("CLSC-LIMOILOU");
            assertThat(equipe.libelle()).isEqualTo("Équipe MPOC");
            assertThat(equipe.etablissement()).isEqualTo(SQ_CN);
            assertThat(equipe.identifiant()).isNotNull();
        }

        @Test
        @DisplayName("refuse d'exister sans membre : ses épisodes ne seraient consultés par personne")
        void refuseSansMembre() {
            assertThatThrownBy(() -> Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()),
                    SQ_CN, "CLSC", "Fantôme", Set.of()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("personne ne consulte");

            assertThatThrownBy(() -> Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()),
                    SQ_CN, "CLSC", "Fantôme", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("exige son identifiant, son établissement, son point de service et son libellé")
        void exigeSesChamps() {
            IdentifiantEquipe cle = new IdentifiantEquipe(UUID.randomUUID());
            Set<String> membres = Set.of("inf.tremblay");

            assertThatThrownBy(() -> Equipe.constituer(null, SQ_CN, "CLSC", "A", membres))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Equipe.constituer(cle, null, "CLSC", "A", membres))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Equipe.constituer(cle, SQ_CN, " ", "A", membres))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("point de service");
            assertThatThrownBy(() -> Equipe.constituer(cle, SQ_CN, "CLSC", " ", membres))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("libellé");
        }

        @Test
        @DisplayName("accepte d'ajouter puis de retirer un membre")
        void compositionMouvante() {
            Equipe equipe = equipeAvec("inf.tremblay");

            equipe.ajouterUnMembre(" inf.lavoie ");
            assertThat(equipe.membres()).contains("inf.lavoie").hasSize(2);

            equipe.retirerUnMembre("inf.lavoie");
            assertThat(equipe.membres()).containsExactly("inf.tremblay");
        }

        @Test
        @DisplayName("refuse un membre sans identifiant")
        void membreSansIdentifiant() {
            Equipe equipe = equipeAvec("inf.tremblay");

            assertThatThrownBy(() -> equipe.ajouterUnMembre(null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> equipe.ajouterUnMembre("   "))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse de retirer le dernier membre — les suivis resteraient sans personne")
        void refuseDeViderLEquipe() {
            Equipe equipe = equipeAvec("inf.tremblay");

            assertThatThrownBy(() -> equipe.retirerUnMembre("inf.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Désactivez l'équipe");
        }

        @Test
        @DisplayName("retirer un absent ne change rien et ne lève pas d'erreur")
        void retraitDUnAbsent() {
            Equipe equipe = equipeAvec("inf.tremblay", "inf.lavoie");

            equipe.retirerUnMembre("jamais.membre");

            assertThat(equipe.membres()).hasSize(2);
        }

        @Test
        @DisplayName("se renomme, se désactive et se réactive")
        void cycleDActivite() {
            Equipe equipe = equipeAvec("inf.tremblay");

            equipe.renommer("  Équipe insuffisance cardiaque  ");
            assertThat(equipe.libelle()).isEqualTo("Équipe insuffisance cardiaque");

            equipe.desactiver();
            assertThat(equipe.estActive()).isFalse();

            equipe.reactiver();
            assertThat(equipe.estActive()).isTrue();
        }

        @Test
        @DisplayName("refuse un libellé vide au renommage")
        void renommageVide() {
            Equipe equipe = equipeAvec("inf.tremblay");

            assertThatThrownBy(() -> equipe.renommer(" "))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> equipe.renommer(null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse de réactiver une équipe reconstituée sans membre")
        void reactivationSansMembre() {
            Equipe equipe = Equipe.reconstituer(new IdentifiantEquipe(UUID.randomUUID()), SQ_CN,
                    "CLSC", "Ancienne", Set.of(), false);

            assertThatThrownBy(equipe::reactiver)
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("sans membre");
        }

        @Test
        @DisplayName("se reconstitue depuis la persistance sans repasser par les règles de création")
        void reconstitution() {
            Equipe equipe = Equipe.reconstituer(new IdentifiantEquipe(UUID.randomUUID()), SQ_CN,
                    "CLSC", "Ancienne", null, false);

            assertThat(equipe.membres()).isEmpty();
            assertThat(equipe.estActive()).isFalse();
        }
    }
}
