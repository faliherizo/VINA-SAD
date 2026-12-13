package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("Message d'invitation, langue et refus des canaux (US-644)")
class MessageDInvitationTest {

    @Test
    @DisplayName("un message porte une part, sa langue, et ne se raconte jamais dans une trace")
    void message() {
        MessageDInvitation message = new MessageDInvitation("rita@exemple.invalid", LangueDeLInvitation.ANGLAIS,
                PartDeLInvitation.LIEN, "https://telesoin.invalid/activation#jeton=SECRET", Optional.empty());

        assertThat(message.toString()).isEqualTo("MessageDInvitation[LIEN, ANGLAIS, masqué]")
                .doesNotContain("rita", "SECRET");
    }

    @Test
    @DisplayName("sans destinataire ni valeur, ou sans langue, part ou expéditeur, aucun message")
    void incomplet() {
        assertThatThrownBy(() -> new MessageDInvitation(" ", LangueDeLInvitation.FRANCAIS, PartDeLInvitation.CODE,
                "ABCD2345", Optional.empty())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MessageDInvitation(null, LangueDeLInvitation.FRANCAIS, PartDeLInvitation.CODE,
                "ABCD2345", Optional.empty())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MessageDInvitation("418", LangueDeLInvitation.FRANCAIS, PartDeLInvitation.CODE,
                " ", Optional.empty())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MessageDInvitation("418", LangueDeLInvitation.FRANCAIS, PartDeLInvitation.CODE,
                null, Optional.empty())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MessageDInvitation("418", null, PartDeLInvitation.CODE, "A", Optional.empty()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new MessageDInvitation("418", LangueDeLInvitation.FRANCAIS, null, "A",
                Optional.empty())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new MessageDInvitation("418", LangueDeLInvitation.FRANCAIS, PartDeLInvitation.LIEN,
                "A", null)).isInstanceOf(NullPointerException.class);
    }

    @ParameterizedTest(name = "« {0} » donne {1}")
    @CsvSource(value = {"en-CA,ANGLAIS", "EN,ANGLAIS", " en ,ANGLAIS", "fr-CA,FRANCAIS", "es,FRANCAIS",
        "NUL,FRANCAIS"}, nullValues = "NUL")
    @DisplayName("l'anglais s'il est demandé, le français sinon")
    void langue(String etiquette, LangueDeLInvitation attendue) {
        assertThat(LangueDeLInvitation.depuisEtiquette(etiquette)).isEqualTo(attendue);
    }

    @Test
    @DisplayName("chaque langue a sa locale et son étiquette du Canada")
    void etiquettes() {
        assertThat(LangueDeLInvitation.FRANCAIS.locale()).isEqualTo(Locale.CANADA_FRENCH);
        assertThat(LangueDeLInvitation.FRANCAIS.etiquette()).isEqualTo("fr-CA");
        assertThat(LangueDeLInvitation.ANGLAIS.etiquette()).isEqualTo("en-CA");
        assertThat(PartDeLInvitation.valueOf("CODE")).isEqualTo(PartDeLInvitation.CODE);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"COURRIEL,refus.domaine.usager.courriel-de-remise-indisponible,"
            + "refus.domaine.usager.courriel-de-remise-non-abouti",
        "TEXTO,refus.domaine.usager.texto-de-remise-indisponible,refus.domaine.usager.texto-de-remise-non-abouti"})
    @DisplayName("un canal indisponible ou une remise non aboutie se disent par canal, traduisibles")
    void refusDuCanal(CanalDeRemise canal, String indisponible, String nonAboutie) {
        assertThat(CanalDeRemiseIndisponible.pour(canal).motif()).map(MotifDeRefus::cle).contains(indisponible);
        assertThat(RemiseNonAboutie.pour(canal).motif()).map(MotifDeRefus::cle).contains(nonAboutie);
        assertThat(RemiseNonAboutie.pour(canal).getMessage()).contains("aucune invitation n'a été émise");
    }
}
