package ca.vinaitsolution.telesoin.application.cyclevie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.CyclesDeVieDEssai;
import ca.vinaitsolution.telesoin.domain.cyclevie.CycleDeVieInvalide;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.DepotCyclesDeVie;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Cycles de vie : amorçage, publication, administration (DYN-08)")
class CyclesDeVieApplicationTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantEtablissement BSL = new IdentifiantEtablissement("SQ-BSL");
    private static final String TACHE = CycleDeVieDesTaches.OBJET;

    private final CyclesDeVieDEssai essai = new CyclesDeVieDEssai();
    private final CyclesDeVie cycles = essai.cycles();
    private final GererLesCyclesDeVie gerer = new GererLesCyclesDeVie(cycles, essai.permissions());

    private static ContexteAutorisation en(Role role) {
        return new ContexteAutorisation("admin.gim", GIM, Set.of(), EnumSet.of(role));
    }

    private static DefinitionDeCycleDeVie.Contenu defaut() {
        return CycleDeVieDesTaches.DECLARATION.parDefaut();
    }

    @Test
    @DisplayName("la première lecture sème le cycle par défaut en version 1, une fois, par établissement")
    void amorcage() {
        DefinitionDeCycleDeVie premiere = cycles.enVigueur(GIM, TACHE);
        assertThat(premiere.version()).isEqualTo(1);
        assertThat(premiere.publiePar()).isEqualTo(CyclesDeVie.AUTEUR_DU_DEFAUT);
        assertThat(cycles.enVigueur(GIM, TACHE)).isEqualTo(premiere);
        assertThat(cycles.version(BSL, TACHE, 1).contenu()).isEqualTo(defaut());
        assertThat(essai.versions(GIM, TACHE)).hasSize(1);
    }

    @Test
    @DisplayName("l'administration publie la version suivante; l'ancienne reste lisible")
    void publication() {
        DefinitionDeCycleDeVie publiee = gerer.publier(en(Role.ROLE_TS_ADMINISTRATION), TACHE, defaut());

        assertThat(publiee.version()).isEqualTo(2);
        assertThat(publiee.publiePar()).isEqualTo("admin.gim");
        GererLesCyclesDeVie.VueObjet vue = gerer.consulter(en(Role.ROLE_TS_ADMINISTRATION), TACHE);
        assertThat(vue.versions()).extracting(DefinitionDeCycleDeVie::version).containsExactly(2, 1);
        assertThat(vue.natures()).containsExactly("ANNULEE", "A_FAIRE", "EN_COURS", "FAITE");
        assertThat(vue.naturesTerminales()).containsExactly("ANNULEE", "FAITE");
        assertThat(vue.natureInitiale()).isEqualTo("A_FAIRE");
        assertThat(gerer.objets(en(Role.ROLE_TS_ADMINISTRATION))).containsExactly(TACHE);
        assertThat(cycles.version(GIM, TACHE, 1).version()).isEqualTo(1);
    }

    @Test
    @DisplayName("refuse : sans la permission, un objet inconnu, une version absente")
    void refus() {
        assertThatThrownBy(() -> gerer.objets(en(Role.ROLE_TS_INTERVENANT))).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.publier(en(Role.ROLE_TS_ADMINISTRATION).avecPermissions(Set.of()), TACHE, defaut()))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.consulter(en(Role.ROLE_TS_ADMINISTRATION), "demande"))
                .isInstanceOf(CycleDeVieInvalide.class).hasMessageContaining("« demande »");
        assertThatThrownBy(() -> cycles.version(GIM, TACHE, 7)).hasMessageContaining("La version 7");
    }

    @Test
    @DisplayName("DYN-09 : l'écran lit les permissions exigibles sous sa propre permission, non sous celle des rôles")
    void permissionsExigibles() {
        ContexteAutorisation sansAdministrerLesRoles = en(Role.ROLE_TS_PARC)
                .avecPermissions(Set.of("plateforme.cycles-de-vie.administrer"));

        assertThat(gerer.permissionsExigibles(sansAdministrerLesRoles))
                .containsExactly(CyclesDeVieDEssai.PERMISSION_MEDICALE, CyclesDeVieDEssai.PERMISSION_DES_TACHES);
        assertThatThrownBy(() -> gerer.permissionsExigibles(en(Role.ROLE_TS_INTERVENANT)))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("deux publications simultanées : la seconde est refusée; deux semis simultanés : le second relit")
    void concurrence() {
        DepotCyclesDeVie quiRefuse = new DepotCyclesDeVie() {
            @Override
            public List<DefinitionDeCycleDeVie> versions(IdentifiantEtablissement etablissement, String objet) {
                return essai.versions(etablissement, objet);
            }

            @Override
            public Optional<DefinitionDeCycleDeVie> version(IdentifiantEtablissement etablissement, String objet, int n) {
                return essai.version(etablissement, objet, n);
            }

            @Override
            public boolean publier(IdentifiantEtablissement etablissement, DefinitionDeCycleDeVie definition) {
                // Un autre traitement a déjà écrit ce numéro.
                essai.publier(etablissement, definition);
                return false;
            }
        };
        CyclesDeVie enConcurrence = new CyclesDeVie(List.of(CycleDeVieDesTaches.DECLARATION), quiRefuse,
                CatalogueDesModules.constituer(List.of(
                        ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule.declarer("telesurveillance", "1",
                                Set.of(), Set.of("tache"), true).avecPermissions("taches.gerer"))),
                Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

        assertThat(enConcurrence.enVigueur(GIM, TACHE).version()).isEqualTo(1);
        assertThatThrownBy(() -> new GererLesCyclesDeVie(enConcurrence, essai.permissions()).publier(en(Role.ROLE_TS_ADMINISTRATION), TACHE,
                defaut())).isInstanceOf(CycleDeVieInvalide.class).hasMessageContaining("rechargez");
    }
}
