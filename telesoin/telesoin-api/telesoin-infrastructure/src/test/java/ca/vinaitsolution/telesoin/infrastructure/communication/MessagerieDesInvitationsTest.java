package ca.vinaitsolution.telesoin.infrastructure.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.PartDeLInvitation;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;

/** Ce que reçoit la personne invitée, par courriel ou par texto simulé (US-644, critère 1.2, ADR-0244). */
@DisplayName("Messages d'invitation au portail : langue, marque, aucune donnée clinique (US-644)")
class MessagerieDesInvitationsTest {

    private static final String LIEN = "https://telesoin.demonstration.invalid/activation#jeton=a<b&c";

    private final RelaisDEssai relais = new RelaisDEssai();

    private static MessageDInvitation lien(LangueDeLInvitation langue, Optional<String> expediteur) {
        return new MessageDInvitation("rita.tremblay@exemple.invalid", langue, PartDeLInvitation.LIEN, LIEN,
                expediteur);
    }

    @Test
    @DisplayName("le courriel français : texte brut et HTML, langue déclarée, lien échappé, expéditeur de la plateforme")
    void courrielFrancais() throws Exception {
        new MessagerieDesInvitationsParCourriel(relais, "telesoin@demonstration.invalid")
                .remettre(lien(LangueDeLInvitation.FRANCAIS, Optional.empty()));

        MimeMessage courriel = relais.courriels.getFirst();
        assertThat(courriel.getSubject()).isEqualTo("Votre invitation au portail VINA Télésoin");
        assertThat(((InternetAddress) courriel.getFrom()[0]).getAddress()).isEqualTo("telesoin@demonstration.invalid");
        assertThat(courriel.getHeader("Content-Language")).containsExactly("fr-CA");
        String brut = ContenuMime.partie(courriel, "text/plain");
        String html = ContenuMime.partie(courriel, "text/html");
        assertThat(brut).contains("Activer mon compte au portail\n" + LIEN)
                .contains("Le code de remise ne vous est jamais envoyé par courriel");
        assertThat(html).startsWith("<!DOCTYPE html><html lang=\"fr-CA\">")
                .contains("href=\"https://telesoin.demonstration.invalid/activation#jeton=a&lt;b&amp;c\"")
                .contains(">Activer mon compte au portail</a>").doesNotContain("<img", "a<b");
    }

    @Test
    @DisplayName("le courriel anglais part sous l'adresse d'expédition de l'établissement")
    void courrielAnglais() throws Exception {
        new MessagerieDesInvitationsParCourriel(relais, "telesoin@demonstration.invalid")
                .remettre(lien(LangueDeLInvitation.ANGLAIS, Optional.of("portail@cisss.exemple.invalid")));

        MimeMessage courriel = relais.courriels.getFirst();
        assertThat(courriel.getSubject()).isEqualTo("Your invitation to the VINA Télésoin portal");
        assertThat(((InternetAddress) courriel.getFrom()[0]).getAddress()).isEqualTo("portail@cisss.exemple.invalid");
        assertThat(ContenuMime.partie(courriel, "text/html")).contains("lang=\"en-CA\"")
                .contains("The handover code is never sent by e-mail");
    }

    @Test
    @DisplayName("US-650 : le lien d'une demande d'accès n'annonce aucun code, mais le second facteur, dans les deux "
            + "rédactions")
    void lienDeLaDemande() throws Exception {
        new MessagerieDesInvitationsParCourriel(relais, "telesoin@demonstration.invalid").remettre(
                new MessageDInvitation("rita.tremblay@exemple.invalid", LangueDeLInvitation.FRANCAIS,
                        PartDeLInvitation.LIEN_SANS_CODE, LIEN, Optional.empty()));

        MimeMessage courriel = relais.courriels.getFirst();
        String brut = ContenuMime.partie(courriel, "text/plain");
        assertThat(brut).contains("Vous avez demandé l'accès au portail").contains("Aucun code de remise")
                .contains("second facteur").contains("Activer mon compte au portail\n" + LIEN)
                .doesNotContain("jamais envoyé par courriel");
        assertThat(ContenuMime.partie(courriel, "text/html")).contains("second facteur")
                .contains("href=\"https://telesoin.demonstration.invalid/activation#jeton=a&lt;b&amp;c\"");
    }

    @Test
    @DisplayName("US-650 : le texto du lien de la demande ne porte que le lien")
    void textoDuLienDeLaDemande() {
        new MessagerieDesInvitationsParTextoSimule(relais, "telesoin@demonstration.invalid").remettre(
                new MessageDInvitation("4185550142", LangueDeLInvitation.FRANCAIS, PartDeLInvitation.LIEN_SANS_CODE,
                        LIEN, Optional.empty()));

        assertThat(relais.simples.getFirst().getText()).startsWith("VINA Télésoin : activez votre compte")
                .endsWith(LIEN);
    }

    @Test
    @DisplayName("une adresse d'expédition que le relais ne peut pas lire n'émet rien et se dit non aboutie")
    void expediteurIllisible() {
        assertThatThrownBy(() -> new MessagerieDesInvitationsParCourriel(relais, "telesoin@demonstration.invalid")
                .remettre(lien(LangueDeLInvitation.FRANCAIS, Optional.of("pas une adresse <")))).isInstanceOf(
                ca.vinaitsolution.telesoin.domain.usager.RemiseNonAboutie.class);
        assertThat(relais.courriels).isEmpty();
    }

    @Test
    @DisplayName("le texto simulé arrive dans la boîte de démonstration, au numéro sur un domaine réservé")
    void textoSimule() {
        new MessagerieDesInvitationsParTextoSimule(relais, "telesoin@demonstration.invalid").remettre(
                new MessageDInvitation("+1 (418) 555-0142", LangueDeLInvitation.ANGLAIS, PartDeLInvitation.CODE,
                        "K7PQ3MZD", Optional.empty()));

        SimpleMailMessage texto = relais.simples.getFirst();
        assertThat(texto.getTo()).containsExactly("+14185550142@textos.demonstration.invalid");
        assertThat(texto.getSubject()).contains("Simulated").contains("no phone receives it");
        assertThat(texto.getText()).isEqualTo("VINA Télésoin: your handover code to activate your portal account is "
                + "K7PQ3MZD. Do not share it with anyone.");
    }

    @Test
    @DisplayName("le texto du lien, en français, ne porte que le lien")
    void textoDuLien() {
        new MessagerieDesInvitationsParTextoSimule(relais, "telesoin@demonstration.invalid").remettre(
                new MessageDInvitation("4185550142", LangueDeLInvitation.FRANCAIS, PartDeLInvitation.LIEN, LIEN,
                        Optional.empty()));

        assertThat(relais.simples.getFirst().getText()).startsWith("VINA Télésoin : activez votre compte")
                .endsWith(LIEN);
    }

    @Test
    @DisplayName("seul un canal à distance a une messagerie indisponible")
    void indisponibleADistanceSeulement() {
        assertThatThrownBy(() -> new MessagerieDesInvitationsIndisponible(CanalDeRemise.LETTRE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("l'avis de suspension par fusion (US-647) : sans donnée clinique, le seul lien est celui de la connexion")
    void avisDeFusion() throws Exception {
        String connexion = "https://telesoin.demonstration.invalid/connexion";
        new MessagerieDesInvitationsParCourriel(relais, "telesoin@demonstration.invalid").remettre(
                new MessageDInvitation("rita.tremblay@exemple.invalid", LangueDeLInvitation.FRANCAIS,
                        PartDeLInvitation.AVIS_DE_FUSION, connexion, Optional.empty()));

        MimeMessage courriel = relais.courriels.getFirst();
        assertThat(courriel.getSubject()).contains("VINA Télésoin");
        String brut = ContenuMime.partie(courriel, "text/plain");
        assertThat(brut).contains(connexion).doesNotContain("jeton", "code de remise");
        assertThat(ContenuMime.partie(courriel, "text/html")).contains("href=\"" + connexion + "\"");
    }

    @Test
    @DisplayName("l'avis de fusion en texto simulé ne porte que l'adresse de connexion")
    void avisDeFusionParTexto() {
        new MessagerieDesInvitationsParTextoSimule(relais, "telesoin@demonstration.invalid").remettre(
                new MessageDInvitation("4185550142", LangueDeLInvitation.ANGLAIS, PartDeLInvitation.AVIS_DE_FUSION,
                        "https://telesoin.demonstration.invalid/connexion", Optional.empty()));

        assertThat(relais.simples.getFirst().getText()).startsWith("VINA Télésoin")
                .endsWith("https://telesoin.demonstration.invalid/connexion");
    }

    @Test
    @DisplayName("un code de remise ne part jamais par courriel")
    void codeJamaisParCourriel() {
        assertThatThrownBy(() -> new MessagerieDesInvitationsParCourriel(relais, "telesoin@demonstration.invalid")
                .remettre(new MessageDInvitation("rita.tremblay@exemple.invalid", LangueDeLInvitation.FRANCAIS,
                        PartDeLInvitation.CODE, "K7PQ3MZD", Optional.empty())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(relais.courriels).isEmpty();
    }
}
