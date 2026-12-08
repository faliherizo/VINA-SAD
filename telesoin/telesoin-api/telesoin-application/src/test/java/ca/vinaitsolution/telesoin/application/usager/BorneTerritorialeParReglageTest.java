package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.TypeDeChamp;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * QR-06, US-600 : la borne territoriale tirée du réglage de l'établissement, éteint par défaut, et les
 * territoires de l'intervenant lus de son port d'attache et des points de service de ses équipes actives.
 */
@DisplayName("Borne territoriale du dossier, par réglage d'établissement (US-600, ADR-0197)")
class BorneTerritorialeParReglageTest {

    private static final IdentifiantEtablissement GASPESIE = new IdentifiantEtablissement("SQ-GIM");
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-01-15T12:00:00Z"), ZoneOffset.UTC);
    private static final IdentifiantUsager DE_GASPE = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantUsager DU_ROCHER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantUsager DE_LA_HAUTE = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantUsager SANS_TERRITOIRE = new IdentifiantUsager(UUID.randomUUID());

    private final ParametresDEssai depotParametres = new ParametresDEssai(HORLOGE);
    private final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    private final SocleOrganisationnelEnMemoire.Ports ports = new SocleOrganisationnelEnMemoire.Ports();
    private final SocleOrganisationnelEnMemoire.Rattachements rattachements =
            new SocleOrganisationnelEnMemoire.Rattachements();
    private BorneTerritorialeParReglage borne;
    private Equipe equipeDuRocher;

    @BeforeEach
    void preparer() {
        CatalogueDesModules catalogue = CatalogueDesModules.constituer(List.of(
                DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true),
                DescripteurDeModule.declarer(BorneTerritorialeParReglage.MODULE, "1", Set.of("plateforme"),
                        Set.of("usager"), false).avecParametres(BorneTerritorialeParReglage.champ())));
        ParametresDEtablissement parametres = new ParametresDEtablissement(catalogue, depotParametres, HORLOGE);
        borne = new BorneTerritorialeParReglage(
                new BorneTerritorialeParReglage.Sources(parametres, organisation, ports, rattachements));

        organisation.enregistrerPointDeService(new PointDeService("CLSC-GASPE", GASPESIE, "cote-de-gaspe",
                "CLSC de Gaspé", "Gaspé"));
        organisation.enregistrerPointDeService(new PointDeService("CLSC-CHANDLER", GASPESIE, "rocher-perce",
                "CLSC de Chandler", "Chandler"));
        ports.enregistrer(new PortDAttache(GASPESIE, "inf.gagnon", "clsc-gaspe"));
        equipeDuRocher = Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()), GASPESIE, "CLSC-CHANDLER",
                "SAD Rocher-Percé", Set.of("inf.gagnon", "inf.roy"));
        organisation.enregistrerEquipe(equipeDuRocher);

        rattacher(DE_GASPE, "COTE-DE-GASPE");
        rattacher(DU_ROCHER, "rocher-perce");
        rattacher(DE_LA_HAUTE, "HAUTE-GASPESIE");
        rattachements.enregistrer(RattachementDeLUsager.aucun(SANS_TERRITOIRE, GASPESIE));
    }

    private void rattacher(IdentifiantUsager usager, String territoire) {
        rattachements.enregistrer(new RattachementDeLUsager(usager, GASPESIE, Optional.of(territoire), Set.of()));
    }

    private void allumer() {
        depotParametres.avec(GASPESIE, BorneTerritorialeParReglage.MODULE,
                BorneTerritorialeParReglage.ACCES_LIMITE_AU_TERRITOIRE, "true");
    }

    private static ContexteAutorisation de(String personne) {
        return new ContexteAutorisation(personne, GASPESIE, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));
    }

    @Test
    @DisplayName("le module déclare un booléen éteint par défaut : rien n'est borné tant que l'établissement ne l'allume")
    void eteinteParDefaut() {
        assertThat(BorneTerritorialeParReglage.champ().type()).isEqualTo(TypeDeChamp.BOOLEEN);
        assertThat(BorneTerritorialeParReglage.champ().defaut()).isEqualTo("false");

        assertThatCode(() -> borne.exiger(de("inf.gagnon"), DE_LA_HAUTE)).doesNotThrowAnyException();
        assertThatCode(() -> borne.exiger(de("sans.port"), DE_GASPE)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("allumée : le territoire du port d'attache et celui des équipes actives s'ouvrent, les autres non")
    void allumee() {
        allumer();

        assertThatCode(() -> borne.exiger(de("inf.gagnon"), DE_GASPE)).as("port d'attache").doesNotThrowAnyException();
        assertThatCode(() -> borne.exiger(de("inf.gagnon"), DU_ROCHER)).as("équipe").doesNotThrowAnyException();
        assertThatCode(() -> borne.exiger(de("inf.roy"), DU_ROCHER)).as("équipe seule").doesNotThrowAnyException();
        assertThatThrownBy(() -> borne.exiger(de("inf.roy"), DE_GASPE)).isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("hors de vos territoires");
        assertThatThrownBy(() -> borne.exiger(de("inf.gagnon"), DE_LA_HAUTE)).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("allumée : une équipe désactivée cesse d'ouvrir son territoire")
    void equipeDesactivee() {
        allumer();
        equipeDuRocher.desactiver();
        organisation.enregistrerEquipe(equipeDuRocher);

        assertThatThrownBy(() -> borne.exiger(de("inf.gagnon"), DU_ROCHER)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> borne.exiger(de("inf.roy"), DU_ROCHER)).isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("aucun territoire ne vous situe");
    }

    @Test
    @DisplayName("allumée : l'usager sans territoire — rattaché sans territoire ou jamais rattaché — reste lisible")
    void usagerSansTerritoire() {
        allumer();

        assertThatCode(() -> borne.exiger(de("inf.roy"), SANS_TERRITOIRE)).doesNotThrowAnyException();
        assertThatCode(() -> borne.exiger(de("sans.port"), new IdentifiantUsager(UUID.randomUUID())))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("allumée : un port d'attache sur une unité inconnue ne situe personne")
    void uniteInconnue() {
        allumer();
        ports.enregistrer(new PortDAttache(GASPESIE, "inf.levesque", "CLSC-DISPARU"));

        assertThatThrownBy(() -> borne.exiger(de("inf.levesque"), DE_GASPE)).isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("aucun territoire ne vous situe");
    }
}
