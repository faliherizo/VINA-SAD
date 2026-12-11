package ca.vinaitsolution.telesoin.domain.rapport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** US-618, critère 11.2 (ADR-0220) : les détails déclarés par les rapports, et leur registre par inscription. */
@DisplayName("Détail des indicateurs : déclarations et registre (US-618)")
class CatalogueDesDetailsTest {

    private static final List<DetailOffert> DECLARES = List.of(DetailsDesRapports.DELAIS_DES_DEMANDES,
            DetailsDesRapports.USAGERS_EN_ATTENTE, DetailsDesRapports.DUREE_ATTENTE,
            DetailsDesRapports.ACTIVITE_CLINIQUE, DetailsDesRapports.ADHESION, DetailsDesRapports.ALERTES,
            DetailsDesRapports.PARC, DetailsDesRapports.UTILISATION);

    private static SourceDuDetail source(DetailOffert offert) {
        return new SourceDuDetail() {
            @Override
            public DetailOffert offert() {
                return offert;
            }

            @Override
            public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                              Map<String, String> ligne, PorteeDeLecture portee) {
                return List.of();
            }
        };
    }

    @Nested
    @DisplayName("Registre")
    class Registre {

        @Test
        @DisplayName("un rapport offre son détail parce qu'une source s'y inscrit")
        void inscription() {
            SourceDuDetail alertes = source(DetailsDesRapports.ALERTES);
            CatalogueDesDetails catalogue = new CatalogueDesDetails(List.of(alertes));

            assertThat(catalogue.offert(TypeRapport.ALERTES)).contains(DetailsDesRapports.ALERTES);
            assertThat(catalogue.exiger(TypeRapport.ALERTES)).isSameAs(alertes);
            assertThat(catalogue.offert(TypeRapport.PARC)).isEmpty();
            assertThatThrownBy(() -> catalogue.exiger(TypeRapport.PARC)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'offre pas de détail");
        }

        @Test
        @DisplayName("deux sources pour un même rapport sont refusées")
        void doublon() {
            assertThatThrownBy(() -> new CatalogueDesDetails(List.of(source(DetailsDesRapports.PARC),
                    source(DetailsDesRapports.PARC)))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("inscrit deux fois");
        }

        @Test
        @DisplayName("les huit rapports du catalogue déclarent chacun un détail")
        void tousDeclares() {
            CatalogueDesDetails catalogue = new CatalogueDesDetails(DECLARES.stream()
                    .map(CatalogueDesDetailsTest::source).toList());

            assertThat(Arrays.stream(TypeRapport.values()).filter(type -> catalogue.offert(type).isEmpty()))
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("Déclarations")
    class Declarations {

        @Test
        @DisplayName("un détail nominatif commence par l'usager et l'équipe, et sa portée d'équipe s'applique")
        void nominatifs() {
            assertThat(DECLARES.stream().filter(offert -> offert.elements().nominatifs())).allSatisfy(offert -> {
                assertThat(offert.colonnes()).extracting(TypeRapport.ColonneRapport::nom).startsWith("usager", "equipe");
                assertThat(offert.droit().porteeDEquipe()).isTrue();
            });
            assertThat(DetailsDesRapports.PARC.elements().nominatifs()).isFalse();
            assertThat(DetailsDesRapports.UTILISATION.elements().nominatifs()).isFalse();
        }

        @Test
        @DisplayName("chaque détail se lit sous le droit de la liste d'origine")
        void droits() {
            assertThat(DetailsDesRapports.ALERTES.droit().permission()).isEqualTo("telesurveillance.alertes.consulter");
            assertThat(DetailsDesRapports.ACTIVITE_CLINIQUE.droit().permission())
                    .isEqualTo("dossier-sante.dossier.consulter");
            assertThat(DetailsDesRapports.ADHESION.droit().permission()).isEqualTo("telesurveillance.cohorte.consulter");
            assertThat(DetailsDesRapports.PARC.droit().permission()).isEqualTo("objets-connectes.parc.consulter");
            assertThat(DetailsDesRapports.UTILISATION.droit().roles())
                    .containsExactly(Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
            assertThat(DetailsDesRapports.DUREE_ATTENTE.droit()).isEqualTo(DetailsDesRapports.USAGERS_EN_ATTENTE.droit());
        }

        @Test
        @DisplayName("le droit nomme sa permission et au moins un rôle de départ")
        void droitIncomplet() {
            for (Runnable creation : List.<Runnable>of(
                    () -> new DroitDesDonnees(null, Set.of(Role.ROLE_TS_PILOTAGE), true),
                    () -> new DroitDesDonnees(" ", Set.of(Role.ROLE_TS_PILOTAGE), true),
                    () -> new DroitDesDonnees("x.y.z", null, true),
                    () -> new DroitDesDonnees("x.y.z", Set.of(), true))) {
                assertThatThrownBy(creation::run).isInstanceOf(RegleMetierViolee.class);
            }
        }

        @Test
        @DisplayName("un détail offert nomme son rapport, ses éléments, son droit, et des dimensions du rapport")
        void detailIncomplet() {
            ElementsDuDetail elements = DetailsDesRapports.PARC.elements();
            DroitDesDonnees droit = DetailsDesRapports.PARC.droit();
            List<String> dimensions = List.of("famille");
            for (Runnable creation : Stream.<Runnable>of(
                    () -> new DetailOffert(null, dimensions, elements, droit),
                    () -> new DetailOffert(TypeRapport.PARC, dimensions, null, droit),
                    () -> new DetailOffert(TypeRapport.PARC, dimensions, elements, null),
                    () -> new DetailOffert(TypeRapport.PARC, List.of(), elements, droit),
                    () -> new DetailOffert(TypeRapport.PARC, List.of("usager"), elements, droit)).toList()) {
                assertThatThrownBy(creation::run).isInstanceOf(RegleMetierViolee.class);
            }
        }

        @Test
        @DisplayName("un détail nominatif qui ne commence pas par l'usager et l'équipe est refusé")
        void teteNominative() {
            List<TypeRapport.ColonneRapport> colonnes = List.of(new TypeRapport.ColonneRapport("equipe", "É", "texte"),
                    new TypeRapport.ColonneRapport("usager", "U", "texte"));
            assertThatThrownBy(() -> new ElementsDuDetail(colonnes, true, null)).isInstanceOf(RegleMetierViolee.class);
            assertThat(new ElementsDuDetail(colonnes, false, null).colonnes()).hasSize(2);
        }

        @Test
        @DisplayName("l'écran d'un élément remplace sa référence et son usager; un élément sans écran n'a pas de lien")
        void lien() {
            IdentifiantUsager usager = new IdentifiantUsager(new UUID(618, 1));
            LigneDeDetail note = new LigneDeDetail("n-1", usager, new IdentifiantEquipe(new UUID(618, 2)), List.of());

            assertThat(DetailsDesRapports.ACTIVITE_CLINIQUE.elements().lien(note))
                    .contains("/usagers/" + usager + "/notes-et-formulaires");
            assertThat(DetailsDesRapports.DUREE_ATTENTE.elements().lien(note)).contains("/demandes/n-1");
            assertThat(DetailsDesRapports.PARC.elements().lien(LigneDeDetail.anonyme("SN-1", List.of()))).isEmpty();
            assertThat(new ElementsDuDetail(List.of(), false, "/x/{usager}").lien(LigneDeDetail.anonyme("r", List.of())))
                    .contains("/x/");
        }
    }
}
