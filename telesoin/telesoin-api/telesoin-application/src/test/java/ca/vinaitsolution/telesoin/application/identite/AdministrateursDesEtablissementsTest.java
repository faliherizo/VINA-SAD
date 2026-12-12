package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.identite.ListerLesAdministrateursDUnEtablissement.VueAdministrateur;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUnAdministrateurDEtablissement.Ouverture;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantIndisponible;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * US-102 — l'exploitant ouvre le premier compte d'administration d'un établissement.
 *
 * <p>Ce qui est protégé : l'exploitant n'obtient, par cette porte, qu'un compte d'administration;
 * jamais un compte soignant, jamais dans un établissement suspendu, jamais avec un mot de passe
 * qui resterait connu de lui après la première connexion.
 */
@DisplayName("Administrateurs des établissements (US-102)")
class AdministrateursDesEtablissementsTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-16T15:00:00Z");
    private static final IdentifiantEtablissement GASPESIE = new IdentifiantEtablissement("SQ-GIM");
    private static final String MOT_DE_PASSE = "ProvisoireAssezLong1";

    private static final EmpreinteMotDePasse EMPREINTE = new EmpreinteMotDePasse() {
        @Override
        public String calculer(String clair) {
            return "h:" + clair;
        }

        @Override
        public boolean correspond(String clair, String empreinte) {
            return calculer(clair).equals(empreinte);
        }
    };

    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    /** Le Bas-Saint-Laurent exige 16 caractères; la Gaspésie garde le plancher de 12. */
    private static final ParametresDEssai PARAMETRES = new ParametresDEssai()
            .avec(new ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement("SQ-BSL"), "identite",
                    "motDePasseLongueurMinimale", "16");
    private final OuvrirUnAdministrateurDEtablissement ouvrir = new OuvrirUnAdministrateurDEtablissement(
            etablissements, comptes, new PolitiqueDesMotsDePasse(PARAMETRES.lecture(), EMPREINTE),
            Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    private final ListerLesAdministrateursDUnEtablissement lister =
            new ListerLesAdministrateursDUnEtablissement(etablissements, comptes);

    private static ContexteAutorisation exploitant() {
        return new ContexteAutorisation("exploitation", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
    }

    private static ContexteAutorisation administrationDe(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("admin.local", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
    }

    @BeforeEach
    void inscrire() {
        etablissements.enregistrer(Etablissement.inscrire(GASPESIE, "Santé Québec Gaspésie",
                "exploitation", MAINTENANT));
    }

    @Nested
    @DisplayName("Ouverture")
    class Ouvrir {

        @Test
        @DisplayName("ouvre un compte d'administration seulement, au mot de passe à changer")
        void ouvreUnAdministrateur() {
            VueAdministrateur vue = ouvrir.executer(exploitant(), "sq-gim",
                    new Ouverture("  Admin.Gaspesie ", "Administration Gaspésie", MOT_DE_PASSE));

            assertThat(vue).isEqualTo(new VueAdministrateur("admin.gaspesie",
                    "Administration Gaspésie", true, true));
            CompteUtilisateur compte = comptes.parIdentifiantDeConnexion("admin.gaspesie")
                    .orElseThrow();
            assertThat(compte.roles()).containsExactly(Role.ROLE_TS_ADMINISTRATION);
            assertThat(compte.etablissement())
                    .as("l'établissement visé, non celui de l'exploitant")
                    .isEqualTo(GASPESIE);
            assertThat(compte.empreinteMotDePasse()).isEqualTo("h:" + MOT_DE_PASSE);
            assertThat(compte.creeA()).isEqualTo(MAINTENANT);
        }

        @Test
        @DisplayName("est réservée à l'exploitant : une administration d'établissement est refusée")
        void reserveeALExploitant() {
            ContexteAutorisation administration = administrationDe(GASPESIE);
            Ouverture ouverture = new Ouverture("admin.bis", "Bis", MOT_DE_PASSE);

            assertThatThrownBy(() -> ouvrir.executer(administration, "SQ-GIM", ouverture))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(comptes.parIdentifiantDeConnexion("admin.bis")).isEmpty();
        }

        @Test
        @DisplayName("refuse un établissement inconnu ou suspendu")
        void etablissementOuvertExige() {
            ContexteAutorisation exploitant = exploitant();
            Ouverture ouverture = new Ouverture("admin.x", "X", MOT_DE_PASSE);
            etablissements.enregistrer(etablissements.parIdentifiant(GASPESIE).orElseThrow()
                    .suspendre());

            assertThatThrownBy(() -> ouvrir.executer(exploitant, "SQ-INCONNU", ouverture))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> ouvrir.executer(exploitant, "SQ-GIM", ouverture))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("ni actif ni en préparation");
            assertThat(comptes.parIdentifiantDeConnexion("admin.x")).isEmpty();
        }

        @Test
        @DisplayName("ouvre le premier administrateur d'un établissement en préparation (DYN-SA-02, ADR-0148)")
        void enPreparation() {
            IdentifiantEtablissement prepare = new IdentifiantEtablissement("SQ-BSL");
            etablissements.enregistrer(ca.vinaitsolution.telesoin.domain.tenant.Etablissement.preparer(prepare,
                    "Bas-Saint-Laurent", "exploitation", MAINTENANT));

            assertThat(ouvrir.executer(exploitant(), "SQ-BSL", new Ouverture("admin.bsl", "Admin BSL", MOT_DE_PASSE))
                    .identifiant()).isEqualTo("admin.bsl");
            assertThat(comptes.parIdentifiantDeConnexion("admin.bsl").orElseThrow().etablissement()).isEqualTo(prepare);
        }

        @Test
        @DisplayName("refuse un identifiant déjà pris, sur toute la plateforme, par le refus neutre (US-648)")
        void identifiantUnique() {
            ContexteAutorisation exploitant = exploitant();
            ouvrir.executer(exploitant, "SQ-GIM", new Ouverture("admin.gim", "Un", MOT_DE_PASSE));
            Ouverture doublon = new Ouverture("ADMIN.GIM", "Deux", MOT_DE_PASSE);

            assertThatThrownBy(() -> ouvrir.executer(exploitant, "SQ-GIM", doublon))
                    .isInstanceOf(IdentifiantIndisponible.class)
                    .hasMessageNotContainingAny("admin.gim", "ADMIN.GIM");
            assertThat(comptes.parIdentifiantDeConnexion("admin.gim").orElseThrow().nomAffichage())
                    .isEqualTo("Un");
        }

        @Test
        @DisplayName("applique la longueur minimale au mot de passe provisoire")
        void motDePasseTropCourt() {
            ContexteAutorisation exploitant = exploitant();
            Ouverture courte = new Ouverture("admin.court", "Court", "court");

            assertThatThrownBy(() -> ouvrir.executer(exploitant, "SQ-GIM", courte))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("12 caractères");
        }

        @Test
        @DisplayName("un identifiant absent est refusé par le compte, pas pris pour une chaîne vide")
        void identifiantAbsent() {
            ContexteAutorisation exploitant = exploitant();
            Ouverture sansIdentifiant = new Ouverture(null, "Sans", MOT_DE_PASSE);

            assertThatThrownBy(() -> ouvrir.executer(exploitant, "SQ-GIM", sansIdentifiant))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Liste")
    class Lister {

        @Test
        @DisplayName("ne montre que les comptes d'administration de l'établissement visé")
        void seulementLesAdministrateurs() {
            ouvrir.executer(exploitant(), "SQ-GIM",
                    new Ouverture("admin.zoe", "Zoé Administration", MOT_DE_PASSE));
            ouvrir.executer(exploitant(), "SQ-GIM",
                    new Ouverture("admin.ana", "Ana Administration", MOT_DE_PASSE));
            comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                    "inf.gim", "inf.gim", GASPESIE, "Infirmière", EnumSet.of(Role.ROLE_TS_INTERVENANT),
                    "h:x", false), MAINTENANT));
            comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                    "admin.cn", "admin.cn", IdentifiantEtablissement.capitaleNationale(), "Autre",
                    EnumSet.of(Role.ROLE_TS_ADMINISTRATION), "h:x", false), MAINTENANT));

            assertThat(lister.executer(exploitant(), "SQ-GIM"))
                    .extracting(VueAdministrateur::identifiant)
                    .containsExactly("admin.ana", "admin.zoe");
        }

        @Test
        @DisplayName("est réservée à l'exploitant, et refuse un établissement inconnu")
        void refus() {
            ContexteAutorisation administration = administrationDe(GASPESIE);
            ContexteAutorisation exploitant = exploitant();

            assertThatThrownBy(() -> lister.executer(administration, "SQ-GIM"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> lister.executer(exploitant, "SQ-INCONNU"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }
}
