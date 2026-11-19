package ca.vinaitsolution.telesoin.application.organisation;

import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Découpage organisationnel : territoires, points de service, équipes.
 *
 * <p>C'est ce découpage qui décide à qui parviennent les alertes et les tâches. Un point de service
 * rattaché à un territoire inexistant n'apparaîtrait dans aucun rapport ; une équipe sans point de
 * service recevrait des épisodes que personne ne consulte. Ces refus sont donc posés à la création,
 * seul moment où quelqu'un regarde encore.
 *
 * <p>La lecture, elle, est plus large que l'écriture : une intervenante doit voir le découpage pour
 * s'y situer, sans pouvoir le modifier.
 */
@DisplayName("Organisation d'un établissement")
class GererLOrganisationTest {

    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();

    private DepotsEnMemoire.Organisation depot;
    private GererLOrganisation gerer;

    @BeforeEach
    void preparer() {
        depot = new DepotsEnMemoire.Organisation();
        gerer = new GererLOrganisation(depot, new ReferentielsDEssai().consultation());
    }

    private ContexteAutorisation contexte(IdentifiantEtablissement etablissement, Role... roles) {
        return new ContexteAutorisation("pilote.clinique", etablissement, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    private ContexteAutorisation pilote() {
        return contexte(CAPITALE, Role.ROLE_TS_PILOTAGE);
    }

    private String constituerUneEquipe(String... membres) {
        gerer.creerUnTerritoire(pilote(), new GererLOrganisation.CommandeTerritoire("T-1", "Nord"));
        gerer.creerUnPointDeService(pilote(),
                new GererLOrganisation.CommandePointDeService("PS-1", "T-1", "Clinique Nord",
                        "1 rue Principale"));
        return gerer.constituerUneEquipe(pilote(),
                new GererLOrganisation.CommandeEquipe("PS-1", "Équipe Nord", Set.of(membres)));
    }

    @Nested
    @DisplayName("Création")
    class Creation {

        @Test
        @DisplayName("le découpage se crée de haut en bas et se relit")
        void creerLeDecoupage() {
            String equipe = constituerUneEquipe("inf.tremblay");

            assertThat(gerer.territoires(pilote())).singleElement().satisfies(territoire -> {
                assertThat(territoire.code()).isEqualTo("T-1");
                assertThat(territoire.libelle()).isEqualTo("Nord");
                assertThat(territoire.pointsDeService()).isEqualTo(1);
            });
            assertThat(gerer.pointsDeService(pilote(), "T-1")).singleElement()
                    .satisfies(point -> {
                        assertThat(point.codeTerritoire()).isEqualTo("T-1");
                        assertThat(point.adresse()).isEqualTo("1 rue Principale");
                        assertThat(point.equipes()).isEqualTo(1);
                    });
            assertThat(gerer.equipes(pilote(), "PS-1")).singleElement().satisfies(vue -> {
                assertThat(vue.identifiant()).isEqualTo(equipe);
                assertThat(vue.membres()).containsExactly("inf.tremblay");
                assertThat(vue.active()).isTrue();
            });
        }

        @Test
        @DisplayName("un point de service rattaché à un territoire inexistant est refusé")
        void pointDeServiceOrphelin() {
            /*
             * Créé quand même, il n'apparaîtrait dans aucun rapport territorial — et l'équipe
             * conclurait à un défaut de l'outil plutôt qu'à une erreur de saisie.
             */
            assertThatThrownBy(() -> gerer.creerUnPointDeService(pilote(),
                    new GererLOrganisation.CommandePointDeService("PS-1", "T-INEXISTANT",
                            "Clinique", "1 rue")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'apparaîtrait dans aucun rapport");
        }

        @Test
        @DisplayName("une équipe rattachée à un point de service inexistant est refusée")
        void equipeOrpheline() {
            assertThatThrownBy(() -> gerer.constituerUneEquipe(pilote(),
                    new GererLOrganisation.CommandeEquipe("PS-INEXISTANT", "Équipe",
                            Set.of("inf.tremblay"))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'existe pas");
        }

        @Test
        @DisplayName("deux territoires, ou deux points de service, ne partagent pas leur code")
        void codesUniques() {
            // Le code sert de clé dans les rapports : deux homonymes y agrègeraient deux réalités
            // sous une seule ligne.
            gerer.creerUnTerritoire(pilote(),
                    new GererLOrganisation.CommandeTerritoire("T-1", "Nord"));

            assertThatThrownBy(() -> gerer.creerUnTerritoire(pilote(),
                    new GererLOrganisation.CommandeTerritoire("T-1", "Sud")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà le code");

            gerer.creerUnPointDeService(pilote(),
                    new GererLOrganisation.CommandePointDeService("PS-1", "T-1", "Nord", "1 rue"));
            assertThatThrownBy(() -> gerer.creerUnPointDeService(pilote(),
                    new GererLOrganisation.CommandePointDeService("PS-1", "T-1", "Sud", "2 rue")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà le code");
        }

        @Test
        @DisplayName("le même code peut exister dans deux établissements différents")
        void codesCloisonnesParEtablissement() {
            /*
             * Deux CIUSSS nomment volontiers leur territoire « T-1 ». Refuser le second reviendrait
             * à laisser le premier arrivé confisquer un code chez le voisin.
             */
            gerer.creerUnTerritoire(pilote(),
                    new GererLOrganisation.CommandeTerritoire("T-1", "Nord"));

            gerer.creerUnTerritoire(contexte(ABITIBI, Role.ROLE_TS_PILOTAGE),
                    new GererLOrganisation.CommandeTerritoire("T-1", "Abitibi Nord"));

            assertThat(gerer.territoires(pilote())).singleElement()
                    .satisfies(vue -> assertThat(vue.libelle()).isEqualTo("Nord"));
        }
    }

    @Nested
    @DisplayName("Composition des équipes")
    class Composition {

        @Test
        @DisplayName("un membre s'ajoute et se retire")
        void ajouterEtRetirer() {
            String equipe = constituerUneEquipe("inf.tremblay");

            gerer.ajouterUnMembre(pilote(), equipe, "inf.gagnon");
            assertThat(gerer.equipes(pilote(), "PS-1").getFirst().membres())
                    .containsExactlyInAnyOrder("inf.tremblay", "inf.gagnon");

            gerer.retirerUnMembre(pilote(), equipe, "inf.tremblay");
            assertThat(gerer.equipes(pilote(), "PS-1").getFirst().membres())
                    .containsExactly("inf.gagnon");
        }

        @Test
        @DisplayName("retirer le dernier membre est refusé : ses suivis n'auraient plus personne")
        void dernierMembre() {
            String equipe = constituerUneEquipe("inf.tremblay");

            assertThatThrownBy(() -> gerer.retirerUnMembre(pilote(), equipe, "inf.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Désactivez l'équipe");
        }

        @Test
        @DisplayName("une équipe se désactive plutôt que de disparaître")
        void desactiver() {
            // Ses suivis passés restent rattachés à elle : la supprimer rendrait l'historique
            // clinique illisible.
            String equipe = constituerUneEquipe("inf.tremblay");

            gerer.desactiverUneEquipe(pilote(), equipe);

            assertThat(gerer.equipes(pilote(), "PS-1")).singleElement()
                    .satisfies(vue -> assertThat(vue.active()).isFalse());
        }

        @Test
        @DisplayName("« mes équipes » ne rend que celles dont on est membre")
        void mesEquipes() {
            constituerUneEquipe("inf.tremblay");
            gerer.constituerUneEquipe(pilote(),
                    new GererLOrganisation.CommandeEquipe("PS-1", "Équipe Sud",
                            Set.of("inf.gagnon")));

            ContexteAutorisation tremblay = new ContexteAutorisation("inf.tremblay", CAPITALE,
                    Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));

            assertThat(gerer.mesEquipes(tremblay)).singleElement()
                    .satisfies(vue -> assertThat(vue.libelle()).isEqualTo("Équipe Nord"));
        }

        @Test
        @DisplayName("un identifiant d'équipe mal formé ou inconnu est introuvable")
        void equipeIntrouvable() {
            /*
             * Un identifiant collé de travers ne doit pas produire une erreur technique : c'est une
             * ressource qui n'existe pas, et l'écran doit le dire comme tel.
             */
            constituerUneEquipe("inf.tremblay");

            assertThatThrownBy(() -> gerer.ajouterUnMembre(pilote(), "pas-un-uuid", "inf.gagnon"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.ajouterUnMembre(pilote(),
                    UUID.randomUUID().toString(), "inf.gagnon"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("l'équipe d'un autre établissement est introuvable")
        void equipeDUnAutreEtablissement() {
            String equipe = constituerUneEquipe("inf.tremblay");

            assertThatThrownBy(() -> gerer.ajouterUnMembre(
                    contexte(ABITIBI, Role.ROLE_TS_PILOTAGE), equipe, "inf.gagnon"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Habilitations")
    class Habilitations {

        @Test
        @DisplayName("seul le pilotage modifie le découpage")
        void seulLePilotageEcrit() {
            ContexteAutorisation intervenante = contexte(CAPITALE, Role.ROLE_TS_INTERVENANT);

            assertThatThrownBy(() -> gerer.creerUnTerritoire(intervenante,
                    new GererLOrganisation.CommandeTerritoire("T-1", "Nord")))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.creerUnPointDeService(intervenante,
                    new GererLOrganisation.CommandePointDeService("PS-1", "T-1", "N", "1 rue")))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.constituerUneEquipe(intervenante,
                    new GererLOrganisation.CommandeEquipe("PS-1", "É", Set.of("a"))))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.desactiverUneEquipe(intervenante,
                    UUID.randomUUID().toString()))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("la lecture est plus large que l'écriture : il faut pouvoir se situer")
        void lectureplusLarge() {
            constituerUneEquipe("inf.tremblay");

            for (Role role : List.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION,
                    Role.ROLE_TS_PILOTAGE)) {
                assertThat(gerer.territoires(contexte(CAPITALE, role)))
                        .as("territoires visibles par %s", role).hasSize(1);
                assertThat(gerer.equipes(contexte(CAPITALE, role), "PS-1"))
                        .as("équipes visibles par %s", role).hasSize(1);
            }
            assertThat(gerer.pointsDeService(contexte(CAPITALE, Role.ROLE_TS_PARC), "T-1"))
                    .as("le magasinier livre au point de service : il doit le connaître")
                    .hasSize(1);
        }

        @Test
        @DisplayName("sans aucun rôle, le découpage n'est pas lisible")
        void sansRole() {
            constituerUneEquipe("inf.tremblay");
            ContexteAutorisation sansDroit = contexte(CAPITALE);

            assertThatThrownBy(() -> gerer.territoires(sansDroit)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.pointsDeService(sansDroit, "T-1"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.equipes(sansDroit, "PS-1"))
                    .isInstanceOf(AccesRefuse.class);
        }
    }
}
