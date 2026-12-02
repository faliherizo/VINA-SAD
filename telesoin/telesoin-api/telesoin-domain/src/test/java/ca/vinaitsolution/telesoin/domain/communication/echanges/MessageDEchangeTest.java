package ca.vinaitsolution.telesoin.domain.communication.echanges;

import static ca.vinaitsolution.telesoin.domain.communication.echanges.Essais.ICI;
import static ca.vinaitsolution.telesoin.domain.communication.echanges.Essais.apres;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Message d'échange : envoi, adresse, versions, suppression (ADR-0182)")
class MessageDEchangeTest {

    private final Fil fil = Essais.comite();

    private MessageDEchange envoyer(String auteur, MessageDEchange.Contenu contenu, List<MessageDEchange> lisibles) {
        return MessageDEchange.envoyer(Essais.identite(UUID.randomUUID(), fil, auteur, apres(20)), fil, contenu,
                lisibles);
    }

    @Nested
    @DisplayName("Envoi")
    class Envoi {

        @Test
        @DisplayName("un message part avec une première version de son texte, nettoyé")
        void envoye() {
            MessageDEchange message = envoyer("inf.roy", new MessageDEchange.Contenu("  Pansement refait.  ",
                    null, null), List.of());

            assertThat(message.texte()).isEqualTo("Pansement refait.");
            assertThat(message.versions()).singleElement().extracting(VersionDuTexte::numero).isEqualTo(1);
            assertThat(message.adresse()).isEqualTo(Adresse.PUBLIQUE);
            assertThat(message.pieces()).isEmpty();
            assertThat(message.estModifie()).isFalse();
            assertThat(message.modifieLe()).isEmpty();
            assertThat(message.suppression()).isEmpty();
            assertThat(message.fil()).isEqualTo(fil.identifiant());
            assertThat(message.etablissement()).isEqualTo(ICI);
            assertThat(message.identite().auteur()).isEqualTo("inf.roy");
        }

        @Test
        @DisplayName("un texte vide ne part pas seul; il part avec une pièce; il ne dépasse pas 4 000 caractères")
        void texte() {
            assertThatThrownBy(() -> envoyer("inf.roy", new MessageDEchange.Contenu(" ", null, List.of()), List.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("joignez une pièce");
            assertThat(envoyer("inf.roy", new MessageDEchange.Contenu(null, null, List.of(Essais.piece())),
                    List.of()).pieces()).hasSize(1);
            assertThatThrownBy(() -> envoyer("inf.roy", new MessageDEchange.Contenu("x".repeat(4001), null,
                    List.of()), List.of())).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Un message compte au plus 4000 caractères : joignez le reste en pièce.");
        }

        @Test
        @DisplayName("hors du fil, on n'écrit pas")
        void horsDuFil() {
            assertThatThrownBy(() -> envoyer("inf.tiers", new MessageDEchange.Contenu("a", null, null), List.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("Vous ne participez plus à ce fil.");
        }

        @Test
        @DisplayName("une réponse privée va à une autre personne du fil; on répond à un message du fil")
        void adresse() {
            MessageDEchange origine = Essais.message(fil, "inf.gagnon", "Qui passe chez Mme T.?", apres(15));

            assertThatThrownBy(() -> envoyer("inf.roy", new MessageDEchange.Contenu("a",
                    new Adresse(Optional.of("inf.roy"), Optional.empty()), null), List.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("autre personne");
            assertThatThrownBy(() -> envoyer("inf.roy", new MessageDEchange.Contenu("a",
                    new Adresse(Optional.of("inf.tiers"), Optional.empty()), null), List.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("participe au fil");
            assertThatThrownBy(() -> envoyer("inf.roy", new MessageDEchange.Contenu("a",
                    new Adresse(Optional.empty(), Optional.of(new UUID(4, 4))), null), List.of(origine)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("Le message auquel vous répondez n'est pas dans ce fil.");
            MessageDEchange reponse = envoyer("inf.roy", new MessageDEchange.Contenu("Moi",
                    new Adresse(Optional.of("inf.gagnon"), Optional.of(origine.identifiant())), null), List.of(origine));
            assertThat(reponse.adresse().repondA()).contains(origine.identifiant());
            assertThat(reponse.adresse().priveA()).contains("inf.gagnon");
        }

        @Test
        @DisplayName("un message reconstitué a toujours une version; son identité est complète")
        void reconstitue() {
            MessageDEchange.Identite identite = Essais.identite(new UUID(1, 1), fil, "inf.roy", apres(20));

            assertThatThrownBy(() -> MessageDEchange.reconstituer(identite, Adresse.PUBLIQUE, List.of(), List.of(),
                    Optional.empty())).isInstanceOf(IllegalArgumentException.class);
            MessageDEchange relu = MessageDEchange.reconstituer(identite, Adresse.PUBLIQUE, List.of(
                    new VersionDuTexte(1, "a", apres(20)), new VersionDuTexte(2, "b", apres(30))), List.of(),
                    Optional.of(new Suppression("inf.roy", apres(40))));
            assertThat(relu.texte()).isEqualTo("b");
            assertThat(relu.modifieLe()).contains(apres(30));
            assertThat(relu.estSupprime()).isTrue();
            assertThatThrownBy(() -> new MessageDEchange.Identite(null, new UUID(1, 1), ICI, "a", apres(1)))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("Cycle de vie")
    class CycleDeVie {

        @Test
        @DisplayName("l'auteur modifie : une version s'ajoute, les précédentes restent")
        void modifier() {
            MessageDEchange message = Essais.message(fil, "inf.roy", "Visite à 10 h", apres(20));

            VersionDuTexte deuxieme = message.modifier("inf.roy", " Visite à 11 h ", apres(25));
            assertThat(deuxieme.numero()).isEqualTo(2);
            assertThat(message.texte()).isEqualTo("Visite à 11 h");
            assertThat(message.versions()).extracting(VersionDuTexte::texte).containsExactly("Visite à 10 h",
                    "Visite à 11 h");
            assertThat(message.estModifie()).isTrue();
            assertThat(message.modifieLe()).contains(apres(25));
            assertThatThrownBy(() -> message.modifier("inf.gagnon", "autre", apres(26)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("Seul l'auteur modifie son message.");
            assertThatThrownBy(() -> message.modifier("inf.roy", "Visite à 11 h", apres(26)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Aucun changement");
            assertThatThrownBy(() -> message.modifier("inf.roy", null, apres(26)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("vide");
        }

        @Test
        @DisplayName("un message qui porte une pièce peut perdre son texte à la modification")
        void modifierAvecPiece() {
            MessageDEchange message = MessageDEchange.envoyer(Essais.identite(new UUID(5, 5), fil, "inf.roy",
                    apres(20)), fil, new MessageDEchange.Contenu("Voici", null, List.of(Essais.piece())), List.of());

            assertThat(message.modifier("inf.roy", "", apres(21)).texte()).isEmpty();
        }

        @Test
        @DisplayName("l'auteur ou un modérateur supprime, une fois; supprimé, plus rien ne s'y fait")
        void supprimer() {
            MessageDEchange message = Essais.message(fil, "inf.roy", "Erreur de fil", apres(20));
            MessageDEchange autre = Essais.message(fil, "inf.roy", "Autre", apres(21));

            assertThatThrownBy(() -> message.supprimer("inf.tiers", false, apres(22)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("modérateur");
            assertThat(message.supprimer("inf.roy", false, apres(22))).isEqualTo(new Suppression("inf.roy", apres(22)));
            assertThat(autre.supprimer("inf.gagnon", true, apres(23)).par()).isEqualTo("inf.gagnon");
            assertThatThrownBy(() -> message.supprimer("inf.roy", false, apres(24)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("Ce message est supprimé.");
            assertThatThrownBy(() -> message.modifier("inf.roy", "x", apres(24)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(message::exigerNonSupprime).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
