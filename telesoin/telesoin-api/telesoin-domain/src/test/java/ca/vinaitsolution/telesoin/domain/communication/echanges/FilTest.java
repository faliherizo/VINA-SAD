package ca.vinaitsolution.telesoin.domain.communication.echanges;

import static ca.vinaitsolution.telesoin.domain.communication.echanges.Essais.ICI;
import static ca.vinaitsolution.telesoin.domain.communication.echanges.Essais.T0;
import static ca.vinaitsolution.telesoin.domain.communication.echanges.Essais.apres;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Fil d'échanges : composition, portée, gestion, archivage (ADR-0182)")
class FilTest {

    private static Fil.Invitation invitation(String compte, RoleDansLeFil role, String par) {
        return new Fil.Invitation(compte, role, Optional.empty(), par);
    }

    @Nested
    @DisplayName("Création")
    class Creation {

        @Test
        @DisplayName("le groupe d'une équipe reçoit ses membres de l'organisation, à chaque lecture")
        void equipe() {
            Fil fil = Fil.dEquipe(Essais.creation("systeme"), Essais.EQUIPE, " Soutien à domicile ");

            assertThat(fil.nature()).isEqualTo(NatureDuFil.EQUIPE);
            assertThat(fil.nom()).contains("Soutien à domicile");
            assertThat(fil.equipe()).contains(Essais.EQUIPE);
            assertThat(fil.participations()).isEmpty();
            Fil compose = fil.composeDe(Set.of("inf.roy"));
            assertThat(compose.participeA("inf.roy", T0)).isTrue();
            assertThat(compose.composeDe(Set.of("inf.roy", "inf.gagnon")).participantsA(T0)).hasSize(2);
            assertThat(compose.participations().get(0).identifiant())
                    .isEqualTo(fil.composeDe(Set.of("inf.roy")).participations().get(0).identifiant());
            assertThatThrownBy(() -> Fil.dEquipe(Essais.creation("x"), null, "n"))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("un groupe transverse a pour premier modérateur celui qui le crée; ses membres ne viennent de personne")
        void transverse() {
            Fil fil = Fil.transverse(Essais.creation("pil.cote"), "Garde de fin de semaine");

            assertThat(fil.nature()).isEqualTo(NatureDuFil.TRANSVERSE);
            assertThat(fil.estModerateur("pil.cote", T0)).isTrue();
            assertThat(fil.composeDe(Set.of("inf.roy"))).isSameAs(fil);
            assertThat(fil.creePar()).isEqualTo("pil.cote");
            assertThat(fil.creeLe()).isEqualTo(T0);
            assertThat(fil.etablissement()).isEqualTo(ICI);
            assertThat(fil.equipe()).isEmpty();
            assertThat(fil.etat().identifiant()).isEqualTo(fil.identifiant());
        }

        @Test
        @DisplayName("le nom d'un groupe compte de 1 à 80 caractères")
        void nom() {
            assertThatThrownBy(() -> Fil.transverse(Essais.creation("a"), null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Fil.transverse(Essais.creation("a"), "  ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Fil.transverse(Essais.creation("a"), "x".repeat(81)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Le nom d'un groupe compte de 1 à 80 caractères.");
        }

        @Test
        @DisplayName("un fil à deux, sans nom, réunit exactement deux personnes, jamais soi-même")
        void aDeux() {
            Fil fil = Fil.aDeux(Essais.creation("inf.roy"), " inf.gagnon ");

            assertThat(fil.nature()).isEqualTo(NatureDuFil.A_DEUX);
            assertThat(fil.nom()).isEmpty();
            assertThat(fil.participantsA(T0)).containsExactly("inf.roy", "inf.gagnon");
            for (String autre : new String[]{null, " ", "inf.roy"}) {
                assertThatThrownBy(() -> Fil.aDeux(Essais.creation("inf.roy"), autre))
                        .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("autre personne");
            }
        }

        @Test
        @DisplayName("un fil reconstitué garde son état; une équipe absente vaut aucune")
        void reconstitue() {
            Fil.Etat etat = new Fil.Etat(new UUID(1, 1), ICI, NatureDuFil.TRANSVERSE, "Comité", null, "a", T0);
            Fil fil = Fil.reconstituer(etat, List.of(), Optional.of(apres(5)));

            assertThat(fil.equipe()).isEmpty();
            assertThat(fil.estArchive()).isTrue();
            assertThat(fil.archiveLe()).contains(apres(5));
            assertThat(Fil.reconstituer(etat, List.of(), Optional.empty()).archiveLe()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Portée de lecture")
    class Portee {

        @Test
        @DisplayName("on ne lit que ce qui a été écrit pendant qu'on participait, et pas une réponse privée à un autre")
        void fenetres() {
            Fil fil = Essais.comite();
            MessageDEchange avant = Essais.message(fil, "inf.gagnon", "Avant l'arrivée", apres(5));
            MessageDEchange pendant = Essais.message(fil, "inf.gagnon", "Après l'arrivée", apres(20));
            MessageDEchange prive = MessageDEchange.envoyer(Essais.identite(new UUID(7, 7), fil, "inf.gagnon",
                    apres(30)), fil, new MessageDEchange.Contenu("Pour Roy", new Adresse(Optional.of("inf.roy"),
                    Optional.empty()), List.of()), List.of());

            assertThat(fil.dansLaPortee("inf.roy", avant)).isFalse();
            assertThat(fil.dansLaPortee("inf.roy", pendant)).isTrue();
            assertThat(fil.dansLaPortee("inf.roy", prive)).isTrue();
            assertThat(fil.connait("inf.roy")).isTrue();
            assertThat(fil.connait("inf.tiers")).isFalse();
            fil.inviter(invitation("inf.tiers", RoleDansLeFil.MEMBRE, "inf.gagnon"), new UUID(9, 9), apres(25));
            assertThat(fil.dansLaPortee("inf.tiers", prive)).isFalse();
        }

        @Test
        @DisplayName("les destinataires : le destinataire privé, ou les participants à l'envoi sauf l'auteur")
        void destinataires() {
            Fil fil = Essais.comite();
            MessageDEchange avant = Essais.message(fil, "inf.gagnon", "Avant", apres(5));
            MessageDEchange pendant = Essais.message(fil, "inf.gagnon", "Pendant", apres(20));
            MessageDEchange prive = MessageDEchange.envoyer(Essais.identite(new UUID(7, 7), fil, "inf.roy",
                    apres(30)), fil, new MessageDEchange.Contenu("Pour Gagnon", new Adresse(
                    Optional.of("inf.gagnon"), Optional.empty()), List.of()), List.of());

            assertThat(fil.destinataires(avant)).isEmpty();
            assertThat(fil.destinataires(pendant)).containsExactly("inf.roy");
            assertThat(fil.destinataires(prive)).containsExactly("inf.gagnon");
        }

        @Test
        @DisplayName("on écrit dans un fil où l'on participe, tant qu'il n'est pas archivé")
        void ecrire() {
            Fil fil = Essais.comite();

            assertThat(fil.peutEcrire("inf.roy", apres(11))).isTrue();
            assertThat(fil.peutEcrire("inf.roy", apres(9))).isFalse();
            assertThatThrownBy(() -> fil.exigerDEcrire("inf.tiers", apres(11)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("Vous ne participez plus à ce fil.");
            fil.archiver("inf.gagnon", apres(100));
            assertThat(fil.peutEcrire("inf.roy", apres(101))).isFalse();
            assertThatThrownBy(() -> fil.exigerDEcrire("inf.roy", apres(101)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("archivé");
        }
    }

    @Nested
    @DisplayName("Gestion d'un groupe transverse")
    class Gestion {

        @Test
        @DisplayName("seul un modérateur invite; une personne déjà là ne s'invite pas deux fois")
        void inviter() {
            Fil fil = Essais.comite();

            assertThatThrownBy(() -> fil.inviter(invitation("inf.tiers", RoleDansLeFil.MEMBRE, "inf.roy"),
                    new UUID(9, 1), apres(20))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Seul un modérateur du groupe en tient la liste.");
            assertThatThrownBy(() -> fil.inviter(invitation("inf.roy", RoleDansLeFil.MEMBRE, "inf.gagnon"),
                    new UUID(9, 2), apres(20))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Cette personne participe déjà au groupe.");
            Participation partenaire = fil.inviter(new Fil.Invitation("eesad.julie", RoleDansLeFil.MEMBRE,
                    Optional.of(new UUID(3, 3)), "inf.gagnon"), new UUID(9, 3), apres(20));
            assertThat(partenaire.estPartenaire()).isTrue();
            assertThat(fil.participeA("eesad.julie", apres(21))).isTrue();
        }

        @Test
        @DisplayName("ni un groupe d'équipe ni un fil à deux ne se composent; un fil archivé non plus")
        void figes() {
            Fil equipe = Fil.dEquipe(Essais.creation("systeme"), Essais.EQUIPE, "Équipe").composeDe(Set.of("a"));
            Fil aDeux = Fil.aDeux(Essais.creation("a"), "b");
            Fil archive = Essais.comite();
            archive.archiver("inf.gagnon", apres(50));

            assertThatThrownBy(() -> equipe.inviter(invitation("c", RoleDansLeFil.MEMBRE, "a"), new UUID(9, 1), T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("seul un groupe transverse");
            assertThatThrownBy(() -> aDeux.retirer("b", "a", T0)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("ne se recompose pas");
            assertThatThrownBy(() -> archive.inviter(invitation("c", RoleDansLeFil.MEMBRE, "inf.gagnon"),
                    new UUID(9, 1), apres(60))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("archivé");
        }

        @Test
        @DisplayName("changer un rôle clôt une participation et en ouvre une autre au même instant")
        void changerLeRole() {
            Fil fil = Essais.comite();

            Fil.Remplacement promotion = fil.changerLeRole(invitation("inf.roy", RoleDansLeFil.MODERATEUR,
                    "inf.gagnon"), new UUID(9, 4), apres(30));
            assertThat(promotion.close().jusqua()).contains(apres(30));
            assertThat(promotion.nouvelle().estModeratrice()).isTrue();
            assertThat(fil.estModerateur("inf.roy", apres(31))).isTrue();
            assertThat(fil.estModerateur("inf.roy", apres(15))).as("avant sa nomination").isFalse();
            assertThat(fil.dansLaPortee("inf.roy", Essais.message(fil, "inf.gagnon", "Suite", apres(40)))).isTrue();
            assertThatThrownBy(() -> fil.changerLeRole(invitation("inf.roy", RoleDansLeFil.MODERATEUR, "inf.gagnon"),
                    new UUID(9, 5), apres(40))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà ce rôle");
            fil.changerLeRole(invitation("inf.gagnon", RoleDansLeFil.MEMBRE, "inf.roy"), new UUID(9, 6), apres(50));
            assertThatThrownBy(() -> fil.changerLeRole(invitation("inf.roy", RoleDansLeFil.MEMBRE, "inf.roy"),
                    new UUID(9, 7), apres(60))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("dernier modérateur");
            assertThatThrownBy(() -> fil.changerLeRole(invitation("inconnu", RoleDansLeFil.MEMBRE, "inf.roy"),
                    new UUID(9, 8), apres(60))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Cette personne ne participe pas au groupe.");
        }

        @Test
        @DisplayName("on quitte soi-même; un modérateur retire un autre; le dernier modérateur ne part pas")
        void retirer() {
            Fil fil = Essais.comite();
            fil.inviter(invitation("inf.tiers", RoleDansLeFil.MEMBRE, "inf.gagnon"), new UUID(9, 1), apres(20));

            assertThat(fil.retirer("inf.roy", "inf.roy", apres(30)).jusqua()).contains(apres(30));
            assertThat(fil.participeA("inf.roy", apres(31))).isFalse();
            assertThat(fil.connait("inf.roy")).isTrue();
            assertThatThrownBy(() -> fil.retirer("inf.gagnon", "inf.tiers", apres(40)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("modérateur");
            assertThat(fil.retirer("inf.tiers", "inf.gagnon", apres(40)).compte()).isEqualTo("inf.tiers");
            assertThatThrownBy(() -> fil.retirer("inf.gagnon", "inf.gagnon", apres(50)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("dernier modérateur");
        }
    }

    @Nested
    @DisplayName("Archivage et fil à deux unique")
    class Archivage {

        @Test
        @DisplayName("un groupe transverse s'archive par un modérateur, une fois; un groupe d'équipe jamais")
        void transverse() {
            Fil fil = Essais.comite();
            Fil equipe = Fil.dEquipe(Essais.creation("systeme"), Essais.EQUIPE, "Équipe").composeDe(Set.of("a"));

            assertThatThrownBy(() -> fil.archiver("inf.roy", apres(20))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("par un modérateur");
            assertThatThrownBy(() -> equipe.archiver("a", apres(20))).isInstanceOf(RegleMetierViolee.class);
            fil.archiver("inf.gagnon", apres(20));
            assertThatThrownBy(() -> fil.archiver("inf.gagnon", apres(21))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Ce fil est déjà archivé.");
        }

        @Test
        @DisplayName("un fil à deux s'archive par l'une de ses deux personnes; archivé, un nouveau naît à sa place")
        void aDeux() {
            Fil fil = Fil.aDeux(Essais.creation("a"), "b");
            Fil autre = Fil.aDeux(Essais.creation("a"), "c");
            Fil groupe = Essais.comite();

            assertThat(Fil.filADeux(List.of(groupe, autre, fil), "b", "a", T0)).contains(fil);
            assertThatThrownBy(() -> fil.archiver("c", T0)).isInstanceOf(RegleMetierViolee.class);
            fil.archiver("b", apres(1));
            assertThat(Fil.filADeux(List.of(fil), "a", "b", apres(2))).isEmpty();
            assertThat(Fil.filADeux(List.of(autre), "a", "b", apres(2))).isEmpty();
        }
    }
}
