package ca.vinaitsolution.telesoin.application.rapport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.FonctionnaliteNonOfferte;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleInactif;
import ca.vinaitsolution.telesoin.domain.rapport.CatalogueDesDetails;
import ca.vinaitsolution.telesoin.domain.rapport.DepotRapports;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.Rapport;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Catalogue et production des rapports.
 *
 * <p>Deux habilitations différentes pour deux gestes qui se ressemblent, et c'est le cœur de ce qui
 * est vérifié ici : <strong>consulter le catalogue</strong> n'expose aucune donnée — seulement les
 * titres et les colonnes des rapports possibles —, tandis que <strong>produire</strong> un rapport
 * agrège les données de plusieurs usagers. Confondre les deux ouvrirait l'agrégat par la porte du
 * catalogue. Le catalogue ouvre l'écran des rapports (DYN-09) : il n'admet donc que les rôles qui
 * ouvraient l'écran, comme le faisait déjà la porte du transport.
 */
@DisplayName("Rapports")
class ProduireUnRapportTest {

    /** Tous les modules facultatifs offerts : ces essais portent sur autre chose que le catalogue. */
    private static final ModulesOfferts TOUS_OFFERTS = (contexte, module) -> true;
    /** Aucun détail inscrit : ces essais portent sur le catalogue et la production. */
    private static final CatalogueDesDetails DETAILS = new CatalogueDesDetails(List.of());


    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant FIN = Instant.parse("2026-08-24T12:00:00Z");
    private static final PortefeuilleRapport PORTEFEUILLE =
            new PortefeuilleRapport(FIN.minus(Duration.ofDays(30)), FIN, null, null);

    private static ContexteAutorisation contexte(Role... roles) {
        return new ContexteAutorisation("qui", CIUSSS, Set.of(), Set.of(roles));
    }

    /** Retient ce qui lui a été demandé : c'est ce qui prouve que la garde n'a pas laissé passer. */
    private static final class RapportsEnMemoire implements DepotRapports {

        private final List<TypeRapport> demandes = new ArrayList<>();

        @Override
        public Rapport produire(ContexteAutorisation contexte, TypeRapport type,
                                PortefeuilleRapport portefeuille) {
            demandes.add(type);
            // Une ligne aussi large que le type en déclare de colonnes : le domaine refuse le
            // contraire, et il a raison — un rapport dont les lignes ne correspondent pas à ses
            // en-têtes se lit de travers sans jamais se signaler.
            return new Rapport(type, portefeuille,
                    List.of(type.colonnes().stream().map(colonne -> "valeur").toList()), FIN);
        }
    }

    @Test
    @DisplayName("le catalogue décrit chaque type de rapport et ses colonnes")
    void catalogueComplet() {
        List<ProduireUnRapport.VueTypeRapport> catalogue =
                new ProduireUnRapport(new RapportsEnMemoire(), TOUS_OFFERTS, (contexte, fonctionnalite) -> true, DETAILS).catalogue(contexte(Role.ROLE_TS_PILOTAGE));

        assertThat(catalogue).hasSize(TypeRapport.values().length);
        assertThat(catalogue).allSatisfy(vue -> {
            assertThat(vue.code()).isNotBlank();
            assertThat(vue.titre()).isNotBlank();
            assertThat(vue.description()).isNotBlank();
            assertThat(vue.colonnes()).isNotEmpty();
        });
    }

    @Test
    @DisplayName("les colonnes annoncées sont exactement celles du type, dans le même ordre")
    void colonnesAlignees() {
        // Le catalogue est ce sur quoi l'écran construit ses en-têtes. Décalé, il fait lire une
        // colonne sous le titre d'une autre.
        List<ProduireUnRapport.VueTypeRapport> catalogue =
                new ProduireUnRapport(new RapportsEnMemoire(), TOUS_OFFERTS, (contexte, fonctionnalite) -> true, DETAILS).catalogue(contexte(Role.ROLE_TS_EXTRACTION));

        for (TypeRapport type : TypeRapport.values()) {
            ProduireUnRapport.VueTypeRapport vue = catalogue.stream()
                    .filter(candidat -> candidat.code().equals(type.code()))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Type non catalogué : " + type));

            assertThat(vue.colonnes().stream().map(ProduireUnRapport.VueColonne::nom))
                    .as("colonnes du rapport %s", type.code())
                    .containsExactlyElementsOf(type.colonnes().stream()
                            .map(colonne -> colonne.nom()).toList());
        }
    }

    @Test
    @DisplayName("produire un rapport transmet le type et le portefeuille demandés")
    void productionTransmetLaDemande() {
        RapportsEnMemoire depot = new RapportsEnMemoire();

        Rapport rapport = new ProduireUnRapport(depot, TOUS_OFFERTS, (contexte, fonctionnalite) -> true, DETAILS).executer(contexte(Role.ROLE_TS_PILOTAGE),
                TypeRapport.ACTIVITE_CLINIQUE, PORTEFEUILLE);

        assertThat(depot.demandes).containsExactly(TypeRapport.ACTIVITE_CLINIQUE);
        assertThat(rapport.type()).isEqualTo(TypeRapport.ACTIVITE_CLINIQUE);
        assertThat(rapport.portefeuille()).isEqualTo(PORTEFEUILLE);
        assertThat(rapport.lignes()).singleElement()
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST)
                .hasSize(TypeRapport.ACTIVITE_CLINIQUE.colonnes().size());
    }

    @Test
    @DisplayName("US-567 : un type de rapport retiré à l'établissement n'est ni offert ni produit; les autres oui")
    void rapportRetire() {
        RapportsEnMemoire depot = new RapportsEnMemoire();
        ProduireUnRapport sansUtilisation = new ProduireUnRapport(depot, TOUS_OFFERTS,
                (contexte, fonctionnalite) -> !fonctionnalite.equals(TypeRapport.UTILISATION.fonctionnalite()), DETAILS);

        assertThat(sansUtilisation.catalogue(contexte(Role.ROLE_TS_PILOTAGE)))
                .extracting(ProduireUnRapport.VueTypeRapport::code)
                .doesNotContain("utilisation")
                .contains("activite_clinique", "delais_des_demandes");
        assertThatThrownBy(() -> sansUtilisation.executer(contexte(Role.ROLE_TS_PILOTAGE), TypeRapport.UTILISATION,
                PORTEFEUILLE))
                .isInstanceOf(FonctionnaliteNonOfferte.class)
                .hasMessageContaining("rapports.utilisation");
        assertThat(depot.demandes).isEmpty();
    }

    @Test
    @DisplayName("ADR-0166 : sans télésurveillance ni objets connectés, leurs rapports ne sont ni offerts ni produits")
    void rapportsDesModulesFacultatifs() {
        RapportsEnMemoire depot = new RapportsEnMemoire();
        ProduireUnRapport sansModulesFacultatifs = new ProduireUnRapport(depot, (contexte, module) -> false,
                (contexte, fonctionnalite) -> true, DETAILS);

        assertThat(sansModulesFacultatifs.catalogue(contexte(Role.ROLE_TS_PILOTAGE)))
                .extracting(ProduireUnRapport.VueTypeRapport::code)
                .doesNotContain("adhesion", "alertes", "parc")
                .contains("activite_clinique", "delais_des_demandes", "utilisation");
        assertThatThrownBy(() -> sansModulesFacultatifs.executer(contexte(Role.ROLE_TS_PILOTAGE), TypeRapport.PARC,
                PORTEFEUILLE))
                .isInstanceOf(ModuleInactif.class)
                .hasMessageContaining("objets-connectes");
        assertThatThrownBy(() -> sansModulesFacultatifs.executer(contexte(Role.ROLE_TS_PILOTAGE),
                TypeRapport.ALERTES, PORTEFEUILLE))
                .isInstanceOf(ModuleInactif.class)
                .hasMessageContaining("telesurveillance");
        assertThat(depot.demandes).isEmpty();
        assertThat(sansModulesFacultatifs.executer(contexte(Role.ROLE_TS_PILOTAGE), TypeRapport.ACTIVITE_CLINIQUE,
                PORTEFEUILLE).type()).isEqualTo(TypeRapport.ACTIVITE_CLINIQUE);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ROLE_TS_PILOTAGE", "ROLE_TS_EXTRACTION"})
    @DisplayName("le catalogue s'ouvre aux rôles de l'écran des rapports")
    void catalogueOuvertAuxRolesDeLEcran(Role role) {
        assertThat(new ProduireUnRapport(new RapportsEnMemoire(), TOUS_OFFERTS, (contexte, fonctionnalite) -> true, DETAILS).catalogue(contexte(role)))
                .isNotEmpty();
    }

    @Test
    @DisplayName("un rôle personnalisé qui porte la consultation des rapports lit le catalogue, sans produire")
    void catalogueParPermission() {
        RapportsEnMemoire depot = new RapportsEnMemoire();
        ContexteAutorisation personnalise = contexte(Role.ROLE_TS_PROCHE)
                .avecPermissions(Set.of("rapports.rapports.consulter"));

        assertThat(new ProduireUnRapport(depot, TOUS_OFFERTS, (contexte, fonctionnalite) -> true, DETAILS).catalogue(personnalise)).hasSize(TypeRapport.values().length);
        assertThatThrownBy(() -> new ProduireUnRapport(depot, TOUS_OFFERTS, (contexte, fonctionnalite) -> true, DETAILS).executer(personnalise,
                TypeRapport.ACTIVITE_CLINIQUE, PORTEFEUILLE)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> new ProduireUnRapport(depot, TOUS_OFFERTS, (contexte, fonctionnalite) -> true, DETAILS).catalogue(contexte(Role.ROLE_TS_PILOTAGE)
                .avecPermissions(Set.of("rapports.rapports.produire")))).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("mais produire lui est refusé : un rapport agrège plusieurs usagers")
    void productionFermeeALIntervenante() {
        /*
         * C'est la distinction que ce test protège. Une seule habilitation pour les deux gestes
         * aurait paru plus simple, et aurait donné à qui suit ses propres dossiers un agrégat
         * portant sur tous les usagers de l'établissement.
         */
        RapportsEnMemoire depot = new RapportsEnMemoire();

        assertThatThrownBy(() -> new ProduireUnRapport(depot, TOUS_OFFERTS, (contexte, fonctionnalite) -> true, DETAILS).executer(
                contexte(Role.ROLE_TS_INTERVENANT), TypeRapport.ACTIVITE_CLINIQUE, PORTEFEUILLE))
                .isInstanceOf(AccesRefuse.class);

        assertThat(depot.demandes).as("rien n'a été produit avant le refus").isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ROLE_TS_USAGER", "ROLE_TS_PROCHE",
            "ROLE_TS_MILIEU_VIE", "ROLE_TS_PARC", "ROLE_TS_ADMINISTRATION", "ROLE_TS_INTERVENANT"})
    @DisplayName("ni le catalogue ni la production ne sont ouverts au reste")
    void toutRefuseAuReste(Role role) {
        RapportsEnMemoire depot = new RapportsEnMemoire();

        assertThatThrownBy(() -> new ProduireUnRapport(depot, TOUS_OFFERTS, (contexte, fonctionnalite) -> true, DETAILS).catalogue(contexte(role)))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> new ProduireUnRapport(depot, TOUS_OFFERTS, (contexte, fonctionnalite) -> true, DETAILS).executer(contexte(role),
                TypeRapport.ACTIVITE_CLINIQUE, PORTEFEUILLE))
                .isInstanceOf(AccesRefuse.class);
    }
}
