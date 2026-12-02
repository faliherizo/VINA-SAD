package ca.vinaitsolution.telesoin.domain.communication.echanges;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Échanges entre intervenants : adresse, participation, réactions, pièces (ADR-0182)")
class PetitsObjetsDesEchangesTest {

    @Nested
    @DisplayName("Adresse")
    class Adresses {

        @Test
        @DisplayName("une adresse publique se lit de tous; une réponse privée, de son auteur et de son destinataire")
        void visibilite() {
            Adresse privee = new Adresse(Optional.of(" inf.roy "), Optional.empty());

            assertThat(Adresse.PUBLIQUE.visiblePar("qui", "auteur")).isTrue();
            assertThat(Adresse.PUBLIQUE.estPrivee()).isFalse();
            assertThat(privee.priveA()).contains("inf.roy");
            assertThat(privee.estPrivee()).isTrue();
            assertThat(privee.visiblePar("inf.roy", "inf.gagnon")).isTrue();
            assertThat(privee.visiblePar("inf.gagnon", "inf.gagnon")).isTrue();
            assertThat(privee.visiblePar("inf.tiers", "inf.gagnon")).isFalse();
        }

        @Test
        @DisplayName("un destinataire blanc ou absent vaut le fil entier")
        void blanc() {
            assertThat(new Adresse(Optional.of("  "), null)).isEqualTo(Adresse.PUBLIQUE);
            assertThat(new Adresse(null, Optional.of(new UUID(1, 1))).repondA()).contains(new UUID(1, 1));
        }
    }

    @Nested
    @DisplayName("Participation")
    class Participations {

        @Test
        @DisplayName("datée, bornes comprises; close, elle ne vaut plus après sa fin")
        void datee() {
            Participation ouverte = Participation.ouverte(new UUID(1, 1), " inf.roy ", RoleDansLeFil.MEMBRE,
                    Essais.T0);
            Participation close = ouverte.close(Essais.apres(60));

            assertThat(ouverte.compte()).isEqualTo("inf.roy");
            assertThat(ouverte.estActiveA(Essais.T0.minusSeconds(1))).isFalse();
            assertThat(ouverte.estActiveA(Essais.T0)).isTrue();
            assertThat(ouverte.estActiveA(Essais.apres(999_999))).isTrue();
            assertThat(close.estActiveA(Essais.apres(60))).isTrue();
            assertThat(close.estActiveA(Essais.apres(61))).isFalse();
            assertThat(ouverte.estModeratrice()).isFalse();
            assertThat(ouverte.estPartenaire()).isFalse();
        }

        @Test
        @DisplayName("toujours nommée; un partenaire participe, il ne modère jamais")
        void invariantes() {
            assertThatThrownBy(() -> Participation.ouverte(new UUID(1, 1), null, RoleDansLeFil.MEMBRE, Essais.T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nommée");
            assertThatThrownBy(() -> Participation.ouverte(new UUID(1, 1), " ", RoleDansLeFil.MEMBRE, Essais.T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Participation(new UUID(1, 1), "eesad.julie", RoleDansLeFil.MODERATEUR,
                    Optional.of(new UUID(2, 2)), Essais.T0, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne le modère pas");
            Participation partenaire = new Participation(new UUID(1, 1), "eesad.julie", RoleDansLeFil.MEMBRE,
                    Optional.of(new UUID(2, 2)), Essais.T0, null);
            assertThat(partenaire.estPartenaire()).isTrue();
            assertThat(partenaire.jusqua()).isEmpty();
            assertThat(new Participation(new UUID(1, 1), "inf.roy", RoleDansLeFil.MODERATEUR, null, Essais.T0,
                    Optional.empty()).estModeratrice()).isTrue();
        }
    }

    @Nested
    @DisplayName("Réactions")
    class Reactions {

        @Test
        @DisplayName("un ensemble fermé, lu par son code; un code inconnu nomme ceux qui existent")
        void fermees() {
            assertThat(Reaction.de("merci")).isEqualTo(Reaction.MERCI);
            assertThat(Reaction.POUCE.code()).isEqualTo("pouce");
            assertThatThrownBy(() -> Reaction.de("coeur")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Réaction inconnue : choisissez parmi pouce, fait, merci, regarde.");
        }

        @Test
        @DisplayName("une réaction posée nomme toujours son message, son compte et sa réaction")
        void posee() {
            assertThatThrownBy(() -> new ReactionPosee(null, "a", Reaction.FAIT)).isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new ReactionPosee(new UUID(1, 1), null, Reaction.FAIT))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new ReactionPosee(new UUID(1, 1), "a", null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("Format et pièce")
    class Pieces {

        @Test
        @DisplayName("le format se reconnaît au contenu, jamais au nom")
        void formats() {
            assertThat(FormatDePiece.reconnaitre("%PDF-1.7".getBytes(StandardCharsets.US_ASCII)))
                    .contains(FormatDePiece.PDF);
            assertThat(FormatDePiece.reconnaitre(new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0}))
                    .contains(FormatDePiece.PNG);
            assertThat(FormatDePiece.reconnaitre(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1}))
                    .contains(FormatDePiece.JPEG);
            assertThat(FormatDePiece.reconnaitre("Compte rendu : plaie propre.".getBytes(StandardCharsets.UTF_8)))
                    .contains(FormatDePiece.TEXTE);
            assertThat(FormatDePiece.TEXTE.typeDuContenu()).startsWith("text/plain");
        }

        @Test
        @DisplayName("rien, du binaire ou de l'UTF-8 mal formé ne s'échange pas")
        void refuses() {
            assertThat(FormatDePiece.reconnaitre(null)).isEmpty();
            assertThat(FormatDePiece.reconnaitre(new byte[0])).isEmpty();
            assertThat(FormatDePiece.reconnaitre(new byte[]{'M', 'Z', 0, 1})).isEmpty();
            assertThat(FormatDePiece.reconnaitre(new byte[]{(byte) 0xC3, (byte) 0x28})).isEmpty();
            assertThat(FormatDePiece.reconnaitre(new byte[]{(byte) 0xFF})).isEmpty();
        }

        @Test
        @DisplayName("une pièce porte un nom sans chemin, une taille bornée, et jamais une menace")
        void piece() {
            assertThat(Essais.piece().nom()).isEqualTo("compte-rendu.pdf");
            assertThat(new PieceDEchange(new UUID(1, 1), "  note.txt ", FormatDePiece.TEXTE, 3, "e",
                    EtatDAnalyse.NON_ANALYSE).nom()).isEqualTo("note.txt");
            assertThatThrownBy(() -> new PieceDEchange(new UUID(1, 1), "a.pdf", FormatDePiece.PDF, 3, "e",
                    EtatDAnalyse.MENACE)).isInstanceOf(IllegalArgumentException.class);
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "a..pdf", "../a.pdf", "dossier/a.pdf", "dossier\\a.pdf"})
        @DisplayName("un nom vide ou avec un chemin est refusé")
        void nomRefuse(String nom) {
            assertThatThrownBy(() -> new PieceDEchange(new UUID(1, 1), nom, FormatDePiece.PDF, 3, "e",
                    EtatDAnalyse.SAIN)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("sans chemin");
        }

        @Test
        @DisplayName("un nom absent ou trop long, une pièce vide ou trop lourde sont refusés")
        void bornes() {
            assertThatThrownBy(() -> new PieceDEchange(new UUID(1, 1), null, FormatDePiece.PDF, 3, "e",
                    EtatDAnalyse.SAIN)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PieceDEchange(new UUID(1, 1), "a".repeat(201), FormatDePiece.PDF, 3, "e",
                    EtatDAnalyse.SAIN)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PieceDEchange(new UUID(1, 1), "a.pdf", FormatDePiece.PDF, 0, "e",
                    EtatDAnalyse.SAIN)).isInstanceOf(RegleMetierViolee.class).hasMessage(
                    "Une pièce d'échange pèse au plus 10 Mio, et n'est jamais vide.");
            assertThatThrownBy(() -> new PieceDEchange(new UUID(1, 1), "a.pdf", FormatDePiece.PDF,
                    PieceDEchange.TAILLE_MAXIMALE + 1, "e", EtatDAnalyse.SAIN)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Versions, suppression, acheminement, états")
    class Valeurs {

        @Test
        @DisplayName("une version se numérote à partir de 1; une suppression dit qui et quand")
        void versions() {
            assertThatThrownBy(() -> new VersionDuTexte(0, "a", Essais.T0)).isInstanceOf(IllegalArgumentException.class);
            assertThat(new VersionDuTexte(1, "a", Essais.T0).numero()).isOne();
            assertThatThrownBy(() -> new Suppression(null, Essais.T0)).isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new Suppression("a", null)).isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("un message est lu de tous quand chacun de ses destinataires l'a lu")
        void acheminement() {
            assertThat(new Acheminement(0, 0, 0).estLuDeTous()).isFalse();
            assertThat(new Acheminement(2, 2, 2).estLuDeTous()).isTrue();
            assertThat(new Acheminement(2, 2, 1).estLuDeTous()).isFalse();
        }

        @Test
        @DisplayName("les accusés, les gestes de réaction et les partenaires admissibles portent ce qu'ils nomment")
        void valeursDesPorts() {
            UUID message = new UUID(1, 1);
            DepotEchanges.Accuse accuse = new DepotEchanges.Accuse(Essais.ICI, new UUID(2, 2), message, "a", true,
                    Essais.T0);
            DepotEchanges.GesteDeReaction geste = new DepotEchanges.GesteDeReaction(new UUID(3, 3), Essais.ICI,
                    new UUID(2, 2), new ReactionPosee(message, "a", Reaction.FAIT), true, Essais.T0);
            PartenairesDesEchanges.CompteDePartenaireAdmissible admissible =
                    new PartenairesDesEchanges.CompteDePartenaireAdmissible("eesad.julie", new UUID(4, 4), "EÉSAD");

            assertThat(accuse.lu()).isTrue();
            assertThat(geste.reaction().reaction()).isEqualTo(Reaction.FAIT);
            assertThat(admissible.nomDuPartenaire()).isEqualTo("EÉSAD");
        }

        @Test
        @DisplayName("terminé et manqué sont les deux fins d'un appel")
        void etats() {
            assertThat(EtatDeLAppelDeFil.TERMINE.estTerminal()).isTrue();
            assertThat(EtatDeLAppelDeFil.MANQUE.estTerminal()).isTrue();
            assertThat(EtatDeLAppelDeFil.SONNE.estTerminal()).isFalse();
            assertThat(EtatDeLAppelDeFil.EN_COURS.estTerminal()).isFalse();
        }
    }
}
