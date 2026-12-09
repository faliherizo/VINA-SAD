package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.identite.PolitiqueDesMotsDePasse;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Paramètres d'établissement datés (DYN-05)")
class ParametresApplicationTest {

    /** 23 h 30 à Québec le 14 : déjà le 15 en UTC. Les dates d'effet suivent le calendrier local. */
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-01-15T04:30:00Z"), ZoneId.of("America/Toronto"));
    private static final LocalDate AUJOURDHUI = LocalDate.parse("2027-01-14");
    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantEtablissement BSL = new IdentifiantEtablissement("SQ-BSL");

    private final ParametresDEssai parametres = new ParametresDEssai(HORLOGE);
    private final DepotModulesDuTenant modules = new DepotModulesDuTenant() {
        @Override
        public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
            return ModulesDuTenant.aucun(etablissement);
        }

        @Override
        public void enregistrer(ModulesDuTenant modulesDuTenant) {
            throw new UnsupportedOperationException();
        }
    };
    /** Un libellé pour le module « identite » et son plancher de mot de passe; aucun pour « plateforme ». */
    private static final Map<String, String> LIBELLES = Map.of(
            "module.identite.libelle", "Identité et accès",
            "parametre.motDePasseLongueurMinimale.libelle", "Longueur minimale du mot de passe (caractères)");
    private final GererLesParametres gerer = new GererLesParametres(parametres.lecture(), parametres,
            new GererLesParametres.Declarations(ParametresDEssai.CATALOGUE,
                    cle -> java.util.Optional.ofNullable(LIBELLES.get(cle))),
            new GardeDesModules(ParametresDEssai.CATALOGUE, modules, vise -> HORLOGE));

    private static final ContexteAutorisation ADMINISTRATION = new ContexteAutorisation("admin.gim", GIM, Set.of(),
            EnumSet.of(Role.ROLE_TS_ADMINISTRATION));

    private static final EmpreinteMotDePasse EMPREINTES = new EmpreinteMotDePasse() {
        @Override
        public String calculer(String motDePasse) {
            return "#" + motDePasse;
        }

        @Override
        public boolean correspond(String motDePasse, String empreinte) {
            return empreinte.equals("#" + motDePasse);
        }
    };

    private GererLesParametres.VueModule identite() {
        return gerer.lister(ADMINISTRATION).stream().filter(module -> module.module().equals("identite")).findFirst()
                .orElseThrow();
    }

    @Test
    @DisplayName("liste les paramètres des modules offerts, leurs défauts en vigueur")
    void lister() {
        assertThat(gerer.lister(ADMINISTRATION)).extracting(GererLesParametres.VueModule::module)
                .containsExactly("identite", "plateforme");
        GererLesParametres.VueModule identite = identite();
        assertThat(identite.enVigueur()).containsEntry("motDePasseLongueurMinimale", "12");
        // Le plancher du mot de passe, puis les règles d'authentification (ADR-0025).
        assertThat(identite.champs()).extracting(VueChamp::minimum).startsWith(12L);
        assertThat(identite.historique()).isEmpty();
    }

    @Test
    @DisplayName("nomme chaque module et chaque paramètre par son libellé; à défaut de libellé, par sa clé")
    void libelles() {
        GererLesParametres.VueModule identite = identite();
        assertThat(identite.libelle()).isEqualTo("Identité et accès");
        assertThat(identite.champs()).filteredOn(champ -> champ.cle().equals("motDePasseLongueurMinimale"))
                .extracting(VueChamp::libelle).containsExactly("Longueur minimale du mot de passe (caractères)");
        assertThat(identite.champs()).filteredOn(champ -> !champ.cle().equals("motDePasseLongueurMinimale"))
                .allSatisfy(champ -> assertThat(champ.libelle()).isEqualTo(champ.cle()));
        assertThat(gerer.lister(ADMINISTRATION)).filteredOn(module -> module.module().equals("plateforme"))
                .extracting(GererLesParametres.VueModule::libelle).containsExactly("plateforme");
    }

    @Test
    @DisplayName("une valeur s'applique à sa date d'effet, en date de Québec; avant, elle est « à venir »")
    void dateDEffet() {
        GererLesParametres.VueValeur fixee = gerer.fixer(ADMINISTRATION, "identite", "motDePasseLongueurMinimale",
                "16", AUJOURDHUI.plusDays(1));

        assertThat(fixee.auteur()).isEqualTo("admin.gim");
        GererLesParametres.VueModule identite = identite();
        assertThat(identite.enVigueur()).containsEntry("motDePasseLongueurMinimale", "12");
        assertThat(identite.aVenir()).extracting(GererLesParametres.VueValeur::valeur).containsExactly("16");

        GererLesParametres.VueValeur immediate = gerer.fixer(ADMINISTRATION, "identite", "motDePasseLongueurMinimale",
                "14", null);
        assertThat(immediate.effectifDu()).isEqualTo(AUJOURDHUI);
        assertThat(parametres.lecture().enVigueur(GIM, "identite").entier("motDePasseLongueurMinimale")).isEqualTo(14);
        assertThat(identite().historique())
                .as("le plus récent d'abord, rien d'effacé").extracting(GererLesParametres.VueValeur::valeur)
                .containsExactly("16", "14");
    }

    @Test
    @DisplayName("refuse : date passée, valeur hors bornes, paramètre ou module inconnu, sans la permission")
    void refus() {
        assertThatThrownBy(() -> gerer.fixer(ADMINISTRATION, "identite", "motDePasseLongueurMinimale", "16",
                AUJOURDHUI.minusDays(1))).isInstanceOf(ConfigurationInvalide.class).hasMessageContaining("rétroactivement");
        assertThatThrownBy(() -> gerer.fixer(ADMINISTRATION, "identite", "motDePasseLongueurMinimale", "8", null))
                .as("jamais sous le plancher de la plateforme").hasMessageContaining("entre 12 et 64");
        assertThatThrownBy(() -> gerer.fixer(ADMINISTRATION, "identite", "inconnu", "1", null))
                .hasMessageContaining("pas de paramètre « inconnu »");
        assertThatThrownBy(() -> gerer.fixer(ADMINISTRATION, "inconnu", "x", "1", null))
                .isInstanceOf(RessourceIntrouvable.class);
        ContexteAutorisation pilote = new ContexteAutorisation("pilote", GIM, Set.of(), EnumSet.of(Role.ROLE_TS_PILOTAGE));
        assertThatThrownBy(() -> gerer.lister(pilote)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.fixer(pilote, "identite", "motDePasseLongueurMinimale", "16", null))
                .isInstanceOf(AccesRefuse.class);
        assertThat(identite().historique()).isEmpty();
    }

    @Test
    @DisplayName("la politique des mots de passe est celle de chaque établissement, jamais sous 12")
    void politiqueDesMotsDePasse() {
        parametres.avec(BSL, "identite", "motDePasseLongueurMinimale", "16");
        PolitiqueDesMotsDePasse politique = new PolitiqueDesMotsDePasse(parametres.lecture(), EMPREINTES);

        politique.exigerAcceptable(GIM, "douze-signes");
        assertThatThrownBy(() -> politique.exigerAcceptable(BSL, "treize-signes"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("16 caractères");
        assertThat(politique.empreinteAcceptable(BSL, "seize-signes-ok!")).isEqualTo("#seize-signes-ok!");
        assertThatThrownBy(() -> politique.exigerAcceptable(GIM, null)).hasMessageContaining("12 caractères");
    }

    @Test
    @DisplayName("DYN-05 : le fuseau fixé par l'établissement donne son calendrier aux dates d'effet")
    void fuseauDeLEtablissement() {
        parametres.avec(BSL, "plateforme", "fuseauHoraire", "Europe/Paris");

        assertThat(parametres.lecture().fuseau(GIM)).as("défaut de la plateforme").isEqualTo(ZoneId.of("America/Toronto"));
        assertThat(parametres.lecture().aujourdHui(GIM)).isEqualTo(AUJOURDHUI);
        assertThat(parametres.lecture().fuseau(BSL)).isEqualTo(ZoneId.of("Europe/Paris"));
        assertThat(parametres.lecture().aujourdHui(BSL)).as("10 h 30 à Paris, le 15").isEqualTo(AUJOURDHUI.plusDays(1));

        ContexteAutorisation administrationParis = new ContexteAutorisation("admin.bsl", BSL, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
        assertThatThrownBy(() -> gerer.fixer(administrationParis, "identite", "motDePasseLongueurMinimale", "16",
                AUJOURDHUI)).as("le 14 est déjà passé à Paris").hasMessageContaining("rétroactivement");
        assertThat(gerer.fixer(administrationParis, "identite", "motDePasseLongueurMinimale", "16", null).effectifDu())
                .isEqualTo(AUJOURDHUI.plusDays(1));
    }

    @Test
    @DisplayName("DYN-05 : sans module qui déclare le fuseau, le calendrier est celui de la plateforme")
    void fuseauNonDeclare() {
        ParametresDEtablissement sansFuseau = new ParametresDEtablissement(
                ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules.constituer(java.util.List.of(
                        ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule.declarer("plateforme", "1",
                                Set.of(), Set.of("plateforme"), true))), parametres, HORLOGE);
        ParametresDEtablissement sansPlateforme = new ParametresDEtablissement(
                ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules.constituer(java.util.List.of()),
                parametres, HORLOGE);

        assertThat(sansFuseau.fuseau(GIM)).isEqualTo(HORLOGE.getZone());
        assertThat(sansPlateforme.fuseau(GIM)).isEqualTo(HORLOGE.getZone());
        assertThat(sansPlateforme.aujourdHui(GIM)).isEqualTo(AUJOURDHUI);
    }
}
