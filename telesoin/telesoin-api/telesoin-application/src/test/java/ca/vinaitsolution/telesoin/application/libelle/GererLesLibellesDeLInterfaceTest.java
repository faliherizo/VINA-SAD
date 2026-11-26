package ca.vinaitsolution.telesoin.application.libelle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.libelle.GererLesLibellesDeLInterface.VueLibelle;
import ca.vinaitsolution.telesoin.application.libelle.GererLesLibellesDeLInterface.VueSurcharge;
import ca.vinaitsolution.telesoin.application.libelle.GererLesLibellesDeLInterface.VueTraduction;
import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.DepotSurchargesDeLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LibelleInvalide;
import ca.vinaitsolution.telesoin.domain.libelle.SurchargeDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Libellés de l'interface surchargés par l'établissement (critère 1.2, ADR-0087)")
class GererLesLibellesDeLInterfaceTest {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MIDI = Instant.parse("2026-11-24T17:00:00Z");
    private static final String MENU = "navigation.administration.libelle";
    private static final String ENTREE = "navigation.administration.referentiels.libelle";
    private static final String BANDEAU = "coquille.environnement.bandeau";
    private static final LangueDeLibelle EN = new LangueDeLibelle("en");

    /** L'historique de chaque établissement, en ajout seul, comme la base. */
    static final class SurchargesEnMemoire implements DepotSurchargesDeLibelles {
        private final Map<IdentifiantEtablissement, List<SurchargeDeLibelle>> parEtablissement = new HashMap<>();

        @Override
        public List<SurchargeDeLibelle> historique(IdentifiantEtablissement etablissement) {
            return List.copyOf(parEtablissement.getOrDefault(etablissement, List.of()));
        }

        @Override
        public void ajouter(IdentifiantEtablissement etablissement, SurchargeDeLibelle surcharge) {
            parEtablissement.computeIfAbsent(etablissement, cle -> new ArrayList<>()).add(surcharge);
        }
    }

    private final SurchargesEnMemoire depot = new SurchargesEnMemoire();
    private final GererLesLibellesDeLInterface gerer = new GererLesLibellesDeLInterface(CatalogueDesLibelles.constituer(
            Map.of(LangueDeLibelle.FRANCAIS, Map.of(new CleDeLibelle(MENU), "Administration",
                            new CleDeLibelle(ENTREE), "Référentiels", new CleDeLibelle(BANDEAU), "Environnement de {{nom}}"),
                    EN, Map.of(new CleDeLibelle(MENU), "Administration", new CleDeLibelle(ENTREE), "Reference lists",
                            new CleDeLibelle(BANDEAU), "{{nom}} environment"))),
            depot, Clock.fixed(MIDI, ZoneOffset.UTC));

    private static ContexteAutorisation admin(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("admin", etablissement, Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION));
    }

    @Test
    @DisplayName("surcharger vaut pour l'établissement seul, dans sa langue; revenir au livré s'ajoute à l'historique")
    void surchargerPuisRetablir() {
        VueSurcharge gestion = gerer.surcharger(admin(CAPITALE), MENU, "fr", "Gestion");

        assertThat(gestion).isEqualTo(new VueSurcharge(MENU, "fr", "Gestion", "admin", MIDI));
        assertThat(gerer.effectifs(admin(CAPITALE), "fr-CA")).containsEntry(MENU, "Gestion")
                .containsEntry(ENTREE, "Référentiels");
        assertThat(gerer.effectifs(admin(CAPITALE), "en-US,en;q=0.9")).containsEntry(MENU, "Administration")
                .containsEntry(ENTREE, "Reference lists");
        assertThat(gerer.effectifs(admin(ABITIBI), "fr")).containsEntry(MENU, "Administration");

        VueSurcharge retour = gerer.retablir(admin(CAPITALE), MENU, "fr");

        assertThat(retour.valeur()).isNull();
        assertThat(gerer.effectifs(admin(CAPITALE), "fr")).containsEntry(MENU, "Administration");
        assertThat(gerer.historique(admin(CAPITALE), MENU)).containsExactly(retour, gestion);
        assertThat(depot.historique(CAPITALE)).hasSize(2);
    }

    @Test
    @DisplayName("une langue non livrée, ou illisible, se lit en français")
    void langueParDefaut() {
        gerer.surcharger(admin(CAPITALE), MENU, "fr", "Gestion");

        assertThat(gerer.effectifs(admin(CAPITALE), "es-MX")).containsEntry(MENU, "Gestion");
        assertThat(gerer.effectifs(admin(CAPITALE), null)).containsEntry(MENU, "Gestion");
    }

    @Test
    @DisplayName("la liste montre chaque clé, sa valeur livrée et sa surcharge par langue; la recherche ignore accents et casse")
    void listerEtChercher() {
        gerer.surcharger(admin(CAPITALE), MENU, "en", "Management");

        List<VueLibelle> tout = gerer.lister(admin(CAPITALE), null);

        assertThat(tout).extracting(VueLibelle::cle).containsExactly(BANDEAU, MENU, ENTREE);
        VueLibelle menu = tout.get(1);
        assertThat(menu.traductions()).extracting(VueTraduction::langue).containsExactly("en", "fr");
        assertThat(menu.traductions().get(0)).isEqualTo(
                new VueTraduction("en", "Administration", "Management", "admin", MIDI, List.of()));
        assertThat(menu.traductions().get(1).surcharge()).isNull();
        assertThat(tout.get(0).traductions().get(1).parametres()).containsExactly("nom");

        assertThat(gerer.lister(admin(CAPITALE), "  REFERENTIELS ")).extracting(VueLibelle::cle).containsExactly(ENTREE);
        assertThat(gerer.lister(admin(CAPITALE), "reference lists")).extracting(VueLibelle::cle).containsExactly(ENTREE);
        assertThat(gerer.lister(admin(CAPITALE), "managem")).extracting(VueLibelle::cle).containsExactly(MENU);
        assertThat(gerer.lister(admin(CAPITALE), "bandeau")).extracting(VueLibelle::cle).containsExactly(BANDEAU);
        assertThat(gerer.lister(admin(CAPITALE), "")).hasSize(3);
        assertThat(gerer.lister(admin(CAPITALE), "introuvable")).isEmpty();
    }

    @Test
    @DisplayName("les refus du domaine passent tels quels, et rien n'est écrit")
    void refus() {
        assertThatThrownBy(() -> gerer.surcharger(admin(CAPITALE), BANDEAU, "fr", "Sans paramètre"))
                .isInstanceOf(LibelleInvalide.class);
        assertThatThrownBy(() -> gerer.surcharger(admin(CAPITALE), "navigation.inconnue", "fr", "X"))
                .isInstanceOf(LibelleInvalide.class);
        assertThatThrownBy(() -> gerer.retablir(admin(CAPITALE), MENU, "fr")).isInstanceOf(LibelleInvalide.class);
        assertThatThrownBy(() -> gerer.historique(admin(CAPITALE), "navigation.inconnue"))
                .isInstanceOf(LibelleInvalide.class);
        assertThat(depot.historique(CAPITALE)).isEmpty();
    }

    @Test
    @DisplayName("l'administration seule, ou un rôle qui porte la permission; tout le monde lit les libellés effectifs")
    void permission() {
        ContexteAutorisation pilote = new ContexteAutorisation("p", CAPITALE, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE));
        ContexteAutorisation personnalise = pilote.avecPermissions(Set.of(GererLesLibellesDeLInterface.ADMINISTRER));

        assertThatThrownBy(() -> gerer.lister(pilote, null)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.historique(pilote, null)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.surcharger(pilote, null, null, null)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.retablir(pilote, null, null)).isInstanceOf(AccesRefuse.class);
        assertThat(gerer.lister(personnalise, null)).hasSize(3);
        assertThat(gerer.effectifs(pilote, "fr")).hasSize(3);
    }

    @Test
    @DisplayName("avant la connexion : les seules clés de l'écran de connexion, livrées, sans surcharge, dans la langue demandée")
    void avantConnexion() {
        String titre = "ecran.connexion.identifiant";
        String accueil = "ecran.connexion.mot-de-passe";
        SurchargesEnMemoire surcharges = new SurchargesEnMemoire();
        GererLesLibellesDeLInterface connexion = new GererLesLibellesDeLInterface(CatalogueDesLibelles.constituer(
                Map.of(LangueDeLibelle.FRANCAIS, Map.of(new CleDeLibelle(titre), "Identifiant",
                                new CleDeLibelle(accueil), "Mot de passe", new CleDeLibelle(MENU), "Administration"),
                        EN, Map.of(new CleDeLibelle(titre), "Username"))),
                surcharges, Clock.fixed(MIDI, ZoneOffset.UTC));
        connexion.surcharger(admin(CAPITALE), titre, "en", "Login of the establishment");

        assertThat(connexion.avantConnexion("en-US")).containsExactlyInAnyOrderEntriesOf(
                Map.of(titre, "Username", accueil, "Mot de passe"));
        assertThat(connexion.avantConnexion("es")).containsExactlyInAnyOrderEntriesOf(
                Map.of(titre, "Identifiant", accueil, "Mot de passe"));
        assertThat(connexion.avantConnexion(null)).containsEntry(titre, "Identifiant").doesNotContainKey(MENU);
    }
}
